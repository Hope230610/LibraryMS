package com.lms.Function;

import com.lms.Mapper.BookReservationMapper;
import com.lms.Model.Dto.PurchaseSuggestionDTO;
import com.lms.Service.BookService;
import com.lms.Service.BorrowService;
import com.lms.Service.FineService;
import com.lms.Service.PurchaseSuggestionService;
import com.lms.Service.ReportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BookToolsPermissionTest {

    private ToolRegistry toolRegistry;
    private BookTools bookTools;
    private PurchaseSuggestionService purchaseSuggestionService;
    private ReportService reportService;

    @BeforeEach
    void setUp() throws Exception {
        toolRegistry = new ToolRegistry();
        bookTools = new BookTools(toolRegistry);

        setField(bookTools, "bookService", mock(BookService.class));
        setField(bookTools, "borrowService", mock(BorrowService.class));
        setField(bookTools, "fineService", mock(FineService.class));
        purchaseSuggestionService = mock(PurchaseSuggestionService.class);
        reportService = mock(ReportService.class);
        setField(bookTools, "purchaseSuggestionService", purchaseSuggestionService);
        setField(bookTools, "reportService", reportService);
        setField(bookTools, "bookReservationMapper", mock(BookReservationMapper.class));

        bookTools.registerTools();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userRole_cannotAccessPurchaseSuggestions() {
        setAuthRole("ROLE_USER");

        ToolRegistry.ToolResult result = toolRegistry.execute("get_purchase_suggestions", Map.of("limit", 5));

        assertFalse(result.isSuccess());
        verifyNoInteractions(purchaseSuggestionService);
    }

    @Test
    void userRole_cannotAccessStatsSummary() {
        setAuthRole("ROLE_USER");

        ToolRegistry.ToolResult result = toolRegistry.execute("get_stats_summary", Map.of("type", "BORROW"));

        assertFalse(result.isSuccess());
        verifyNoInteractions(reportService);
    }

    @Test
    void adminRole_canAccessAdminTools() {
        setAuthRole("ROLE_ADMIN");
        when(purchaseSuggestionService.getSuggestions()).thenReturn(List.of(
                PurchaseSuggestionDTO.builder()
                        .bookId(1L)
                        .title("book")
                        .currentStock(1)
                        .monthlyBorrowCount(10L)
                        .growthRate(BigDecimal.valueOf(1.2))
                        .suggestedPurchaseQty(3)
                        .priority("HIGH")
                        .reason("demand")
                        .build()
        ));
        when(reportService.generateBorrowSummary()).thenReturn("summary");

        ToolRegistry.ToolResult purchaseResult = toolRegistry.execute("get_purchase_suggestions", Map.of("limit", 1));
        ToolRegistry.ToolResult statsResult = toolRegistry.execute("get_stats_summary", Map.of("type", "BORROW"));

        assertTrue(purchaseResult.isSuccess());
        assertTrue(statsResult.isSuccess());
        verify(purchaseSuggestionService).getSuggestions();
        verify(reportService).generateBorrowSummary();
    }

    private void setAuthRole(String role) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                1L,
                null,
                List.of(new SimpleGrantedAuthority(role))
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
