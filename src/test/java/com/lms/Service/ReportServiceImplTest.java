package com.lms.Service;

import com.lms.Mapper.*;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Fine;
import com.lms.Service.impl.ReportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * ReportService 全面测试
 * 覆盖：借阅统计、热门图书、逾期分析、导出功能
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @Mock
    private BorrowRecordMapper borrowRecordMapper;
    @Mock
    private BookMapper bookMapper;
    @Mock
    private FineMapper fineMapper;
    @Mock
    private CommentMapper commentMapper;
    @Mock
    private BookReservationMapper bookReservationMapper;
    @Mock
    private com.lms.Service.AIAnalysisService aiAnalysisService;

    @InjectMocks
    private ReportServiceImpl reportService;

    // ==================== getBorrowStatistics 测试 ====================

    @Test
    void getBorrowStatistics_returnsDailyStats() {
        List<Map<String, Object>> dailyStats = List.of(
                Map.<String, Object>of("date", "2026-04-01", "count", 10),
                Map.<String, Object>of("date", "2026-04-02", "count", 15)
        );

        when(borrowRecordMapper.countBorrowByDate()).thenReturn(dailyStats);

        List<Map<String, Object>> result = reportService.getBorrowStatistics();

        assertEquals(2, result.size());
        assertEquals(10, result.get(0).get("count"));
    }

    @Test
    void getBorrowStatistics_empty_returnsEmpty() {
        when(borrowRecordMapper.countBorrowByDate()).thenReturn(List.of());

        List<Map<String, Object>> result = reportService.getBorrowStatistics();

        assertTrue(result.isEmpty());
    }

    // ==================== getPopularBooks 测试 ====================

    @Test
    void getPopularBooks_withLimit_returnsTopBooks() {
        List<Map<String, Object>> popularBooks = List.of(
                Map.<String, Object>of("book_id", 1L, "title", "Java核心技术", "borrow_count", 50),
                Map.<String, Object>of("book_id", 2L, "title", "Effective Java", "borrow_count", 45)
        );

        when(borrowRecordMapper.getPopularBooks(10)).thenReturn(popularBooks);

        List<Map<String, Object>> result = reportService.getPopularBooks(10);

        assertEquals(2, result.size());
        assertEquals("Java核心技术", result.get(0).get("title"));
    }

    @Test
    void getPopularBooks_customLimit_usesThatLimit() {
        when(borrowRecordMapper.getPopularBooks(5)).thenReturn(List.of());

        reportService.getPopularBooks(5);

        verify(borrowRecordMapper).getPopularBooks(5);
    }

    // ==================== getOverdueAnalysis 测试 ====================

    @Test
    void getOverdueAnalysis_returnsBorrowRecordEntities() {
        LocalDate returnDate = LocalDate.now().minusDays(5);
        List<BorrowRecord> overdueRecords = List.of(
                BorrowRecord.builder()
                        .borrowRecordId(1L).userId(1L).bookId(10L)
                        .returnDate(returnDate)
                        .build(),
                BorrowRecord.builder()
                        .borrowRecordId(2L).userId(2L).bookId(20L)
                        .returnDate(returnDate)
                        .build()
        );

        when(borrowRecordMapper.getOverdueRecords()).thenReturn(overdueRecords);

        List<BorrowRecord> result = reportService.getOverdueAnalysis();

        assertEquals(2, result.size());
        verify(borrowRecordMapper).getOverdueRecords();
    }

    @Test
    void getOverdueAnalysis_noOverdueRecords_returnsEmpty() {
        when(borrowRecordMapper.getOverdueRecords()).thenReturn(List.of());

        List<BorrowRecord> result = reportService.getOverdueAnalysis();

        assertTrue(result.isEmpty());
    }

    // ==================== exportBorrowStatisticsCsv 测试 ====================

    @Test
    void exportBorrowStatisticsCsv_returnsCsvString() {
        List<Map<String, Object>> stats = List.of(
                Map.<String, Object>of("date", "2026-04-01", "count", 10)
        );
        when(borrowRecordMapper.countBorrowByDate()).thenReturn(stats);

        String csv = reportService.exportBorrowStatisticsCsv();

        assertNotNull(csv);
        assertTrue(csv.contains("date"));
        assertTrue(csv.contains("2026-04-01"));
    }

    @Test
    void exportBorrowStatisticsCsv_emptyStats_returnsHeaderOnly() {
        when(borrowRecordMapper.countBorrowByDate()).thenReturn(List.of());

        String csv = reportService.exportBorrowStatisticsCsv();

        assertNotNull(csv);
        assertTrue(csv.contains("date"));
    }

    // ==================== exportPopularBooksCsv 测试 ====================

    @Test
    void exportPopularBooksCsv_withLimit_returnsCsvString() {
        List<Map<String, Object>> popularBooks = List.of(
                Map.<String, Object>of("book_id", 1L, "title", "Book", "borrow_count", 10)
        );
        when(borrowRecordMapper.getPopularBooks(10)).thenReturn(popularBooks);

        String csv = reportService.exportPopularBooksCsv(10);

        assertNotNull(csv);
        assertTrue(csv.contains("title"));
        assertTrue(csv.contains("Book"));
    }

    @Test
    void exportPopularBooksCsv_customLimit_usesThatLimit() {
        when(borrowRecordMapper.getPopularBooks(5)).thenReturn(List.of());

        reportService.exportPopularBooksCsv(5);

        verify(borrowRecordMapper).getPopularBooks(5);
    }

    // ==================== dimension-stat 方法测试 ====================

    @Test
    void getFineStats_withDimensionAndDates_returnsAggregatedStats() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 4, 30);

        when(fineMapper.getAllFines()).thenReturn(List.of(
                Fine.builder().fineId(1L).amount(new BigDecimal("5.00")).status("PAID").build(),
                Fine.builder().fineId(2L).amount(new BigDecimal("10.00")).status("UNPAID").build()
        ));

        Map<String, Object> stats = reportService.getFineStats("status", start, end);

        assertNotNull(stats);
    }

    @Test
    void getCommentStats_withDimensionAndDates_returnsAggregatedStats() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 4, 30);

        when(commentMapper.selectAll()).thenReturn(List.of());

        Map<String, Object> stats = reportService.getCommentStats("month", start, end);

        assertNotNull(stats);
    }

    @Test
    void getReserveStats_withDimensionAndDates_returnsAggregatedStats() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 4, 30);

        when(bookReservationMapper.getAllReservations()).thenReturn(List.of());

        Map<String, Object> stats = reportService.getReserveStats("status", start, end);

        assertNotNull(stats);
    }
}
