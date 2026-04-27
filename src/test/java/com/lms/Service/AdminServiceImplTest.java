package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.*;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Fine;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.AdminServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * AdminService 全面测试
 * 覆盖：用户状态修改、批量添加用户、删除用户
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    @Mock
    private AccountMapper accountMapper;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JavaMailSender mailSender;
    @Mock
    private BorrowRecordMapper borrowRecordMapper;
    @Mock
    private FineMapper fineMapper;
    @Mock
    private BookReservationMapper bookReservationMapper;
    @Mock
    private Executor mailTaskExecutor;

    @InjectMocks
    private AdminServiceImpl adminService;

    private static final Long ADMIN_ID = 1L;

    @BeforeEach
    void setUp() throws Exception {
        var field = AdminServiceImpl.class.getDeclaredField("mailFrom");
        field.setAccessible(true);
        field.set(adminService, "library@example.com");
    }

    // ==================== ModifyStatus 测试 ====================

    @Test
    void modifyStatus_success_updatesStatus() {
        Users user = Users.builder()
                .userId(5L).username("testuser").status(0)
                .email("test@example.com")
                .build();
        UserDTO dto = new UserDTO();
        dto.setUsername("testuser");
        dto.setStatus(1); // 冻结

        when(accountMapper.findByUsername("testuser")).thenReturn(user);

        adminService.ModifyStatus(dto);

        ArgumentCaptor<Users> captor = ArgumentCaptor.forClass(Users.class);
        verify(accountMapper).updateUser(captor.capture());
        assertEquals(1, captor.getValue().getStatus());
    }

    @Test
    void modifyStatus_notFound_throwsException() {
        when(accountMapper.findByUsername("nonexistent")).thenReturn(null);

        UserDTO dto = new UserDTO();
        dto.setUsername("nonexistent");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminService.ModifyStatus(dto));
        assertEquals("用户不存在", ex.getMessage());
    }

    // ==================== batchAddUser 测试 ====================

    @Test
    void batchAddUser_validLines_addsUsers() {
        String userList = "alice Alice\nbob Bob\ncarol Carol";
        when(accountMapper.existsByUsername("alice")).thenReturn(false);
        when(accountMapper.existsByUsername("bob")).thenReturn(false);
        when(accountMapper.existsByUsername("carol")).thenReturn(false);
        when(passwordEncoder.encode("123456")).thenReturn("encoded");
        doNothing().when(accountMapper).insertUser(any(Users.class));

        Map<String, Object> result = adminService.batchAddUser(userList);

        assertEquals(3, result.get("successCount"));
        assertEquals(0, ((List<?>) result.get("failureList")).size());
        verify(accountMapper, times(3)).insertUser(any(Users.class));
    }

    @Test
    void batchAddUser_partialSuccess_recordsFailures() {
        String userList = "alice Alice\nbob Bob\nexistingUser Name\nbob Bob"; // bob重复，existingUser已存在

        when(accountMapper.existsByUsername("alice")).thenReturn(false);
        when(accountMapper.existsByUsername("bob")).thenReturn(false, true);
        when(accountMapper.existsByUsername("existingUser")).thenReturn(true);
        when(passwordEncoder.encode("123456")).thenReturn("encoded");
        doNothing().when(accountMapper).insertUser(any(Users.class));

        Map<String, Object> result = adminService.batchAddUser(userList);

        assertEquals(2, result.get("successCount"));
        List<?> failures = (List<?>) result.get("failureList");
        assertEquals(2, failures.size());
    }

    @Test
    void batchAddUser_invalidFormat_recordsFailure() {
        String userList = "invalid_line\nanother_bad";

        Map<String, Object> result = adminService.batchAddUser(userList);

        assertEquals(0, result.get("successCount"));
        List<?> failures = (List<?>) result.get("failureList");
        assertEquals(2, failures.size());
    }

    @Test
    void batchAddUser_emptyInput_returnsZero() {
        Map<String, Object> result = adminService.batchAddUser("");

        assertEquals(0, result.get("successCount"));
        assertTrue(((List<?>) result.get("failureList")).isEmpty());
    }

    @Test
    void batchAddUser_nullInput_returnsZero() {
        Map<String, Object> result = adminService.batchAddUser(null);

        assertEquals(0, result.get("successCount"));
    }

    // ==================== deleteUser 测试 ====================

    @Test
    void deleteUser_success_softDeletes() {
        Users user = Users.builder()
                .userId(10L).username("todelete").status(0)
                .updateTime(java.time.LocalDateTime.now())
                .build();

        when(accountMapper.findByUsername("todelete")).thenReturn(user);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(10L)).thenReturn(List.of());
        when(fineMapper.getUnpaidByUserId(10L)).thenReturn(List.of());

        adminService.deleteUser("todelete", ADMIN_ID);

        ArgumentCaptor<Users> captor = ArgumentCaptor.forClass(Users.class);
        verify(accountMapper).updateUser(captor.capture());
        assertEquals(2, captor.getValue().getStatus()); // DELETED
    }

    @Test
    void deleteUser_selfDeletion_throwsException() {
        Users admin = Users.builder()
                .userId(ADMIN_ID).username("admin").status(0)
                .build();

        when(accountMapper.findByUsername("admin")).thenReturn(admin);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminService.deleteUser("admin", ADMIN_ID));
        assertEquals("管理员不能删除自己的账号", ex.getMessage());
    }

    @Test
    void deleteUser_hasUnreturnedBooks_throwsException() {
        Users user = Users.builder()
                .userId(10L).username("borrower").status(0)
                .updateTime(java.time.LocalDateTime.now())
                .build();
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(1L).userId(10L).status(0) // 借阅中
                .build();

        when(accountMapper.findByUsername("borrower")).thenReturn(user);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(10L)).thenReturn(List.of(record));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminService.deleteUser("borrower", ADMIN_ID));
        assertEquals("该用户还有未归还的图书，无法删除", ex.getMessage());
    }

    @Test
    void deleteUser_hasUnpaidFines_throwsException() {
        Users user = Users.builder()
                .userId(10L).username("debtor").status(0)
                .updateTime(java.time.LocalDateTime.now())
                .build();
        Fine fine = Fine.builder()
                .fineId(1L).userId(10L).amount(java.math.BigDecimal.valueOf(5)).status("UNPAID")
                .build();

        when(accountMapper.findByUsername("debtor")).thenReturn(user);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(10L)).thenReturn(List.of());
        when(fineMapper.getUnpaidByUserId(10L)).thenReturn(List.of(fine));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> adminService.deleteUser("debtor", ADMIN_ID));
        assertEquals("该用户还有未缴纳的罚款，无法删除", ex.getMessage());
    }
}
