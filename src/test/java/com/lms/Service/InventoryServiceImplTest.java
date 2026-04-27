package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.*;
import com.lms.Model.Entity.*;
import com.lms.Service.impl.InventoryServiceImpl;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * InventoryService 全面测试
 * 覆盖：图书入库、报废、低库存告警、库存日志
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InventoryServiceImplTest {

    @Mock
    private BookMapper bookMapper;
    @Mock
    private BookCopyMapper bookCopyMapper;
    @Mock
    private InventoryLogMapper inventoryLogMapper;

    @InjectMocks
    private InventoryServiceImpl inventoryService;

    private static final Long TEST_BOOK_ID = 10L;
    private static final Long TEST_USER_ID = 1L;

    @BeforeEach
    void setUp() {
        // Mock SecurityContextHolder for getCurrentUserId() fallback
        Authentication auth = mock(Authentication.class);
        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        when(auth.getPrincipal()).thenReturn(TEST_USER_ID);
        SecurityContextHolder.setContext(securityContext);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ==================== inbound 测试 ====================

    @Test
    void inbound_success_increasesStockAndCreatesCopies() {
        Book book = Book.builder()
                .bookId(TEST_BOOK_ID).title("图书").stock(5).quantity(5)
                .updateTime(LocalDateTime.now())
                .build();

        when(bookMapper.selectBookById(TEST_BOOK_ID)).thenReturn(book);
        doAnswer(inv -> null).when(bookMapper).updateBook(any(Book.class));

        inventoryService.inbound(TEST_BOOK_ID, 3, "新采购");

        ArgumentCaptor<Book> bookCaptor = ArgumentCaptor.forClass(Book.class);
        verify(bookMapper).updateBook(bookCaptor.capture());
        assertEquals(8, bookCaptor.getValue().getStock());
        assertEquals(8, bookCaptor.getValue().getQuantity());

        ArgumentCaptor<List<BookCopy>> copiesCaptor = ArgumentCaptor.forClass(List.class);
        verify(bookCopyMapper).batchInsert(copiesCaptor.capture());
        assertEquals(3, copiesCaptor.getValue().size());
    }

    @Test
    void inbound_zeroQuantity_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.inbound(TEST_BOOK_ID, 0, "reason"));
        assertEquals("入库数量必须大于0", ex.getMessage());
    }

    @Test
    void inbound_negativeQuantity_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.inbound(TEST_BOOK_ID, -5, "reason"));
        assertEquals("入库数量必须大于0", ex.getMessage());
    }

    @Test
    void inbound_bookNotExists_throwsException() {
        when(bookMapper.selectBookById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.inbound(999L, 5, "reason"));
        assertEquals("图书不存在", ex.getMessage());
    }

    @Test
    void inbound_logsInventoryChange() {
        Book book = Book.builder()
                .bookId(TEST_BOOK_ID).title("图书").stock(5).quantity(5)
                .updateTime(LocalDateTime.now())
                .build();

        when(bookMapper.selectBookById(TEST_BOOK_ID)).thenReturn(book);
        doAnswer(inv -> null).when(bookMapper).updateBook(any(Book.class));

        inventoryService.inbound(TEST_BOOK_ID, 2, "批量入库");

        ArgumentCaptor<InventoryLog> logCaptor = ArgumentCaptor.forClass(InventoryLog.class);
        verify(inventoryLogMapper).insert(logCaptor.capture());
        assertEquals(TEST_BOOK_ID, logCaptor.getValue().getBookId());
        assertEquals(2, logCaptor.getValue().getQuantity());
        assertEquals(TEST_USER_ID, logCaptor.getValue().getOperatorId());
    }

    // ==================== scrap 测试 ====================

    @Test
    void scrap_success_decreasesStockAndMarksCopies() {
        Book book = Book.builder()
                .bookId(TEST_BOOK_ID).title("图书").stock(10).quantity(10)
                .updateTime(LocalDateTime.now())
                .build();
        List<BookCopy> copies = List.of(
                BookCopy.builder().copyId(1L).bookId(TEST_BOOK_ID).status("AVAILABLE").build(),
                BookCopy.builder().copyId(2L).bookId(TEST_BOOK_ID).status("AVAILABLE").build(),
                BookCopy.builder().copyId(3L).bookId(TEST_BOOK_ID).status("BORROWED").build()
        );

        when(bookMapper.selectBookById(TEST_BOOK_ID)).thenReturn(book);
        doAnswer(inv -> null).when(bookMapper).updateBook(any(Book.class));
        when(bookCopyMapper.selectByBookId(TEST_BOOK_ID)).thenReturn(copies);

        inventoryService.scrap(TEST_BOOK_ID, 2, "损坏报废");

        ArgumentCaptor<Book> bookCaptor = ArgumentCaptor.forClass(Book.class);
        verify(bookMapper).updateBook(bookCaptor.capture());
        assertEquals(8, bookCaptor.getValue().getStock());

        verify(bookCopyMapper, times(2)).updateStatus(anyLong(), eq("SCRAPPED"));
    }

    @Test
    void scrap_insufficientStock_throwsException() {
        Book book = Book.builder()
                .bookId(TEST_BOOK_ID).title("图书").stock(1)
                .updateTime(LocalDateTime.now())
                .build();

        when(bookMapper.selectBookById(TEST_BOOK_ID)).thenReturn(book);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.scrap(TEST_BOOK_ID, 5, "reason"));
        assertEquals("库存不足，无法报废", ex.getMessage());
    }

    @Test
    void scrap_bookNotExists_throwsException() {
        when(bookMapper.selectBookById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.scrap(999L, 1, "reason"));
        assertEquals("图书不存在", ex.getMessage());
    }

    @Test
    void scrap_noAvailableCopies_throwsException() {
        Book book = Book.builder()
                .bookId(TEST_BOOK_ID).title("图书").stock(5)
                .updateTime(LocalDateTime.now())
                .build();
        List<BookCopy> copies = List.of(
                BookCopy.builder().copyId(1L).bookId(TEST_BOOK_ID).status("BORROWED").build()
        );

        when(bookMapper.selectBookById(TEST_BOOK_ID)).thenReturn(book);
        when(bookCopyMapper.selectByBookId(TEST_BOOK_ID)).thenReturn(copies);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> inventoryService.scrap(TEST_BOOK_ID, 1, "reason"));
        assertEquals("可用副本不足，无法报废指定数量", ex.getMessage());
    }

    // ==================== getLowStockBooks 测试 ====================

    @Test
    void getLowStockBooks_returnsFilteredBooks() {
        Book low1 = Book.builder().bookId(1L).title("低库存1").stock(2).build();
        Book low2 = Book.builder().bookId(2L).title("低库存2").stock(1).build();

        when(bookMapper.selectLowStockBooks(3)).thenReturn(List.of(low1, low2));

        List<Book> result = inventoryService.getLowStockBooks(3);
        assertEquals(2, result.size());
    }

    @Test
    void getLowStockBooks_noMatches_returnsEmpty() {
        when(bookMapper.selectLowStockBooks(10)).thenReturn(List.of());

        List<Book> result = inventoryService.getLowStockBooks(10);
        assertTrue(result.isEmpty());
    }
}
