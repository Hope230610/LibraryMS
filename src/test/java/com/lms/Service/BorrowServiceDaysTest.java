package com.lms.Service;

import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookCopyMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Users;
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
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BorrowServiceDaysTest {

    @InjectMocks
    private BorrowServiceImpl borrowService;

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

    @BeforeEach
    void setUp() {
        ThreadLocalUtil.remove();
    }

    @AfterEach
    void tearDown() {
        ThreadLocalUtil.remove();
    }

    @Test
    void adminApproveBorrow_usesRequestedDaysForReturnDate() {
        Long userId = 1L;
        Long bookId = 2L;
        Long copyId = 3L;

        when(fineService.hasUnpaidFines(userId)).thenReturn(false);
        when(bookMapper.selectBookById(bookId)).thenReturn(Book.builder().bookId(bookId).title("book").build());
        when(bookCopyMapper.selectByBookId(bookId)).thenReturn(List.of(
                BookCopy.builder().copyId(copyId).bookId(bookId).status("AVAILABLE").build()
        ));
        when(accountMapper.getUserById(userId)).thenReturn(Users.builder().userId(userId).email("").build());

        borrowService.adminApproveBorrow(userId, bookId, 45);

        ArgumentCaptor<BorrowRecord> recordCaptor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).insertBorrowRecord(recordCaptor.capture());
        BorrowRecord inserted = recordCaptor.getValue();

        assertEquals(inserted.getBorrowDate().plusDays(45), inserted.getReturnDate());
        verify(bookCopyMapper).updateStatus(copyId, "BORROWED");
    }

    @Test
    void userApplyRenew_usesRequestedDaysAsRenewApplyDays() {
        Long currentUserId = 99L;
        Long recordId = 10L;

        ThreadLocalUtil.set(currentUserId);
        BorrowRecord record = BorrowRecord.builder()
                .borrowRecordId(recordId)
                .userId(currentUserId)
                .bookId(200L)
                .status(0)
                .renewCount(0)
                .returnDate(LocalDate.now().plusDays(7))
                .build();

        when(borrowRecordMapper.selectBorrowRecordById(recordId)).thenReturn(record);
        when(bookReservationMapper.getByBookId(200L)).thenReturn(Collections.emptyList());

        borrowService.userApplyRenew(recordId, 33);

        ArgumentCaptor<BorrowRecord> recordCaptor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateBorrowRecord(recordCaptor.capture());
        BorrowRecord updated = recordCaptor.getValue();

        assertEquals(33, updated.getRenewApplyDays());
        assertEquals(0, updated.getRenewApplyStatus());
    }
}
