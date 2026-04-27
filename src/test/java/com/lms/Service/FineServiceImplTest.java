package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.FineMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Entity.Fine;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.FineServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * FineService 全面测试
 * 覆盖：支付罚款、管理员减免罚款
 */
@ExtendWith(MockitoExtension.class)
class FineServiceImplTest {

    @Mock
    private FineMapper fineMapper;
    @Mock
    private BorrowRecordMapper borrowRecordMapper;
    @Mock
    private BookMapper bookMapper;
    @Mock
    private AccountMapper accountMapper;
    @Mock
    private JavaMailSender mailSender;
    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @InjectMocks
    private FineServiceImpl fineService;

    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_FINE_ID = 100L;
    private static final String MAIL_FROM = "library@example.com";

    @BeforeEach
    void setUp() throws Exception {
        com.lms.Utils.ThreadLocalUtil.set(TEST_USER_ID);
        // 通过反射设置 mailFrom
        var field = FineServiceImpl.class.getDeclaredField("mailFrom");
        field.setAccessible(true);
        field.set(fineService, MAIL_FROM);
    }

    @AfterEach
    void tearDown() {
        com.lms.Utils.ThreadLocalUtil.remove();
    }

    // ==================== payFine 测试 ====================

    @Test
    void payFine_success_updatesFineStatus() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("5.00")).status("UNPAID")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);

        fineService.payFine(TEST_FINE_ID);

        ArgumentCaptor<Fine> captor = ArgumentCaptor.forClass(Fine.class);
        verify(fineMapper).update(captor.capture());
        assertEquals("PAID", captor.getValue().getStatus());
        assertNotNull(captor.getValue().getPaymentDate());
    }

    @Test
    void payFine_alreadyPaid_throwsException() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("5.00")).status("PAID")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.payFine(TEST_FINE_ID));
        assertEquals("此罚款已支付", ex.getMessage());
    }

    @Test
    void payFine_notExists_throwsException() {
        when(fineMapper.getFineById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.payFine(999L));
        assertEquals("罚款不存在", ex.getMessage());
    }

    @Test
    void payFine_notOwner_throwsException() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(999L) // 不是当前用户
                .amount(new BigDecimal("5.00")).status("UNPAID")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.payFine(TEST_FINE_ID));
        assertEquals("您没有权限支付此罚款", ex.getMessage());
    }

    @Test
    void payFine_notLoggedIn_throwsException() {
        com.lms.Utils.ThreadLocalUtil.remove();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.payFine(TEST_FINE_ID));
        assertEquals("用户未登录", ex.getMessage());
    }

    // ==================== adminReduceFine 测试 ====================

    @Test
    void adminReduceFine_success_reducesAmount() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("10.00")).status("UNPAID")
                .build();
        Users user = Users.builder()
                .userId(TEST_USER_ID).email("user@example.com").username("user")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);
        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);

        fineService.adminReduceFine(TEST_FINE_ID, new BigDecimal("5.00"));

        ArgumentCaptor<Fine> captor = ArgumentCaptor.forClass(Fine.class);
        verify(fineMapper).update(captor.capture());
        assertEquals(0, new BigDecimal("5.00").compareTo(captor.getValue().getAmount()));
        // 状态仍为UNPAID
        assertEquals("UNPAID", captor.getValue().getStatus());
    }

    @Test
    void adminReduceFine_reduceToZero_success() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("5.00")).status("UNPAID")
                .build();
        Users user = Users.builder()
                .userId(TEST_USER_ID).email("user@example.com").username("user")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);
        when(accountMapper.getUserById(TEST_USER_ID)).thenReturn(user);

        fineService.adminReduceFine(TEST_FINE_ID, new BigDecimal("5.00"));

        ArgumentCaptor<Fine> captor = ArgumentCaptor.forClass(Fine.class);
        verify(fineMapper).update(captor.capture());
        assertEquals(0, BigDecimal.ZERO.compareTo(captor.getValue().getAmount()));
    }

    @Test
    void adminReduceFine_exceedAmount_throwsException() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("5.00")).status("UNPAID")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.adminReduceFine(TEST_FINE_ID, new BigDecimal("6.00")));
        assertEquals("减免金额不能超过原罚款金额", ex.getMessage());
    }

    @Test
    void adminReduceFine_zeroAmount_throwsException() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("5.00")).status("UNPAID")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.adminReduceFine(TEST_FINE_ID, BigDecimal.ZERO));
        assertEquals("减免金额必须大于0", ex.getMessage());
    }

    @Test
    void adminReduceFine_negativeAmount_throwsException() {
        Fine fine = Fine.builder()
                .fineId(TEST_FINE_ID).userId(TEST_USER_ID)
                .amount(new BigDecimal("5.00")).status("UNPAID")
                .build();

        when(fineMapper.getFineById(TEST_FINE_ID)).thenReturn(fine);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.adminReduceFine(TEST_FINE_ID, new BigDecimal("-1.00")));
        assertEquals("减免金额必须大于0", ex.getMessage());
    }

    @Test
    void adminReduceFine_notExists_throwsException() {
        when(fineMapper.getFineById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> fineService.adminReduceFine(999L, new BigDecimal("1.00")));
        assertEquals("罚款不存在", ex.getMessage());
    }
}
