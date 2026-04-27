package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.lms.Model.Dto.ResetPasswordDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.UserServiceImpl;
import com.lms.Utils.RedisKeyUtil;
import com.lms.Utils.ThreadLocalUtil;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * UserService 全面测试
 * 覆盖：更新个人信息、获取个人资料、修改密码
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private AccountMapper accountMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private org.springframework.data.redis.core.ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private UserServiceImpl userService;

    private static final Long TEST_USER_ID = 1L;

    @BeforeEach
    void setUp() {
        // 清空 ThreadLocal 和 SecurityContextHolder，防止其他测试的残留影响
        ThreadLocalUtil.remove();
        SecurityContextHolder.clearContext();
        ThreadLocalUtil.set(TEST_USER_ID);
    }

    @AfterEach
    void tearDown() {
        ThreadLocalUtil.remove();
        SecurityContextHolder.clearContext();
    }

    // ==================== updateUser 测试 ====================

    @Test
    void updateUser_success_updatesNameAndPhone() {
        Users current = Users.builder()
                .userId(TEST_USER_ID).username("user").name("旧名")
                .phone("").email("")
                .updateTime(LocalDateTime.now())
                .build();

        UserDTO dto = new UserDTO();
        dto.setName("新名字");
        dto.setPhone("13800138000");

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(current);

        userService.updateUser(dto);

        ArgumentCaptor<Users> captor = ArgumentCaptor.forClass(Users.class);
        verify(accountMapper).updateUser(captor.capture());
        assertEquals("新名字", captor.getValue().getName());
        assertEquals("13800138000", captor.getValue().getPhone());
    }

    @Test
    void updateUser_changeEmail_resetsVerification() {
        Users current = Users.builder()
                .userId(TEST_USER_ID).username("user").name("name")
                .email("old@example.com").emailVerified((byte) 1)
                .updateTime(LocalDateTime.now())
                .build();

        UserDTO dto = new UserDTO();
        dto.setEmail("new@example.com");

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(current);
        when(accountMapper.findByEmail("new@example.com")).thenReturn(null);

        userService.updateUser(dto);

        verify(accountMapper).updateEmailVerified(TEST_USER_ID, (byte) 0);
        verify(redisTemplate).delete(RedisKeyUtil.emailVerifiedKey(TEST_USER_ID));
        ArgumentCaptor<Users> captor = ArgumentCaptor.forClass(Users.class);
        verify(accountMapper).updateUser(captor.capture());
        assertEquals("new@example.com", captor.getValue().getEmail());
        assertEquals((byte) 0, captor.getValue().getEmailVerified());
    }

    @Test
    void updateUser_emailAlreadyUsedByOther_throwsException() {
        Users current = Users.builder()
                .userId(TEST_USER_ID).username("user").email("old@example.com")
                .updateTime(LocalDateTime.now())
                .build();

        UserDTO dto = new UserDTO();
        dto.setEmail("taken@example.com");

        Users otherUser = Users.builder().userId(999L).email("taken@example.com").build();

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(current);
        when(accountMapper.findByEmail("taken@example.com")).thenReturn(otherUser);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateUser(dto));
        assertEquals("邮箱已被其他用户使用", ex.getMessage());
    }

    @Test
    void updateUser_sameEmail_doesNotResetVerification() {
        Users current = Users.builder()
                .userId(TEST_USER_ID).username("user")
                .email("same@example.com").emailVerified((byte) 1)
                .updateTime(LocalDateTime.now())
                .build();

        UserDTO dto = new UserDTO();
        dto.setEmail("same@example.com");

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(current);

        userService.updateUser(dto);

        verify(accountMapper, never()).updateEmailVerified(anyLong(), anyByte());
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void updateUser_notLoggedIn_throwsException() {
        ThreadLocalUtil.remove();

        UserDTO dto = new UserDTO();
        dto.setName("name");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateUser(dto));
        assertEquals("用户未登录", ex.getMessage());
    }

    @Test
    void updateUser_userNotFound_throwsException() {
        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(null);

        UserDTO dto = new UserDTO();
        dto.setName("name");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.updateUser(dto));
        assertEquals("用户不存在", ex.getMessage());
    }

    // ==================== getProfile 测试 ====================

    @Test
    void getProfile_emailVerified_setsRedisCache() {
        Users user = Users.builder()
                .userId(TEST_USER_ID).username("testuser").role("USER")
                .name("Test User").phone("13800000000")
                .email("test@example.com").emailVerified((byte) 1)
                .createTime(LocalDateTime.now())
                .build();

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        var result = userService.getProfile();

        assertEquals("testuser", result.getUsername());
        assertEquals("USER", result.getRole());
        assertTrue(result.getEmailVerified());
        verify(valueOperations).set(eq(RedisKeyUtil.emailVerifiedKey(TEST_USER_ID)), eq(Boolean.TRUE));
    }

    @Test
    void getProfile_emailNotVerified_deletesRedisCache() {
        Users user = Users.builder()
                .userId(TEST_USER_ID).username("testuser").role("USER")
                .name("Test").email("test@example.com").emailVerified((byte) 0)
                .createTime(LocalDateTime.now())
                .build();

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);

        var result = userService.getProfile();

        assertFalse(result.getEmailVerified());
        verify(redisTemplate).delete(RedisKeyUtil.emailVerifiedKey(TEST_USER_ID));
    }

    @Test
    void getProfile_notLoggedIn_throwsException() {
        ThreadLocalUtil.remove();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.getProfile());
        assertEquals("用户未登录", ex.getMessage());
    }

    // ==================== resetPassword 测试 ====================

    @Test
    void resetPassword_success_updatesPasswordAndInvalidatesSession() {
        Users user = Users.builder()
                .userId(TEST_USER_ID).username("user")
                .password("$2a$10$encoded").updateTime(LocalDateTime.now())
                .build();

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("OldPass123!", "$2a$10$encoded")).thenReturn(true);
        when(passwordEncoder.encode("NewPass123!")).thenReturn("$2a$10$new_encoded");

        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setOldPassword("OldPass123!");
        dto.setNewPassword("NewPass123!");

        userService.resetPassword(dto);

        ArgumentCaptor<Users> captor = ArgumentCaptor.forClass(Users.class);
        verify(accountMapper).updateUser(captor.capture());
        assertEquals("$2a$10$new_encoded", captor.getValue().getPassword());
        verify(redisTemplate).delete(RedisKeyUtil.loginTokenKey(TEST_USER_ID));
    }

    @Test
    void resetPassword_wrongOldPassword_throwsException() {
        Users user = Users.builder()
                .userId(TEST_USER_ID).username("user")
                .password("$2a$10$encoded").updateTime(LocalDateTime.now())
                .build();

        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);
        when(passwordEncoder.matches("wrong", "$2a$10$encoded")).thenReturn(false);

        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setOldPassword("wrong");
        dto.setNewPassword("NewPass123!");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.resetPassword(dto));
        assertEquals("旧密码错误", ex.getMessage());
    }

    @Test
    void resetPassword_emptyOldPassword_throwsException() {
        Users user = Users.builder().userId(TEST_USER_ID).build();
        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);

        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setOldPassword("");
        dto.setNewPassword("NewPass123!");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.resetPassword(dto));
        assertEquals("旧密码不能为空", ex.getMessage());
    }

    @Test
    void resetPassword_emptyNewPassword_throwsException() {
        Users user = Users.builder().userId(TEST_USER_ID).build();
        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);

        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setOldPassword("OldPass123!");
        dto.setNewPassword("");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.resetPassword(dto));
        assertEquals("新密码不能为空", ex.getMessage());
    }

    @Test
    void resetPassword_notLoggedIn_throwsException() {
        ThreadLocalUtil.remove();

        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setOldPassword("old");
        dto.setNewPassword("new");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.resetPassword(dto));
        assertEquals("用户未登录", ex.getMessage());
    }
}
