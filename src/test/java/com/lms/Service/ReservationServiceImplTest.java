package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookCopyMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Model.Dto.BookReservationDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.ReservationServiceImpl;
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
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ReservationService 全面测试
 * 覆盖：预约图书、取消预约、查看预约队列、管理员完成预约
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReservationServiceImplTest {

    @Mock
    private BookReservationMapper bookReservationMapper;
    @Mock
    private BookMapper bookMapper;
    @Mock
    private AccountMapper accountMapper;
    @Mock
    private BookCopyMapper bookCopyMapper;
    @Mock
    private BorrowRecordMapper borrowRecordMapper;
    @Mock
    private FineService fineService;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, Object> valueOperations;
    @Mock
    private ListOperations<String, Object> listOperations;
    @Mock
    private org.springframework.mail.javamail.JavaMailSender mailSender;

    @InjectMocks
    private ReservationServiceImpl reservationService;

    private static final Long USER_ID = 1L;
    private static final Long BOOK_ID = 10L;

    @BeforeEach
    void setUp() throws Exception {
        ThreadLocalUtil.set(USER_ID);

        // Use lenient() for redis mocks to avoid stubbing errors
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        lenient().when(redisTemplate.opsForList()).thenReturn(listOperations);

        var field = ReservationServiceImpl.class.getDeclaredField("mailFrom");
        field.setAccessible(true);
        field.set(reservationService, "library@example.com");
    }

    @AfterEach
    void tearDown() {
        ThreadLocalUtil.remove();
    }

    // ==================== reserveBook 测试 ====================

    @Test
    void reserveBook_success_createsReservation() {
        Users user = Users.builder()
                .userId(USER_ID).status(0).emailVerified((byte) 1)
                .email("user@example.com").name("用户").build();
        Book book = Book.builder()
                .bookId(BOOK_ID).title("热门图书").build();
        List<BookCopy> copies = List.of(
                BookCopy.builder().copyId(1L).status("BORROWED").build()
        );

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(borrowRecordMapper.selectBorrowRecordsByUserId(USER_ID)).thenReturn(List.of());
        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of());
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(false);
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(book);
        when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        when(bookCopyMapper.selectByBookId(BOOK_ID)).thenReturn(copies);
        when(listOperations.rightPush(anyString(), anyString())).thenReturn(1L);
        when(listOperations.size(anyString())).thenReturn(1L);

        reservationService.reserveBook(BOOK_ID);

        ArgumentCaptor<BookReservation> captor = ArgumentCaptor.forClass(BookReservation.class);
        verify(bookReservationMapper).insertBookReservation(captor.capture());

        BookReservation res = captor.getValue();
        assertEquals(USER_ID, res.getUserId());
        assertEquals(BOOK_ID, res.getBookId());
        assertEquals("PENDING", res.getStatus());
    }

    @Test
    void reserveBook_bookNotExists_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(0).emailVerified((byte) 1).build();

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(bookMapper.selectBookById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reservationService.reserveBook(999L));
        assertEquals("图书不存在", ex.getMessage());
    }

    @Test
    void reserveBook_bookAvailable_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(0).emailVerified((byte) 1).build();
        Book book = Book.builder()
                .bookId(BOOK_ID).title("图书").build();
        List<BookCopy> copies = List.of(
                BookCopy.builder().copyId(1L).status("AVAILABLE").build()
        );

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(false);
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(book);
        when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        when(bookCopyMapper.selectByBookId(BOOK_ID)).thenReturn(copies);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reservationService.reserveBook(BOOK_ID));
        assertEquals("该图书有可用副本，无需预约", ex.getMessage());
    }

    @Test
    void reserveBook_alreadyReserved_throwsException() {
        Users user = Users.builder()
                .userId(USER_ID).status(0).emailVerified((byte) 1).build();
        Book book = Book.builder()
                .bookId(BOOK_ID).title("图书").build();
        BookReservation existing = BookReservation.builder()
                .bookReservationId(1L).userId(USER_ID).bookId(BOOK_ID)
                .status("PENDING").build();
        List<BookCopy> copies = List.of(
                BookCopy.builder().copyId(1L).status("BORROWED").build()
        );

        when(accountMapper.getUserById(USER_ID)).thenReturn(user);
        when(fineService.hasUnpaidFines(USER_ID)).thenReturn(false);
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(book);
        when(valueOperations.setIfAbsent(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        when(bookCopyMapper.selectByBookId(BOOK_ID)).thenReturn(copies);
        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of(existing));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reservationService.reserveBook(BOOK_ID));
        assertEquals("您已预约过该图书", ex.getMessage());
    }

    // ==================== cancelReservation 测试 ====================

    @Test
    void cancelReservation_success_setsCancelledStatus() {
        BookReservation reservation = BookReservation.builder()
                .bookReservationId(5L).userId(USER_ID).bookId(BOOK_ID)
                .status("PENDING").build();

        when(bookReservationMapper.getReservationById(5L)).thenReturn(reservation);

        reservationService.cancelReservation(5L);

        ArgumentCaptor<BookReservation> captor = ArgumentCaptor.forClass(BookReservation.class);
        verify(bookReservationMapper).update(captor.capture());
        assertEquals("CANCELLED", captor.getValue().getStatus());
    }

    @Test
    void cancelReservation_notOwner_throwsException() {
        BookReservation reservation = BookReservation.builder()
                .bookReservationId(5L).userId(999L)
                .status("PENDING").build();

        when(bookReservationMapper.getReservationById(5L)).thenReturn(reservation);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reservationService.cancelReservation(5L));
        assertEquals("您没有权限取消此预约", ex.getMessage());
    }

    @Test
    void cancelReservation_notExists_throwsException() {
        when(bookReservationMapper.getReservationById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> reservationService.cancelReservation(999L));
        assertEquals("预约记录不存在", ex.getMessage());
    }

    // ==================== getMyReservations 测试 ====================

    @Test
    void getMyReservations_returnsDtoList() {
        BookReservation reservation = BookReservation.builder()
                .bookReservationId(1L).userId(USER_ID).bookId(BOOK_ID)
                .status("PENDING").reservationDate(new Date())
                .build();
        Book book = Book.builder().bookId(BOOK_ID).title("图书").build();
        Users user = Users.builder().userId(USER_ID).username("user").build();

        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of(reservation));
        when(bookMapper.selectBookById(BOOK_ID)).thenReturn(book);
        when(accountMapper.getUserById(USER_ID)).thenReturn(user);

        List<BookReservationDTO> result = reservationService.getMyReservations();

        assertEquals(1, result.size());
        assertEquals("图书", result.get(0).getBookName());
        assertEquals("PENDING", result.get(0).getStatus());
    }

    @Test
    void getMyReservations_empty_returnsEmptyList() {
        when(bookReservationMapper.getByUserId(USER_ID)).thenReturn(List.of());

        List<BookReservationDTO> result = reservationService.getMyReservations();

        assertTrue(result.isEmpty());
    }

    // ==================== adminQueue 测试 ====================

    @Test
    void adminQueue_returnsFilteredDtoList() {
        BookReservation res1 = BookReservation.builder()
                .bookReservationId(1L).userId(1L).bookId(BOOK_ID)
                .status("PENDING").reservationDate(new Date())
                .build();
        BookReservation res2 = BookReservation.builder()
                .bookReservationId(2L).userId(2L).bookId(BOOK_ID)
                .status("NOTIFIED").reservationDate(new Date())
                .build();
        BookReservation res3 = BookReservation.builder()
                .bookReservationId(3L).userId(3L).bookId(BOOK_ID)
                .status("CANCELLED").reservationDate(new Date())
                .build();

        when(bookReservationMapper.getByBookId(BOOK_ID))
                .thenReturn(List.of(res1, res2, res3));
        when(bookMapper.selectBookById(BOOK_ID))
                .thenReturn(Book.builder().bookId(BOOK_ID).title("图书").build());
        when(accountMapper.getUserById(1L))
                .thenReturn(Users.builder().userId(1L).username("user1").build());
        when(accountMapper.getUserById(2L))
                .thenReturn(Users.builder().userId(2L).username("user2").build());

        List<BookReservationDTO> result = reservationService.adminQueue(BOOK_ID);

        // CANCELLED status is filtered out
        assertEquals(2, result.size());
    }

    @Test
    void adminQueue_empty_returnsEmpty() {
        when(bookReservationMapper.getByBookId(999L)).thenReturn(List.of());

        List<BookReservationDTO> result = reservationService.adminQueue(999L);

        assertTrue(result.isEmpty());
    }
}
