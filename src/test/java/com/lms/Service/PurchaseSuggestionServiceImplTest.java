package com.lms.Service;

import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Model.Dto.PurchaseSuggestionDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Service.impl.PurchaseSuggestionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseSuggestionServiceImplTest {

    @Mock
    private BookMapper bookMapper;
    @Mock
    private BorrowRecordMapper borrowRecordMapper;
    @Mock
    private AIAnalysisService aiAnalysisService;

    private PurchaseSuggestionServiceImpl purchaseSuggestionService;

    @BeforeEach
    void setUp() {
        purchaseSuggestionService = new PurchaseSuggestionServiceImpl(
                bookMapper,
                borrowRecordMapper,
                aiAnalysisService
        );
    }

    @Test
    void getSuggestionsWithAIReasons_populatesAiReasonWhenAnalysisSucceeds() {
        mockSuggestionSource();
        when(aiAnalysisService.generatePurchaseSuggestionAIReason(anyMap())).thenReturn("建议适度增加采购量");

        List<PurchaseSuggestionDTO> result = purchaseSuggestionService.getSuggestionsWithAIReasons();

        assertEquals(1, result.size());
        assertEquals("建议适度增加采购量", result.get(0).getAiReason());
        assertEquals("HIGH", result.get(0).getPriority());
    }

    @Test
    void getSuggestionsWithAIReasons_fallsBackWhenAnalysisFails() {
        mockSuggestionSource();
        when(aiAnalysisService.generatePurchaseSuggestionAIReason(anyMap()))
                .thenThrow(new IllegalStateException("llm unavailable"));

        List<PurchaseSuggestionDTO> result = purchaseSuggestionService.getSuggestionsWithAIReasons();

        assertEquals(1, result.size());
        assertEquals("AI分析暂时不可用", result.get(0).getAiReason());
    }

    @Test
    void exportSuggestionsWithAIReasonsCsv_containsAiReasonHeaderAndValue() {
        mockSuggestionSource();
        when(aiAnalysisService.generatePurchaseSuggestionAIReason(anyMap())).thenReturn("建议适度增加采购量");

        String csv = purchaseSuggestionService.exportSuggestionsWithAIReasonsCsv();

        assertTrue(csv.contains("ai_reason"));
        assertTrue(csv.contains("建议适度增加采购量"));
        assertTrue(csv.contains("高频借阅且库存偏低，建议优先补货"));
    }

    private void mockSuggestionSource() {
        Book book = Book.builder()
                .bookId(1L)
                .title("Java 编程思想")
                .stock(2)
                .build();

        YearMonth currentMonth = YearMonth.now();
        List<BorrowRecord> records = List.of(
                borrowRecord(1L, currentMonth.atDay(1)),
                borrowRecord(1L, currentMonth.atDay(2)),
                borrowRecord(1L, currentMonth.atDay(3)),
                borrowRecord(1L, currentMonth.atDay(4)),
                borrowRecord(1L, currentMonth.atDay(5))
        );

        when(bookMapper.selectAllBooks()).thenReturn(List.of(book));
        when(borrowRecordMapper.selectAllBorrowRecords()).thenReturn(records);
    }

    private BorrowRecord borrowRecord(Long bookId, LocalDate borrowDate) {
        return BorrowRecord.builder()
                .bookId(bookId)
                .borrowDate(borrowDate)
                .build();
    }
}
