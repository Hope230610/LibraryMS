package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.*;
import com.lms.Model.Dto.BookDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BookCollection;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.Category;
import com.lms.Service.impl.BookServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * BookService 全面测试
 * 覆盖：图书添加、搜索、详情、收藏、取消收藏、高级查询
 */
@ExtendWith(MockitoExtension.class)
class BookServiceImplTest {

    @Mock
    private BookMapper bookMapper;
    @Mock
    private BookCollectionMapper bookCollectionMapper;
    @Mock
    private BookCopyMapper bookCopyMapper;
    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private BookReservationMapper bookReservationMapper;
    @Mock
    private BorrowRecordMapper borrowRecordMapper;

    @InjectMocks
    private BookServiceImpl bookService;

    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_BOOK_ID = 10L;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(TEST_USER_ID, null, List.of()));
    }

    @AfterEach
    void tearDown() {
        com.lms.Utils.ThreadLocalUtil.remove();
        SecurityContextHolder.clearContext();
    }

    // ==================== addBook 测试 ====================

    @Test
    void addBook_success_createsBookAndCopies() {
        BookDTO dto = new BookDTO();
        dto.setTitle("Java核心技术");
        dto.setAuthor("Cay S. Horstmann");
        dto.setIsbn("978-7-111-52148-4");
        dto.setCategoryId(10L);
        dto.setStock(3);
        dto.setPublisher("机械工业出版社");
        dto.setDescription("Java经典书籍");

        when(categoryMapper.selectCategoryById(10L))
                .thenReturn(Category.builder().categoryId(10L).build());
        when(bookMapper.selectBookByIsbn("978-7-111-52148-4")).thenReturn(null);
        doAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setBookId(100L);
            return null;
        }).when(bookMapper).insertBook(any(Book.class));

        bookService.addBook(dto);

        ArgumentCaptor<Book> bookCaptor = ArgumentCaptor.forClass(Book.class);
        verify(bookMapper).insertBook(bookCaptor.capture());

        Book inserted = bookCaptor.getValue();
        assertEquals("Java核心技术", inserted.getTitle());
        assertEquals(3, inserted.getStock());
        assertEquals(3, inserted.getQuantity());
    }

    @Test
    void addBook_duplicateIsbn_throwsException() {
        BookDTO dto = new BookDTO();
        dto.setTitle("Duplicate Book");
        dto.setIsbn("123-456-789");
        dto.setStock(1);

        when(bookMapper.selectBookByIsbn("123-456-789"))
                .thenReturn(Book.builder().bookId(1L).build());

        BusinessException ex = assertThrows(BusinessException.class, () -> bookService.addBook(dto));
        assertEquals("ISBN已存在，请勿重复添加同一本书", ex.getMessage());
    }

    @Test
    void addBook_invalidCategory_throwsException() {
        BookDTO dto = new BookDTO();
        dto.setTitle("Book");
        dto.setCategoryId(999L);
        dto.setStock(1);

        when(categoryMapper.selectCategoryById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> bookService.addBook(dto));
        assertEquals("分类不存在", ex.getMessage());
    }

    @Test
    void addBook_noIsbn_noCopiesCreated() {
        BookDTO dto = new BookDTO();
        dto.setTitle("无ISBN图书");
        dto.setStock(5);

        doAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setBookId(200L);
            return null;
        }).when(bookMapper).insertBook(any(Book.class));

        bookService.addBook(dto);

        verify(bookCopyMapper, never()).batchInsert(anyList());
    }

    @Test
    void addBook_zeroStock_noCopiesCreated() {
        BookDTO dto = new BookDTO();
        dto.setTitle("零库存图书");
        dto.setIsbn("000-000-000");
        dto.setStock(0);

        when(bookMapper.selectBookByIsbn("000-000-000")).thenReturn(null);
        doAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setBookId(300L);
            return null;
        }).when(bookMapper).insertBook(any(Book.class));

        bookService.addBook(dto);

        verify(bookCopyMapper, never()).batchInsert(anyList());
    }

    @Test
    void addBook_negativeStock_treatedAsZero() {
        BookDTO dto = new BookDTO();
        dto.setTitle("负库存图书");
        dto.setIsbn("111-111-111");
        dto.setStock(-5);

        when(bookMapper.selectBookByIsbn("111-111-111")).thenReturn(null);
        doAnswer(inv -> {
            Book b = inv.getArgument(0);
            b.setBookId(400L);
            return null;
        }).when(bookMapper).insertBook(any(Book.class));

        bookService.addBook(dto);

        ArgumentCaptor<Book> bookCaptor = ArgumentCaptor.forClass(Book.class);
        verify(bookMapper).insertBook(bookCaptor.capture());
        assertEquals(0, bookCaptor.getValue().getStock());
    }

    // ==================== queryBooks 测试 ====================

    @Test
    void queryBooks_withKeyword_returnsBooksWithStats() {
        Book book1 = Book.builder().bookId(1L).title("Java").stock(5).build();
        Book book2 = Book.builder().bookId(2L).title("JavaScript").stock(3).build();

        when(bookMapper.selectBooks("Java")).thenReturn(List.of(book1, book2));

        when(bookCopyMapper.countByBookId(1L)).thenReturn(5);
        when(bookCopyMapper.countByBookIdAndStatus(1L, "AVAILABLE")).thenReturn(3);
        when(bookCopyMapper.countByBookIdAndStatus(1L, "BORROWED")).thenReturn(2);
        when(bookReservationMapper.getByBookId(1L)).thenReturn(Collections.emptyList());

        when(bookCopyMapper.countByBookId(2L)).thenReturn(3);
        when(bookCopyMapper.countByBookIdAndStatus(2L, "AVAILABLE")).thenReturn(1);
        when(bookCopyMapper.countByBookIdAndStatus(2L, "BORROWED")).thenReturn(2);
        when(bookReservationMapper.getByBookId(2L)).thenReturn(Collections.emptyList());

        List<Book> result = bookService.queryBooks("Java");

        assertEquals(2, result.size());
        assertEquals(5, result.get(0).getTotalCopies());
        assertEquals(3, result.get(0).getAvailableCopies());
        assertEquals(2, result.get(0).getBorrowedCopies());
    }

    @Test
    void queryBooks_nullKeyword_returnsAll() {
        when(bookMapper.selectBooks(null)).thenReturn(List.of());
        List<Book> result = bookService.queryBooks(null);
        assertTrue(result.isEmpty());
    }

    @Test
    void queryBooks_emptyList_returnsEmpty() {
        when(bookMapper.selectBooks("nonexistent")).thenReturn(Collections.emptyList());
        List<Book> result = bookService.queryBooks("nonexistent");
        assertTrue(result.isEmpty());
    }

    // ==================== getBookById 测试 ====================

    @Test
    void getBookById_exists_returnsBookWithStats() {
        Book book = Book.builder().bookId(TEST_BOOK_ID).title("Test Book").stock(10).build();
        when(bookMapper.selectBookById(TEST_BOOK_ID)).thenReturn(book);
        when(bookCopyMapper.countByBookId(TEST_BOOK_ID)).thenReturn(10);
        when(bookCopyMapper.countByBookIdAndStatus(TEST_BOOK_ID, "AVAILABLE")).thenReturn(7);
        when(bookCopyMapper.countByBookIdAndStatus(TEST_BOOK_ID, "BORROWED")).thenReturn(3);
        when(bookReservationMapper.getByBookId(TEST_BOOK_ID)).thenReturn(Collections.emptyList());

        Book result = bookService.getBookById(TEST_BOOK_ID);

        assertEquals("Test Book", result.getTitle());
        assertEquals(10, result.getTotalCopies());
        assertEquals(7, result.getAvailableCopies());
        assertEquals(3, result.getBorrowedCopies());
    }

    @Test
    void getBookById_notExists_throwsException() {
        when(bookMapper.selectBookById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> bookService.getBookById(999L));
        assertEquals("图书不存在", ex.getMessage());
    }

    // ==================== 收藏测试 ====================

    @Test
    void collectBook_success_addsCollection() {
        Long userId = TEST_USER_ID;
        Long bookId = TEST_BOOK_ID;

        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(userId, null, List.of()));

        when(bookMapper.selectBookById(bookId))
                .thenReturn(Book.builder().bookId(bookId).title("Book").build());
        when(bookCollectionMapper.countByUserIdAndBookId(userId, bookId)).thenReturn(0);

        bookService.collectBook(bookId);

        ArgumentCaptor<BookCollection> captor = ArgumentCaptor.forClass(BookCollection.class);
        verify(bookCollectionMapper).insert(captor.capture());
        assertEquals(userId, captor.getValue().getUserId());
        assertEquals(bookId, captor.getValue().getBookId());
    }

    @Test
    void collectBook_alreadyCollected_throwsException() {
        Long userId = TEST_USER_ID;
        Long bookId = TEST_BOOK_ID;

        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(userId, null, List.of()));

        when(bookMapper.selectBookById(bookId))
                .thenReturn(Book.builder().bookId(bookId).title("Book").build());
        when(bookCollectionMapper.countByUserIdAndBookId(userId, bookId)).thenReturn(1);

        BusinessException ex = assertThrows(BusinessException.class, () -> bookService.collectBook(bookId));
        assertEquals("已收藏该图书", ex.getMessage());
    }

    @Test
    void collectBook_bookNotExists_throwsException() {
        Long userId = TEST_USER_ID;
        Long bookId = 999L;

        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(userId, null, List.of()));

        when(bookMapper.selectBookById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> bookService.collectBook(bookId));
        assertEquals("图书不存在", ex.getMessage());
    }

    @Test
    void cancelCollectBook_success_deletesCollection() {
        Long userId = TEST_USER_ID;
        Long bookId = TEST_BOOK_ID;

        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(userId, null, List.of()));

        bookService.cancelCollectBook(bookId);

        verify(bookCollectionMapper).deleteByUserIdAndBookId(userId, bookId);
    }

    // ==================== 收藏队列长度统计 ====================

    @Test
    void queryBooks_withReservationQueue_showsQueueLength() {
        Book book = Book.builder().bookId(5L).title("热门图书").stock(1).build();

        when(bookMapper.selectBooks("热门")).thenReturn(List.of(book));
        when(bookCopyMapper.countByBookId(5L)).thenReturn(1);
        when(bookCopyMapper.countByBookIdAndStatus(5L, "AVAILABLE")).thenReturn(0);
        when(bookCopyMapper.countByBookIdAndStatus(5L, "BORROWED")).thenReturn(1);
        // 有3个预约
        when(bookReservationMapper.getByBookId(5L)).thenReturn(List.of(
                BookReservation.builder().bookReservationId(1L).status("PENDING").build(),
                BookReservation.builder().bookReservationId(2L).status("NOTIFIED").build(),
                BookReservation.builder().bookReservationId(3L).status("PENDING").build()
        ));

        List<Book> result = bookService.queryBooks("热门");

        assertEquals(1, result.size());
        // queueLength = 3 (2 PENDING + 1 NOTIFIED)
        assertEquals(3, result.get(0).getReservationQueueLength());
    }
}
