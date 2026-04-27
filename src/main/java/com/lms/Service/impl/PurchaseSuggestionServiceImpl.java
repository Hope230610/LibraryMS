package com.lms.Service.impl;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Model.Dto.PurchaseSuggestionDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Service.AIAnalysisService;
import com.lms.Service.PurchaseSuggestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PurchaseSuggestionServiceImpl implements PurchaseSuggestionService {

    private final BookMapper bookMapper;
    private final BorrowRecordMapper borrowRecordMapper;
    private final AIAnalysisService aiAnalysisService;

    @Override
    public List<PurchaseSuggestionDTO> getSuggestions() {
        List<Book> books = bookMapper.selectAllBooks();
        List<BorrowRecord> records = borrowRecordMapper.selectAllBorrowRecords();

        YearMonth currentMonth = YearMonth.now();
        YearMonth previousMonth = currentMonth.minusMonths(1);

        Map<Long, Long> currentMonthBorrowCount = new HashMap<>();
        Map<Long, Long> previousMonthBorrowCount = new HashMap<>();

        for (BorrowRecord record : records) {
            if (record.getBookId() == null || record.getBorrowDate() == null) {
                continue;
            }
            YearMonth ym = YearMonth.from(record.getBorrowDate());
            if (ym.equals(currentMonth)) {
                currentMonthBorrowCount.merge(record.getBookId(), 1L, Long::sum);
            } else if (ym.equals(previousMonth)) {
                previousMonthBorrowCount.merge(record.getBookId(), 1L, Long::sum);
            }
        }

        List<PurchaseSuggestionDTO> suggestions = new ArrayList<>();
        for (Book book : books) {
            Long bookId = book.getBookId();
            long currentCount = currentMonthBorrowCount.getOrDefault(bookId, 0L);
            long previousCount = previousMonthBorrowCount.getOrDefault(bookId, 0L);

            PurchaseSuggestionDTO suggestion = buildSuggestion(book, currentCount, previousCount);
            if (suggestion != null) {
                suggestions.add(suggestion);
            }
        }

        suggestions.sort(Comparator
                .comparingInt((PurchaseSuggestionDTO s) -> priorityWeight(s.getPriority())).reversed()
                .thenComparing(PurchaseSuggestionDTO::getMonthlyBorrowCount, Comparator.reverseOrder())
                .thenComparing(PurchaseSuggestionDTO::getCurrentStock, Comparator.nullsLast(Integer::compareTo)));
        return suggestions;
    }

    @Override
    public byte[] exportSuggestionsExcel() {
        List<PurchaseSuggestionDTO> suggestions = getSuggestions();
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("purchase_suggestions");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("book_id");
            header.createCell(1).setCellValue("title");
            header.createCell(2).setCellValue("current_stock");
            header.createCell(3).setCellValue("monthly_borrow_count");
            header.createCell(4).setCellValue("growth_rate");
            header.createCell(5).setCellValue("suggested_purchase_qty");
            header.createCell(6).setCellValue("priority");
            header.createCell(7).setCellValue("reason");

            int rowIdx = 1;
            for (PurchaseSuggestionDTO suggestion : suggestions) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(suggestion.getBookId() == null ? 0 : suggestion.getBookId());
                row.createCell(1).setCellValue(suggestion.getTitle() == null ? "" : suggestion.getTitle());
                row.createCell(2).setCellValue(suggestion.getCurrentStock() == null ? 0 : suggestion.getCurrentStock());
                row.createCell(3).setCellValue(suggestion.getMonthlyBorrowCount() == null ? 0 : suggestion.getMonthlyBorrowCount());
                row.createCell(4).setCellValue(suggestion.getGrowthRate() == null ? "0.00" : suggestion.getGrowthRate().toPlainString());
                row.createCell(5).setCellValue(suggestion.getSuggestedPurchaseQty() == null ? 0 : suggestion.getSuggestedPurchaseQty());
                row.createCell(6).setCellValue(suggestion.getPriority() == null ? "" : suggestion.getPriority());
                row.createCell(7).setCellValue(suggestion.getReason() == null ? "" : suggestion.getReason());
            }

            for (int i = 0; i <= 7; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出采购建议 Excel 失败", e);
        }
    }

    @Override
    public String exportSuggestionsCsv() {
        List<PurchaseSuggestionDTO> suggestions = getSuggestions();
        StringBuilder sb = new StringBuilder();
        sb.append("book_id,title,current_stock,monthly_borrow_count,growth_rate,suggested_purchase_qty,priority,reason\n");
        for (PurchaseSuggestionDTO s : suggestions) {
            sb.append(s.getBookId() == null ? "" : s.getBookId()).append(",")
                    .append(safeCsv(s.getTitle())).append(",")
                    .append(s.getCurrentStock() == null ? 0 : s.getCurrentStock()).append(",")
                    .append(s.getMonthlyBorrowCount() == null ? 0 : s.getMonthlyBorrowCount()).append(",")
                    .append(s.getGrowthRate() == null ? "0.00" : s.getGrowthRate().toPlainString()).append(",")
                    .append(s.getSuggestedPurchaseQty() == null ? 0 : s.getSuggestedPurchaseQty()).append(",")
                    .append(safeCsv(s.getPriority())).append(",")
                    .append(safeCsv(s.getReason())).append("\n");
        }
        return sb.toString();
    }

    private PurchaseSuggestionDTO buildSuggestion(Book book, long currentCount, long previousCount) {
        int stock = book.getStock() == null ? 0 : book.getStock();
        BigDecimal growthRate = calculateGrowthRate(currentCount, previousCount);

        boolean highDemandLowStock = currentCount >= 5 && stock <= 3;
        boolean highGrowthLowStock = growthRate.compareTo(new BigDecimal("0.50")) >= 0 && currentCount >= 3 && stock <= currentCount;
        boolean lowButOngoingDemand = currentCount > 0 && stock <= 2;
        boolean longTailOverstock = currentCount == 0 && previousCount == 0 && stock >= 10;

        if (!(highDemandLowStock || highGrowthLowStock || lowButOngoingDemand || longTailOverstock)) {
            return null;
        }

        int suggestedQty;
        String reason;
        String priority;

        if (highDemandLowStock) {
            suggestedQty = Math.max(2, (int) currentCount - stock + 2);
            reason = "高频借阅且库存偏低，建议优先补货";
            priority = "HIGH";
        } else if (highGrowthLowStock) {
            suggestedQty = Math.max(1, (int) Math.ceil(currentCount * 0.5));
            reason = "借阅增长明显且库存紧张，建议提前扩容";
            priority = "MEDIUM";
        } else if (lowButOngoingDemand) {
            suggestedQty = 2;
            reason = "仍有稳定借阅需求，建议小批量补货";
            priority = "MEDIUM";
        } else {
            suggestedQty = 0;
            reason = "长期滞销且库存较高，建议暂停采购并考虑淘汰";
            priority = "LOW";
        }

        return PurchaseSuggestionDTO.builder()
                .bookId(book.getBookId())
                .title(book.getTitle())
                .currentStock(stock)
                .monthlyBorrowCount(currentCount)
                .growthRate(growthRate)
                .suggestedPurchaseQty(suggestedQty)
                .priority(priority)
                .reason(reason)
                .build();
    }

    private BigDecimal calculateGrowthRate(long current, long previous) {
        if (previous <= 0) {
            return current > 0 ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        return BigDecimal.valueOf((double) (current - previous) / (double) previous)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private int priorityWeight(String priority) {
        if ("HIGH".equalsIgnoreCase(priority)) {
            return 3;
        }
        if ("MEDIUM".equalsIgnoreCase(priority)) {
            return 2;
        }
        return 1;
    }

    private String safeCsv(String s) {
        if (s == null) {
            return "";
        }
        String val = s;
        if (val.startsWith("=") || val.startsWith("+") || val.startsWith("-") || val.startsWith("@")) {
            val = "'" + val;
        }
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            val = "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    @Override
    public List<PurchaseSuggestionDTO> getSuggestionsWithAIReasons() {
        List<PurchaseSuggestionDTO> suggestions = getSuggestions();
        for (PurchaseSuggestionDTO suggestion : suggestions) {
            try {
                Map<String, Object> suggestionMap = new LinkedHashMap<>();
                suggestionMap.put("bookId", suggestion.getBookId());
                suggestionMap.put("title", suggestion.getTitle());
                suggestionMap.put("currentStock", suggestion.getCurrentStock());
                suggestionMap.put("monthlyBorrowCount", suggestion.getMonthlyBorrowCount());
                suggestionMap.put("growthRate", suggestion.getGrowthRate());
                suggestionMap.put("suggestedPurchaseQty", suggestion.getSuggestedPurchaseQty());
                suggestionMap.put("priority", suggestion.getPriority());
                suggestionMap.put("reason", suggestion.getReason());

                String aiReason = aiAnalysisService.generatePurchaseSuggestionAIReason(suggestionMap);
                suggestion.setAiReason(aiReason);
            } catch (Exception e) {
                log.error("为图书 {} 生成AI解释失败", suggestion.getTitle(), e);
                suggestion.setAiReason("AI分析暂时不可用");
            }
        }
        return suggestions;
    }

    @Override
    public byte[] exportSuggestionsWithAIReasonsExcel() {
        List<PurchaseSuggestionDTO> suggestions = getSuggestionsWithAIReasons();
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("purchase_suggestions");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("book_id");
            header.createCell(1).setCellValue("title");
            header.createCell(2).setCellValue("current_stock");
            header.createCell(3).setCellValue("monthly_borrow_count");
            header.createCell(4).setCellValue("growth_rate");
            header.createCell(5).setCellValue("suggested_purchase_qty");
            header.createCell(6).setCellValue("priority");
            header.createCell(7).setCellValue("reason");
            header.createCell(8).setCellValue("ai_reason");

            int rowIdx = 1;
            for (PurchaseSuggestionDTO suggestion : suggestions) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(suggestion.getBookId() == null ? 0 : suggestion.getBookId());
                row.createCell(1).setCellValue(suggestion.getTitle() == null ? "" : suggestion.getTitle());
                row.createCell(2).setCellValue(suggestion.getCurrentStock() == null ? 0 : suggestion.getCurrentStock());
                row.createCell(3).setCellValue(suggestion.getMonthlyBorrowCount() == null ? 0 : suggestion.getMonthlyBorrowCount());
                row.createCell(4).setCellValue(suggestion.getGrowthRate() == null ? "0.00" : suggestion.getGrowthRate().toPlainString());
                row.createCell(5).setCellValue(suggestion.getSuggestedPurchaseQty() == null ? 0 : suggestion.getSuggestedPurchaseQty());
                row.createCell(6).setCellValue(suggestion.getPriority() == null ? "" : suggestion.getPriority());
                row.createCell(7).setCellValue(suggestion.getReason() == null ? "" : suggestion.getReason());
                row.createCell(8).setCellValue(suggestion.getAiReason() == null ? "" : suggestion.getAiReason());
            }

            for (int i = 0; i <= 8; i++) {
                sheet.autoSizeColumn(i);
            }
            workbook.write(baos);
            return baos.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出采购建议Excel失败", e);
        }
    }

    @Override
    public String exportSuggestionsWithAIReasonsCsv() {
        List<PurchaseSuggestionDTO> suggestions = getSuggestionsWithAIReasons();
        StringBuilder sb = new StringBuilder();
        sb.append("book_id,title,current_stock,monthly_borrow_count,growth_rate,suggested_purchase_qty,priority,reason,ai_reason\n");
        for (PurchaseSuggestionDTO s : suggestions) {
            sb.append(s.getBookId() == null ? "" : s.getBookId()).append(",")
                    .append(safeCsv(s.getTitle())).append(",")
                    .append(s.getCurrentStock() == null ? 0 : s.getCurrentStock()).append(",")
                    .append(s.getMonthlyBorrowCount() == null ? 0 : s.getMonthlyBorrowCount()).append(",")
                    .append(s.getGrowthRate() == null ? "0.00" : s.getGrowthRate().toPlainString()).append(",")
                    .append(s.getSuggestedPurchaseQty() == null ? 0 : s.getSuggestedPurchaseQty()).append(",")
                    .append(safeCsv(s.getPriority())).append(",")
                    .append(safeCsv(s.getReason())).append(",")
                    .append(safeCsv(s.getAiReason())).append("\n");
        }
        return sb.toString();
    }
}
