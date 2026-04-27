package com.lms.Service.impl;

import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.CommentMapper;
import com.lms.Mapper.FineMapper;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Comment;
import com.lms.Model.Entity.Fine;
import com.lms.Service.AIAnalysisService;
import com.lms.Service.ReportService;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportServiceImpl implements ReportService {

    private final BorrowRecordMapper borrowRecordMapper;
    private final BookMapper bookMapper;
    private final FineMapper fineMapper;
    private final CommentMapper commentMapper;
    private final BookReservationMapper bookReservationMapper;
    private final AIAnalysisService aiAnalysisService;
    @Override
    public List<Map<String, Object>> getBorrowStatistics() {
        return borrowRecordMapper.countBorrowByDate();
    }

    @Override
    public List<Map<String, Object>> getPopularBooks(int limit) {
        return borrowRecordMapper.getPopularBooks(limit <= 0 ? 10 : limit);
    }

    @Override
    public List<BorrowRecord> getOverdueAnalysis() {
        return borrowRecordMapper.getOverdueRecords();
    }

    @Override
    public String exportBorrowStatisticsCsv() {
        StringBuilder sb = new StringBuilder("date,count\n");
        for (Map<String, Object> row : getBorrowStatistics()) {
            sb.append(row.getOrDefault("date", "")).append(",")
                    .append(row.getOrDefault("count", 0)).append("\n");
        }
        return sb.toString();
    }

    @Override
    public String exportPopularBooksCsv(int limit) {
        StringBuilder sb = new StringBuilder("title,borrow_count\n");
        for (Map<String, Object> row : getPopularBooks(limit)) {
            sb.append(safeCsv(row.get("title"))).append(",")
                    .append(row.getOrDefault("borrow_count", 0)).append("\n");
        }
        return sb.toString();
    }

    @Override
    public byte[] exportBorrowStatisticsExcel() {
        return exportTwoColumnExcel("borrow_stats", "date", "count", getBorrowStatistics());
    }

    @Override
    public byte[] exportBorrowStatisticsPdf() {
        return exportTwoColumnPdf("借阅统计报表", "日期", "借阅次数", "date", "count", getBorrowStatistics());
    }

    @Override
    public byte[] exportPopularBooksExcel(int limit) {
        return exportTwoColumnExcel("popular_books", "title", "borrow_count", getPopularBooks(limit));
    }

    @Override
    public byte[] exportPopularBooksPdf(int limit) {
        return exportTwoColumnPdf("热门图书报表", "图书", "借阅次数", "title", "borrow_count", getPopularBooks(limit));
    }

    @Override
    public Map<String, Object> getBorrowStatisticsWithSummary() {
        List<BorrowRecord> all = borrowRecordMapper.selectAllBorrowRecords();
        List<Book> books = bookMapper.selectAllBooks();
        Map<Long, String> categoryMap = books.stream()
                .collect(Collectors.toMap(Book::getBookId, b -> nvl(b.getCategoryName(), "未分类"), (a, b) -> a));
        long overdue = all.stream().filter(this::isOverdue).count();
        int totalCopies = books.stream().mapToInt(b -> b.getQuantity() > 0 ? b.getQuantity() : nz(b.getStock())).sum();
        long borrowing = all.stream().filter(r -> r.getStatus() != null && r.getStatus() == 0).count();
        Map<String, Long> categoryCount = new HashMap<>();
        for (BorrowRecord record : all) {
            if (record.getBookId() == null) continue;
            categoryCount.merge(categoryMap.getOrDefault(record.getBookId(), "未分类"), 1L, Long::sum);
        }
        long totalBorrow = Math.max(1L, all.size());
        List<Map<String, Object>> categoryRatios = categoryCount.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> map("category", e.getKey(), "count", e.getValue(), "ratio", toPercent(e.getValue(), totalBorrow)))
                .collect(Collectors.toList());

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("borrowRate", toPercent(borrowing, totalCopies));
        metrics.put("overdueRate", toPercent(overdue, all.size()));
        metrics.put("activeUserCount", all.stream().map(BorrowRecord::getUserId).filter(Objects::nonNull).distinct().count());
        metrics.put("categoryBorrowRatios", categoryRatios);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", getBorrowStatistics());
        result.put("metrics", metrics);
        result.put("summary", generateBorrowSummary());
        return result;
    }

    @Override
    public Map<String, Object> getPopularBooksWithSummary(int limit) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", getPopularBooks(limit));
        result.put("summary", generatePopularBooksSummary(limit));
        return result;
    }

    @Override
    public Map<String, Object> getOverdueAnalysisWithSummary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", getOverdueAnalysis());
        result.put("summary", generateOverdueSummary());
        return result;
    }

    @Override
    public String generateBorrowSummary() {
        LocalDate now = LocalDate.now();
        List<BorrowRecord> all = borrowRecordMapper.selectAllBorrowRecords();
        long recent30 = all.stream().filter(r -> r.getBorrowDate() != null && !r.getBorrowDate().isBefore(now.minusDays(29))).count();
        long prev30 = all.stream().filter(r -> r.getBorrowDate() != null && r.getBorrowDate().isBefore(now.minusDays(29)) && !r.getBorrowDate().isBefore(now.minusDays(59))).count();
        BigDecimal change = prev30 == 0 ? (recent30 > 0 ? new BigDecimal("100.00") : BigDecimal.ZERO)
                : BigDecimal.valueOf((recent30 - prev30) * 100.0 / prev30).setScale(2, RoundingMode.HALF_UP);
        return "近30天借阅总次数为" + recent30 + "次，较前30天变化" + change.toPlainString() + "%。";
    }

    @Override
    public String generatePopularBooksSummary(int limit) {
        List<Map<String, Object>> top = getPopularBooks(limit);
        if (top.isEmpty()) {
            return "暂无热门图书数据。";
        }
        return "热门图书前三名为：" + top.stream().limit(3).map(t -> String.valueOf(t.get("title"))).collect(Collectors.joining("、")) + "。";
    }

    @Override
    public String generateOverdueSummary() {
        List<BorrowRecord> overdue = getOverdueAnalysis();
        return overdue.isEmpty() ? "当前无逾期记录。" : "当前逾期记录共" + overdue.size() + "条。";
    }

    @Override
    public Map<String, Object> getBookBorrowStats(String dimension, LocalDate startDate, LocalDate endDate) {
        List<BorrowRecord> records = filteredBorrows(startDate, endDate);
        Map<Long, Book> bookMap = bookMapper.selectAllBooks().stream().collect(Collectors.toMap(Book::getBookId, b -> b, (a, b) -> a));
        String dim = norm(dimension, "MONTH");
        List<Map<String, Object>> data = new ArrayList<>();
        if ("CATEGORY".equals(dim)) {
            Map<String, Long> grouped = new HashMap<>();
            for (BorrowRecord r : records) {
                String key = "未分类";
                Book b = bookMap.get(r.getBookId());
                if (b != null && b.getCategoryName() != null) key = b.getCategoryName();
                grouped.merge(key, 1L, Long::sum);
            }
            grouped.forEach((k, v) -> data.add(map("category", k, "borrowCount", v)));
        } else {
            Map<String, Long> grouped = new HashMap<>();
            for (BorrowRecord r : records) {
                if (r.getBorrowDate() != null) grouped.merge(YearMonth.from(r.getBorrowDate()).toString(), 1L, Long::sum);
            }
            grouped.forEach((k, v) -> data.add(map("month", k, "borrowCount", v)));
        }
        return base(dim, startDate, endDate, data, "统计到" + records.size() + "条借阅记录。");
    }

    @Override
    public Map<String, Object> getUserBorrowStats(String dimension, LocalDate startDate, LocalDate endDate) {
        List<BorrowRecord> records = filteredBorrows(startDate, endDate);
        String dim = norm(dimension, "USER");
        Map<Long, Long> grouped = records.stream().filter(r -> r.getUserId() != null).collect(Collectors.groupingBy(BorrowRecord::getUserId, Collectors.counting()));
        List<Map<String, Object>> data = grouped.entrySet().stream().map(e -> map("userId", e.getKey(), "borrowCount", e.getValue())).collect(Collectors.toList());
        return base(dim, startDate, endDate, data, "涉及用户" + grouped.size() + "人。");
    }

    @Override
    public Map<String, Object> getFineStats(String dimension, LocalDate startDate, LocalDate endDate) {
        List<Fine> fines = fineMapper.getAllFines().stream().filter(f -> inRange(toDate(f.getCreationDate()), startDate, endDate)).collect(Collectors.toList());
        Map<String, BigDecimal> grouped = new HashMap<>();
        String dim = norm(dimension, "MONTH");
        for (Fine fine : fines) {
            String key;
            if ("TYPE".equals(dim)) {
                key = nvl(fine.getReason(), "UNKNOWN");
            } else if ("USER".equals(dim)) {
                key = String.valueOf(fine.getUserId());
            } else {
                key = fine.getCreationDate() == null ? "UNKNOWN" : YearMonth.from(fine.getCreationDate()).toString();
            }
            grouped.merge(key, fine.getAmount() == null ? BigDecimal.ZERO : fine.getAmount(), BigDecimal::add);
        }
        List<Map<String, Object>> data = grouped.entrySet().stream().map(e -> map("key", e.getKey(), "amount", e.getValue())).collect(Collectors.toList());
        return base(dim, startDate, endDate, data, "罚款记录" + fines.size() + "条。");
    }

    @Override
    public Map<String, Object> getCommentStats(String dimension, LocalDate startDate, LocalDate endDate) {
        List<Comment> comments = commentMapper.selectAll().stream().filter(c -> inRange(toDate(c.getCreateTime()), startDate, endDate)).collect(Collectors.toList());
        String dim = norm(dimension, "MONTH");
        Map<String, Long> grouped = new HashMap<>();
        for (Comment c : comments) {
            String key;
            if ("USER".equals(dim)) {
                key = String.valueOf(c.getUserId());
            } else if ("BOOK".equals(dim)) {
                key = String.valueOf(c.getBookId());
            } else {
                key = c.getCreateTime() == null ? "UNKNOWN" : YearMonth.from(c.getCreateTime()).toString();
            }
            grouped.merge(key, 1L, Long::sum);
        }
        List<Map<String, Object>> data = grouped.entrySet().stream().map(e -> map("key", e.getKey(), "count", e.getValue())).collect(Collectors.toList());
        return base(dim, startDate, endDate, data, "评论总数" + comments.size() + "条。");
    }

    @Override
    public Map<String, Object> getReserveStats(String dimension, LocalDate startDate, LocalDate endDate) {
        List<BookReservation> reservations = bookReservationMapper.getAllReservations().stream().filter(r -> inRange(toDate(r.getReservationDate()), startDate, endDate)).collect(Collectors.toList());
        String dim = norm(dimension, "MONTH");
        Map<String, Long> grouped = new HashMap<>();
        for (BookReservation r : reservations) {
            LocalDate d = toDate(r.getReservationDate());
            String key = "USER".equals(dim) ? String.valueOf(r.getUserId())
                    : ("BOOK".equals(dim) ? String.valueOf(r.getBookId()) : (d == null ? "UNKNOWN" : YearMonth.from(d).toString()));
            grouped.merge(key, 1L, Long::sum);
        }
        List<Map<String, Object>> data = grouped.entrySet().stream().map(e -> map("key", e.getKey(), "count", e.getValue())).collect(Collectors.toList());
        return base(dim, startDate, endDate, data, "预约总数" + reservations.size() + "条。");
    }

    @Override
    public Map<String, Object> getUserActivityStats(String dimension, LocalDate startDate, LocalDate endDate) {
        List<BorrowRecord> borrows = filteredBorrows(startDate, endDate);
        List<Comment> comments = commentMapper.selectAll().stream().filter(c -> inRange(toDate(c.getCreateTime()), startDate, endDate)).collect(Collectors.toList());
        List<BookReservation> reservations = bookReservationMapper.getAllReservations().stream().filter(r -> inRange(toDate(r.getReservationDate()), startDate, endDate)).collect(Collectors.toList());
        Map<Long, Integer> score = new HashMap<>();
        borrows.forEach(r -> { if (r.getUserId() != null) score.merge(r.getUserId(), 3, Integer::sum); });
        comments.forEach(c -> { if (c.getUserId() != null) score.merge(c.getUserId(), 2, Integer::sum); });
        reservations.forEach(r -> { if (r.getUserId() != null) score.merge(r.getUserId(), 1, Integer::sum); });
        List<Map<String, Object>> data = score.entrySet().stream().map(e -> map("userId", e.getKey(), "activityScore", e.getValue())).collect(Collectors.toList());
        return base(norm(dimension, "USER"), startDate, endDate, data, "活跃用户" + score.size() + "人。");
    }

    private byte[] exportTwoColumnExcel(String sheetName, String c1, String c2, List<Map<String, Object>> data) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(sheetName);
            Row h = sheet.createRow(0);
            h.createCell(0).setCellValue(c1);
            h.createCell(1).setCellValue(c2);
            int i = 1;
            for (Map<String, Object> row : data) {
                Row r = sheet.createRow(i++);
                r.createCell(0).setCellValue(String.valueOf(row.getOrDefault(c1, "")));
                r.createCell(1).setCellValue(String.valueOf(row.getOrDefault(c2, "0")));
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出Excel失败", e);
        }
    }

    private byte[] exportTwoColumnPdf(String title, String h1, String h2, String k1, String k2, List<Map<String, Object>> data) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document();
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph(title));
            PdfPTable t = new PdfPTable(2);
            t.addCell(h1);
            t.addCell(h2);
            for (Map<String, Object> row : data) {
                t.addCell(String.valueOf(row.getOrDefault(k1, "")));
                t.addCell(String.valueOf(row.getOrDefault(k2, "0")));
            }
            doc.add(t);
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("导出PDF失败", e);
        }
    }

    private List<BorrowRecord> filteredBorrows(LocalDate start, LocalDate end) {
        return borrowRecordMapper.selectAllBorrowRecords().stream().filter(r -> inRange(r.getBorrowDate(), start, end)).collect(Collectors.toList());
    }

    private boolean isOverdue(BorrowRecord r) {
        return r != null && ((r.getStatus() != null && r.getStatus() == 2) ||
                (r.getStatus() != null && r.getStatus() == 0 && r.getReturnDate() != null && r.getReturnDate().isBefore(LocalDate.now())));
    }

    private boolean inRange(LocalDate date, LocalDate start, LocalDate end) {
        if (date == null) return false;
        if (start != null && date.isBefore(start)) return false;
        return end == null || !date.isAfter(end);
    }

    private LocalDate toDate(java.time.LocalDateTime dt) {
        return dt == null ? null : dt.toLocalDate();
    }

    private LocalDate toDate(java.util.Date date) {
        return date == null ? null : date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private BigDecimal toPercent(long num, long den) {
        if (den <= 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return BigDecimal.valueOf(num * 100.0 / den).setScale(2, RoundingMode.HALF_UP);
    }

    private String safeCsv(Object s) {
        String v = s == null ? "" : String.valueOf(s);
        if (v.startsWith("=") || v.startsWith("+") || v.startsWith("-") || v.startsWith("@")) v = "'" + v;
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) v = "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }

    private String norm(String d, String def) {
        return (d == null || d.isBlank()) ? def : d.trim().toUpperCase();
    }

    private Map<String, Object> base(String dim, LocalDate start, LocalDate end, List<Map<String, Object>> data, String summary) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("dimension", dim);
        map.put("startDate", start);
        map.put("endDate", end);
        map.put("data", data);
        map.put("summary", summary);
        return map;
    }

    private Map<String, Object> map(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) map.put(String.valueOf(kv[i]), kv[i + 1]);
        return map;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private String nvl(String v, String def) {
        return v == null || v.isBlank() ? def : v;
    }

    @Override
    public Map<String, Object> generateAllStatistics(String statType, LocalDate statDate) {
        log.info("开始生成统计数据: statType={}, statDate={}", statType, statDate);

        Map<String, Object> result = new LinkedHashMap<>();

        // 计算时间范围
        LocalDate startDate;
        LocalDate endDate;

        switch (statType) {
            case "DAILY":
                startDate = statDate;
                endDate = statDate;
                break;
            case "WEEKLY":
                startDate = statDate.minusWeeks(1).with(java.time.DayOfWeek.MONDAY);
                endDate = statDate.minusDays(1).with(java.time.DayOfWeek.SUNDAY);
                break;
            case "MONTHLY":
                YearMonth ym = YearMonth.from(statDate).minusMonths(1);
                startDate = ym.atDay(1);
                endDate = ym.atEndOfMonth();
                break;
            default:
                throw new IllegalArgumentException("不支持的统计类型: " + statType);
        }

        result.put("statType", statType);
        result.put("statDate", statDate);
        result.put("startDate", startDate);
        result.put("endDate", endDate);

        // 借阅统计
        Map<String, Object> borrowStats = getBookBorrowStats("DAY", startDate, endDate);
        result.put("borrowStats", borrowStats);

        // 用户借阅统计
        Map<String, Object> userStats = getUserBorrowStats("USER", startDate, endDate);
        result.put("userStats", userStats);

        // 罚款统计
        Map<String, Object> fineStats = getFineStats("TYPE", startDate, endDate);
        result.put("fineStats", fineStats);

        // 预约统计
        Map<String, Object> reserveStats = getReserveStats("MONTH", startDate, endDate);
        result.put("reserveStats", reserveStats);

        // 评论统计
        Map<String, Object> commentStats = getCommentStats("BOOK", startDate, endDate);
        result.put("commentStats", commentStats);

        // 用户活跃度统计
        Map<String, Object> activityStats = getUserActivityStats("USER", startDate, endDate);
        result.put("activityStats", activityStats);

        // 热门图书
        List<Map<String, Object>> popularBooks = getPopularBooks(10);
        result.put("popularBooks", popularBooks);

        // 逾期分析
        List<BorrowRecord> overdueRecords = getOverdueAnalysis();
        result.put("overdueRecords", overdueRecords);

        log.info("统计数据生成完成: statType={}, statDate={}", statType, statDate);
        return result;
    }

    @Override
    public String generateStatisticsSummary(String statType, Map<String, Object> stats) {
        StringBuilder summary = new StringBuilder();

        String typeName;
        switch (statType) {
            case "DAILY":
                typeName = "日";
                break;
            case "WEEKLY":
                typeName = "周";
                break;
            case "MONTHLY":
                typeName = "月";
                break;
            default:
                typeName = "统计";
        }

        summary.append("【").append(typeName).append("度统计报告】\n");

        // 借阅统计摘要
        @SuppressWarnings("unchecked")
        Map<String, Object> borrowStats = (Map<String, Object>) stats.get("borrowStats");
        if (borrowStats != null) {
            summary.append(borrowStats.get("summary")).append("\n");
        }

        // 用户统计摘要
        @SuppressWarnings("unchecked")
        Map<String, Object> userStats = (Map<String, Object>) stats.get("userStats");
        if (userStats != null) {
            summary.append(userStats.get("summary")).append("\n");
        }

        // 罚款统计摘要
        @SuppressWarnings("unchecked")
        Map<String, Object> fineStats = (Map<String, Object>) stats.get("fineStats");
        if (fineStats != null) {
            summary.append(fineStats.get("summary")).append("\n");
        }

        // 热门图书
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> popularBooks = (List<Map<String, Object>>) stats.get("popularBooks");
        if (popularBooks != null && !popularBooks.isEmpty()) {
            summary.append("热门图书前三名为：");
            summary.append(popularBooks.stream().limit(3)
                    .map(b -> String.valueOf(b.get("title")))
                    .collect(java.util.stream.Collectors.joining("、")));
            summary.append("。\n");
        }

        // 逾期记录
        @SuppressWarnings("unchecked")
        List<BorrowRecord> overdueRecords = (List<BorrowRecord>) stats.get("overdueRecords");
        if (overdueRecords != null) {
            summary.append(overdueRecords.isEmpty() ? "当前无逾期记录。" : "当前逾期记录共" + overdueRecords.size() + "条。");
        }

        return summary.toString();
    }

    @Override
    public Map<String, Object> getBorrowStatisticsWithAIAnalysis() {
        Map<String, Object> result = getBorrowStatisticsWithSummary();
        try {
            String aiAnalysis = aiAnalysisService.generateBorrowDeepAnalysis(result);
            result.put("aiAnalysis", aiAnalysis);
        } catch (Exception e) {
            log.error("生成借阅统计AI分析失败", e);
            result.put("aiAnalysis", "AI分析暂时不可用");
        }
        return result;
    }

    @Override
    public Map<String, Object> getPopularBooksWithAIAnalysis(int limit) {
        Map<String, Object> result = getPopularBooksWithSummary(limit);
        try {
            String aiAnalysis = aiAnalysisService.generatePopularBooksDeepAnalysis(result);
            result.put("aiAnalysis", aiAnalysis);
        } catch (Exception e) {
            log.error("生成热门图书AI分析失败", e);
            result.put("aiAnalysis", "AI分析暂时不可用");
        }
        return result;
    }

    @Override
    public Map<String, Object> getOverdueAnalysisWithAIAnalysis() {
        Map<String, Object> result = getOverdueAnalysisWithSummary();
        try {
            String aiAnalysis = aiAnalysisService.generateOverdueDeepAnalysis(result);
            result.put("aiAnalysis", aiAnalysis);
        } catch (Exception e) {
            log.error("生成逾期分析AI分析失败", e);
            result.put("aiAnalysis", "AI分析暂时不可用");
        }
        return result;
    }

    @Override
    public Map<String, Object> getBorrowTrendPrediction(int days) {
        try {
            int predictDays = (days <= 0 || days > 90) ? 30 : days;

            // 获取过去60天的借阅数据
            List<Map<String, Object>> historicalData = getBorrowStatistics();

            // 准备历史数据
            Map<LocalDate, Integer> dailyBorrows = new HashMap<>();
            LocalDate today = LocalDate.now();

            for (Map<String, Object> row : historicalData) {
                Object dateObj = row.get("date");
                Object countObj = row.get("count");
                if (dateObj != null && countObj != null) {
                    try {
                        LocalDate date;
                        if (dateObj instanceof LocalDate) {
                            date = (LocalDate) dateObj;
                        } else {
                            date = LocalDate.parse(dateObj.toString());
                        }
                        int count = countObj instanceof Number ?
                            ((Number) countObj).intValue() :
                            Integer.parseInt(countObj.toString());
                        dailyBorrows.put(date, count);
                    } catch (Exception e) {
                        log.warn("解析历史数据失败: date={}", dateObj, e);
                    }
                }
            }

            // 使用移动平均法进行预测
            List<Map<String, Object>> predictions = new ArrayList<>();
            int windowSize = 7; // 7天移动平均

            // 填充过去的历史数据到结果中
            for (int i = 29; i >= 0; i--) {
                LocalDate date = today.minusDays(i);
                Integer count = dailyBorrows.get(date);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", date.toString());
                item.put("type", "historical");
                item.put("count", count != null ? count : 0);
                predictions.add(item);
            }

            // 预测未来的借阅量
            for (int i = 1; i <= predictDays; i++) {
                LocalDate futureDate = today.plusDays(i);

                // 计算移动平均
                int sum = 0;
                int validDays = 0;
                for (int j = 1; j <= windowSize; j++) {
                    LocalDate pastDate = futureDate.minusDays(j);
                    Integer count = dailyBorrows.get(pastDate);
                    if (count != null) {
                        sum += count;
                        validDays++;
                    }
                }

                int predictedCount = validDays > 0 ?
                    (int) Math.round((double) sum / validDays) : 0;

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("date", futureDate.toString());
                item.put("type", "prediction");
                item.put("count", predictedCount);
                predictions.add(item);

                // 将预测值加入到历史数据中，用于后续预测
                dailyBorrows.put(futureDate, predictedCount);
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("predictDays", predictDays);
            result.put("data", predictions);
            result.put("method", "7天移动平均");
            result.put("summary", String.format("基于过去7天移动平均法预测未来%d天的借阅趋势", predictDays));

            return result;

        } catch (Exception e) {
            log.error("生成借阅趋势预测失败", e);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("error", "生成借阅趋势预测失败");
            return result;
        }
    }
}
