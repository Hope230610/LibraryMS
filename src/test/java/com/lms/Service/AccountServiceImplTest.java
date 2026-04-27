package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Dto.LoginDTO;
import com.lms.Model.Dto.RegisterDTO;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.AccountServiceImpl;
import com.lms.Utils.JwtUtil;
import com.lms.Utils.RedisKeyUtil;
import com.lms.properties.EmailProperties;
import com.lms.properties.JwtProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AccountServiceImplTest {

    @Mock
    private JwtProperties jwtProperties;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AccountMapper accountMapper;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private JavaMailSender mailSender;
    @Mock
    private EmailProperties emailProperties;
    @Mock
    private ValueOperations<String, Object> valueOperations;
    @Mock
    private HttpServletRequest request;

    private AccountServiceImpl accountService;

    private static final String SECRET = "star-user-test";
    private static final long TTL = 7 * 24 * 3600 * 1000L;
    private static final String MAIL_FROM = "2295265240@qq.com";

    @BeforeEach
    void setUp() {
        accountService = new AccountServiceImpl();
        setField(accountService, "jwtProperties", jwtProperties);
        setField(accountService, "passwordEncoder", passwordEncoder);
        setField(accountService, "accountMapper", accountMapper);
        setField(accountService, "redisTemplate", redisTemplate);
        setField(accountService, "mailSender", mailSender);
        setField(accountService, "emailProperties", emailProperties);
        setField(accountService, "mailFrom", MAIL_FROM);

        when(redisTemplate.hasKey(anyString())).thenReturn(false);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    private static void setField(Object target, String fieldName, Object value) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException("Failed to set field " + fieldName, e);
        }
    }

    @Test
    void login_success_returnsTokenAndUserInfo() {
        String username = "testuser";
        String rawPassword = "Password123!";
        Long userId = 1L;

        Users user = Users.builder()
                .userId(userId)
                .username(username)
                .password("encoded_password")
                .role("USER")
                .emailVerified((byte) 1)
                .status(0)
                .build();

        when(accountMapper.findByUsernameOrEmail(username)).thenReturn(user);
        when(passwordEncoder.matches(rawPassword, "encoded_password")).thenReturn(true);
        when(jwtProperties.getUserSecretKey()).thenReturn(SECRET);
        when(jwtProperties.getUserTtl()).thenReturn(TTL);
        when(accountMapper.getUserById(userId)).thenReturn(user);

        LoginDTO dto = new LoginDTO();
        dto.setUsername(username);
        dto.setPassword(rawPassword);

        Map<String, Object> result = accountService.login(dto);

        assertNotNull(result.get("token"));
        assertEquals("USER", result.get("role"));
        assertEquals(userId, result.get("userId"));
        assertEquals(username, result.get("username"));
        assertEquals(Boolean.TRUE, result.get("emailVerified"));
    }

    @Test
    void login_userNotFound_throwsException() {
        when(accountMapper.findByUsernameOrEmail("nonexistent")).thenReturn(null);

        LoginDTO dto = new LoginDTO();
        dto.setUsername("nonexistent");
        dto.setPassword("anypassword");

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.login(dto));
        assertNotNull(ex.getMessage());
    }

    @Test
    void login_wrongPassword_throwsException() {
        Users user = Users.builder()
                .userId(1L).username("alice").password("encoded")
                .role("USER").status(0).emailVerified((byte) 1).build();

        when(accountMapper.findByUsernameOrEmail("alice")).thenReturn(user);
        when(passwordEncoder.matches("wrongpassword", "encoded")).thenReturn(false);

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("wrongpassword");

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.login(dto));
        assertNotNull(ex.getMessage());
    }

    @Test
    void login_frozenUser_throwsException() {
        Users user = Users.builder()
                .userId(1L).username("alice").password("encoded")
                .role("USER").status(1).emailVerified((byte) 1).build();

        when(accountMapper.findByUsernameOrEmail("alice")).thenReturn(user);

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("password");

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.login(dto));
        assertNotNull(ex.getMessage());
    }

    @Test
    void login_deletedUser_throwsException() {
        Users user = Users.builder()
                .userId(1L).username("alice").password("encoded")
                .role("USER").status(2).emailVerified((byte) 1).build();

        when(accountMapper.findByUsernameOrEmail("alice")).thenReturn(user);

        LoginDTO dto = new LoginDTO();
        dto.setUsername("alice");
        dto.setPassword("password");

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.login(dto));
        assertNotNull(ex.getMessage());
    }

    @Test
    void register_success_createsUserAndSendsEmailWithMailFrom() {
        when(accountMapper.existsByUsername("newuser")).thenReturn(false);
        when(accountMapper.findByEmail("newuser@example.com")).thenReturn(null);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded_password");
        when(jwtProperties.getUserSecretKey()).thenReturn(SECRET);
        when(emailProperties.getVerificationUrl()).thenReturn("http://localhost/verify");
        doAnswer(invocation -> {
            Users user = invocation.getArgument(0);
            if (user.getUserId() == null) {
                Field idField = Users.class.getDeclaredField("userId");
                idField.setAccessible(true);
                idField.set(user, 1L);
            }
            return null;
        }).when(accountMapper).insertUser(any(Users.class));

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("newuser");
        dto.setPassword("Password123!");
        dto.setEmail("newuser@example.com");

        accountService.register(dto);

        ArgumentCaptor<Users> userCaptor = ArgumentCaptor.forClass(Users.class);
        verify(accountMapper).insertUser(userCaptor.capture());

        Users inserted = userCaptor.getValue();
        assertEquals("newuser", inserted.getUsername());
        assertEquals("USER", inserted.getRole());
        assertEquals(0, inserted.getStatus());

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertEquals(MAIL_FROM, mailCaptor.getValue().getFrom());
        assertArrayEquals(new String[]{"newuser@example.com"}, mailCaptor.getValue().getTo());
    }

    @Test
    void register_duplicateUsername_throwsException() {
        when(accountMapper.existsByUsername("existing")).thenReturn(true);

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("existing");
        dto.setPassword("Password123!");

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.register(dto));
        assertNotNull(ex.getMessage());
    }

    @Test
    void register_duplicateEmail_throwsException() {
        when(accountMapper.existsByUsername("newuser")).thenReturn(false);
        when(accountMapper.findByEmail("existing@example.com")).thenReturn(Users.builder().userId(99L).build());

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("newuser");
        dto.setPassword("Password123!");
        dto.setEmail("existing@example.com");

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.register(dto));
        assertNotNull(ex.getMessage());
    }

    @Test
    void forgotPassword_success_setsMailFromAndSendsEmail() {
        Users user = Users.builder()
                .userId(8L)
                .email("user@example.com")
                .build();

        when(accountMapper.findByEmail("user@example.com")).thenReturn(user);
        when(jwtProperties.getUserSecretKey()).thenReturn(SECRET);
        when(emailProperties.getResetPasswordUrl()).thenReturn("http://localhost/reset");

        accountService.forgotPassword("user@example.com");

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertEquals(MAIL_FROM, mailCaptor.getValue().getFrom());
        assertArrayEquals(new String[]{"user@example.com"}, mailCaptor.getValue().getTo());
    }

    @Test
    void forgotPassword_sendFailure_clearsRateLimitAndThrowsBusinessException() {
        Users user = Users.builder()
                .userId(9L)
                .email("user2@example.com")
                .build();

        when(accountMapper.findByEmail("user2@example.com")).thenReturn(user);
        when(jwtProperties.getUserSecretKey()).thenReturn(SECRET);
        when(emailProperties.getResetPasswordUrl()).thenReturn("http://localhost/reset");
        doThrow(new RuntimeException("smtp failed")).when(mailSender).send(any(SimpleMailMessage.class));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> accountService.forgotPassword("user2@example.com"));

        assertNotNull(ex.getMessage());
        verify(redisTemplate).delete(RedisKeyUtil.forgotPwdRateLimitKey("user2@example.com"));
    }

    @Test
    void logout_validToken_addsToBlacklistAndDeletesSession() {
        String token = "valid.jwt.token";
        Long userId = 5L;

        when(jwtProperties.getUserSecretKey()).thenReturn(SECRET);
        when(jwtProperties.getUserTtl()).thenReturn(TTL);
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);

        Map<String, Object> claims = new java.util.HashMap<>();
        claims.put("userId", userId.intValue());
        claims.put("username", "user");
        claims.put("role", "USER");

        try (MockedStatic<JwtUtil> jwtUtilMock = mockStatic(JwtUtil.class)) {
            jwtUtilMock.when(() -> JwtUtil.parseToken(SECRET, token)).thenReturn(claims);

            accountService.logout(request);

            verify(valueOperations).set(
                    eq(RedisKeyUtil.tokenBlacklistKey(token)),
                    eq("blacklisted"),
                    anyLong(),
                    eq(TimeUnit.MILLISECONDS));
            verify(redisTemplate).delete(RedisKeyUtil.loginTokenKey(userId));
        }
    }

    @Test
    void logout_missingToken_throwsException() {
        when(request.getHeader("Authorization")).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> accountService.logout(request));
        assertNotNull(ex.getMessage());
    }
}
