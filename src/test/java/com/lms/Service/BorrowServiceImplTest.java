package com.lms.Service;

import com.lms.Constant.BorrowStatus;
import com.lms.Constant.UserStatus;
import com.lms.Exception.BusinessException;
import com.lms.Mapper.*;
import com.lms.Model.Entity.*;
import com.lms.Service.impl.BorrowServiceImpl;
import com.lms.Utils.ThreadLocalUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * BorrowService 全面测试
 * 覆盖：借阅申请、审批、拒绝、归还、续借、逾期罚款计算
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BorrowServiceImplTest {

    @Mock
    private BorrowRecordMapper borrowRecordMapper;
    @Mock
    private BookMapper bookMapper;
    @Mock
    private InventoryService inventoryService;
    @Mock
    private AccountMapper accountMapper;
    @Mock
    private FineService fineService;
    @Mock
    private BookReservationMapper bookReservationMapper;
    @Mock
    private BookCopyMapper bookCopyMapper;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private JavaMailSender mailSender;
    @Mock
    private com.lms.Mapper.FineMapper fineMapper;
    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private BorrowServiceImpl borrowService;

    private static final Long USER_ID = 1L;
    private static final Long ADMIN_ID = 2L;
    private static final Long BOOK_ID = 10L;
    private static final Long COPY_ID = 100L;
    private static final Long RECORD_ID = 200L;

    @BeforeEach
    void setUp() throws Exception {
        ThreadLocalUtil.set(USER_ID);

        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        var field = BorrowServiceImpl.class.getDeclaredField("mailFrom");
        field.setAccessible(true);
        field.set(borrowService, "library@example.com");
    }

    @AfterEach
    void tearDown() {
        ThreadLocalUtil.remove();
    }

    // ==================== userApplyBorrow 测试 ====================

    @Test
    void userApplyBorrow_success_createsPendingRecord() {
        Users user = Users.builder()
                .userId(USER_ID).status(UserStatus.NORMAL).emailVerified((byte) 1)
                .email("user@example.com").build();

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(false);
        when(bookCopyMapper.selectByBookId(BOOK_ID)).thenReturn(List.of(
                BookCopy.builder().copyId(COPY_ID).bookId(BOOK_ID).status("AVAILABLE").build()
        ));
        when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any(TimeUnit.class)))
                .thenReturn(true);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(USER_ID)).thenReturn(List.of());
        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of());

        borrowService.userApplyBorrow(BOOK_ID, null);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).insertBorrowRecord(captor.capture());

        BorrowRecord record = captor.getValue();
        assertEquals(USER_ID, record.getUserId());
        assertEquals(BOOK_ID, record.getBookId());
        assertEquals(BorrowStatus.PENDING_BORROW, record.getStatus());
        assertEquals(BorrowStatus.APPLY_PENDING, record.getApplyStatus());
    }

    @Test
    void userApplyBorrow_frozenUser_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(UserStatus.FROZEN).emailVerified((byte) 1).build();

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyBorrow(BOOK_ID, null));
        assertEquals("账户已冻结，无法借阅图书", ex.getMessage());
    }

    @Test
    void userApplyBorrow_emailNotVerified_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(UserStatus.NORMAL).emailVerified((byte) 0).build();

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyBorrow(BOOK_ID, null));
        assertEquals("邮箱未验证，无法借阅图书", ex.getMessage());
    }

    @Test
    void userApplyBorrow_hasUnpaidFines_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(UserStatus.NORMAL).emailVerified((byte) 1).build();

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyBorrow(BOOK_ID, null));
        assertEquals("您存在未缴纳的罚款，暂时无法借书", ex.getMessage());
    }

    @Test
    void userApplyBorrow_noAvailableCopy_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(UserStatus.NORMAL).emailVerified((byte) 1).build();

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(false);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(USER_ID)).thenReturn(List.of());
        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of());
        when(bookCopyMapper.selectByBookId(BOOK_ID)).thenReturn(List.of(
                BookCopy.builder().copyId(COPY_ID).bookId(BOOK_ID).status("BORROWED").build()
        ));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyBorrow(BOOK_ID, null));
        assertEquals("该图书暂无可用副本", ex.getMessage());
    }

    @Test
    void userApplyBorrow_atBorrowLimit_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(UserStatus.NORMAL).emailVerified((byte) 1).build();
        // User already has 10 borrow records
        List<BorrowRecord> records = Collections.nCopies(10,
                BorrowRecord.builder().borrowRecordId(1L).userId(USER_ID)
                        .status(BorrowStatus.BORROWING).applyStatus(BorrowStatus.APPLY_PENDING).build());

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(false);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(USER_ID)).thenReturn(records);
        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyBorrow(BOOK_ID, null));
        assertEquals("当前借阅和预约数量已达上限（10本），无法继续借阅", ex.getMessage());
    }

    // ==================== adminApproveApply 测试 ====================

    @Test
    void adminApproveApply_success_setsBorrowDatesAndStatus() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .copyId(COPY_ID).status(BorrowStatus.PENDING_BORROW).applyStatus(BorrowStatus.APPLY_PENDING)
                .returnDate(LocalDate.now().plusDays(30))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(accountMapper.getUserById(USER_ID)).thenReturn(Users.builder()
                .userId(USER_ID).email("user@example.com").build());
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(Book.builder().bookId(BOOK_ID).title("Book").build());

        borrowService.adminApproveApply(RECORD_ID);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(captor.capture());

        BorrowRecord updated = captor.getValue();
        assertEquals(BorrowStatus.BORROWING, updated.getStatus());
        assertEquals(BorrowStatus.APPLY_APPROVED, updated.getApplyStatus());
        assertEquals(LocalDate.now(), updated.getBorrowDate());

        verify(bookCopyMapper).updateStatus(COPY_ID, "BORROWED");
    }

    @Test
    void adminApproveApply_recordNotFound_throwsException() {
        when(borrowRecordMapper.selectBorrowRecordById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.adminApproveApply(999L));
        assertEquals("申请记录不存在或状态非法", ex.getMessage());
    }

    @Test
    void adminApproveApply_alreadyProcessed_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).applyStatus(BorrowStatus.APPLY_APPROVED)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.adminApproveApply(RECORD_ID));
        assertEquals("申请记录不存在或状态非法", ex.getMessage());
    }

    // ==================== adminRejectApply 测试 ====================

    @Test
    void adminRejectApply_success_setsRejectedStatus() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .copyId(COPY_ID).status(BorrowStatus.PENDING_BORROW).applyStatus(BorrowStatus.APPLY_PENDING)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(accountMapper.getUserById(USER_ID)).thenReturn(Users.builder()
                .userId(USER_ID).email("user@example.com").build());
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(Book.builder().bookId(BOOK_ID).title("Book").build());

        borrowService.adminRejectApply(RECORD_ID);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(captor.capture());
        assertEquals(2, captor.getValue().getApplyStatus());
        assertEquals(10, captor.getValue().getStatus()); // 申请被拒，status=10

        verify(bookCopyMapper).updateStatus(COPY_ID, "AVAILABLE");
    }

    // ==================== userApplyRenew 测试 ====================

    @Test
    void userApplyRenew_success_submitsRenewApplication() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .status(BorrowStatus.BORROWING).renewCount(0)
                .returnDate(LocalDate.now().plusDays(7))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(bookReservationMapper.getByBookId(BOOK_ID)).thenReturn(List.of());

        borrowService.userApplyRenew(RECORD_ID, 15);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(captor.capture());
        assertEquals(15, captor.getValue().getRenewApplyDays());
        assertEquals(BorrowStatus.APPLY_PENDING, captor.getValue().getRenewApplyStatus());
    }

    @Test
    void userApplyRenew_notOwner_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(999L)
                .status(BorrowStatus.BORROWING).renewCount(0)
                .returnDate(LocalDate.now().plusDays(7))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyRenew(RECORD_ID, 15));
        assertEquals("无权操作此借阅记录", ex.getMessage());
    }

    @Test
    void userApplyRenew_alreadyReturned_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID)
                .status(BorrowStatus.RETURNED).renewCount(0)
                .returnDate(LocalDate.now().plusDays(7))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyRenew(RECORD_ID, 15));
        assertEquals("仅借阅中的记录可以申请续借", ex.getMessage());
    }

    @Test
    void userApplyRenew_overdue_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .status(BorrowStatus.BORROWING).renewCount(0)
                .returnDate(LocalDate.now().minusDays(1))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyRenew(RECORD_ID, 15));
        assertEquals("逾期图书无法续借，请先归还", ex.getMessage());
    }

    @Test
    void userApplyRenew_hasReservationQueue_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .status(BorrowStatus.BORROWING).renewCount(0)
                .returnDate(LocalDate.now().plusDays(7))
                .build();

        BookReservation reservation = BookReservation.builder()
                .bookReservationId(1L).bookId(BOOK_ID).status("PENDING").build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(bookReservationMapper.getByBookId(BOOK_ID)).thenReturn(List.of(reservation));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userApplyRenew(RECORD_ID, 15));
        assertEquals("该图书有预约队列，无法续借", ex.getMessage());
    }

    // ==================== userRequestReturn 测试 ====================

    @Test
    void adminApproveRenew_success_extendsReturnDateAndClearsPendingRenewState() {
        LocalDate originalReturnDate = LocalDate.now().plusDays(14);
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .status(BorrowStatus.BORROWING).renewCount(1)
                .renewApplyDays(7).renewApplyStatus(BorrowStatus.APPLY_PENDING)
                .returnDate(originalReturnDate)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(accountMapper.getUserById(USER_ID)).thenReturn(Users.builder()
                .userId(USER_ID).email("").build());
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(Book.builder().bookId(BOOK_ID).title("Book").build());

        borrowService.adminApproveRenew(RECORD_ID);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(captor.capture());

        BorrowRecord updated = captor.getValue();
        assertEquals(originalReturnDate.plusDays(7), updated.getReturnDate());
        assertEquals(BorrowStatus.APPLY_APPROVED, updated.getRenewApplyStatus());
        assertNull(updated.getRenewApplyDays());
        assertEquals(2, updated.getRenewCount());
    }

    @Test
    void userRequestReturn_success() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID)
                .status(BorrowStatus.BORROWING)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        borrowService.userRequestReturn(RECORD_ID);

        verify(borrowRecordMapper).updateBorrowRecord(any());
    }

    @Test
    void userRequestReturn_notOwner_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(999L)
                .status(BorrowStatus.BORROWING)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userRequestReturn(RECORD_ID));
        assertEquals("无权操作此记录", ex.getMessage());
    }

    @Test
    void userRequestReturn_alreadyReturned_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID)
                .status(BorrowStatus.RETURNED)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.userRequestReturn(RECORD_ID));
        assertEquals("记录状态不可申请归还", ex.getMessage());
    }

    // ==================== adminConfirmReturn 测试 ====================

    @Test
    void adminConfirmReturn_onTime_createsNoFine() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .copyId(COPY_ID).status(BorrowStatus.BORROWING)
                .returnDate(LocalDate.now())
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(bookReservationMapper.getByBookId(BOOK_ID)).thenReturn(List.of());

        borrowService.adminConfirmReturn(RECORD_ID);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(captor.capture());
        assertEquals(BorrowStatus.RETURNED, captor.getValue().getStatus());
        assertEquals(LocalDate.now(), captor.getValue().getActualReturnDate());
        assertNull(captor.getValue().getFineAmount());
    }

    @Test
    void adminConfirmReturn_overdue_createsFine() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).userId(USER_ID).bookId(BOOK_ID)
                .copyId(COPY_ID).status(BorrowStatus.BORROWING)
                .returnDate(LocalDate.now().minusDays(5))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);
        when(bookReservationMapper.getByBookId(BOOK_ID)).thenReturn(List.of());

        borrowService.adminConfirmReturn(RECORD_ID);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(captor.capture());
        assertEquals(new BigDecimal("5.0"), captor.getValue().getFineAmount());
    }

    @Test
    void adminConfirmReturn_doubleConfirm_throwsException() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID).status(BorrowStatus.RETURNED)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.adminConfirmReturn(RECORD_ID));
        assertEquals("该借阅记录已归还，无法重复确认", ex.getMessage());
    }

    // ==================== adminComputeFine 测试 ====================

    @Test
    void adminComputeFine_previewCalculatesFineAmount() {
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(RECORD_ID)
                .returnDate(LocalDate.now().minusDays(3))
                .status(BorrowStatus.BORROWING)
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(RECORD_ID)).thenReturn(record);

        borrowService.adminComputeFine(RECORD_ID, 1.0);

        // Only calculates preview, does not persist
        verify(borrowRecordMapper, never()).updateBorrowRecord(any());
    }
}
