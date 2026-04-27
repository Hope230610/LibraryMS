package com.lms.Function;

import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Service.PurchaseSuggestionService;
import com.lms.Service.BookService;
import com.lms.Service.BorrowService;
import com.lms.Service.FineService;
import com.lms.Service.ReportService;
import com.lms.Mapper.BookReservationMapper;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookTools {

    private final ToolRegistry toolRegistry;

    @Resource
    private BookService bookService;

    @Resource
    private BorrowService borrowService;

    @Resource
    private FineService fineService;

    @Resource
    private PurchaseSuggestionService purchaseSuggestionService;

    @Resource
    private ReportService reportService;

    @Resource
    private BookReservationMapper bookReservationMapper;

    public void registerTools() {
        // 1. 搜索图书
        toolRegistry.register("search_books", "搜索图书",
                this::searchBooks,
                Map.of("keyword", new ToolRegistry.ToolParam("keyword", "搜索关键词", true, "string")));

        // 2. 获取图书详情
        toolRegistry.register("get_book_detail", "获取图书详情",
                this::getBookDetail,
                Map.of("bookId", new ToolRegistry.ToolParam("bookId", "图书ID", true, "integer")));

        // 3. 申请借阅
        toolRegistry.register("apply_borrow", "申请借阅图书",
                this::applyBorrow,
                Map.of("bookId", new ToolRegistry.ToolParam("bookId", "图书ID", true, "integer"),
                        "days", new ToolRegistry.ToolParam("days", "借阅天数", false, "integer")));

        // 4. 获取借阅记录
        toolRegistry.register("get_my_borrow_records", "获取借阅记录",
                this::getMyBorrowRecords,
                Map.of("status", new ToolRegistry.ToolParam("status", "状态筛选", false, "string")));

        // 5. 申请归还
        toolRegistry.register("request_return", "申请归还图书",
                this::requestReturn,
                Map.of("recordId", new ToolRegistry.ToolParam("recordId", "借阅记录ID", true, "integer")));

        // 6. 获取罚款记录
        toolRegistry.register("get_my_fines", "获取罚款记录",
                this::getMyFines,
                new HashMap<>());

        // 7. 借阅规则咨询
        toolRegistry.register("get_borrow_rules", "查询借阅规则",
                this::getBorrowRules,
                new HashMap<>());

        // 8. 查询用户借阅额度
        toolRegistry.register("get_user_borrow_limit", "查询当前用户借阅额度",
                this::getUserBorrowLimit,
                new HashMap<>());

        // 9. 查询续借状态
        toolRegistry.register("get_renewal_status", "查询续借资格状态",
                this::getRenewalStatus,
                Map.of("recordId", new ToolRegistry.ToolParam("recordId", "借阅记录ID", true, "integer")));

        // 10. 采购建议
        toolRegistry.register("get_purchase_suggestions", "获取库存采购建议",
                this::getPurchaseSuggestions,
                Map.of("limit", new ToolRegistry.ToolParam("limit", "返回条数", false, "integer")));

        // 11. 统计总结
        toolRegistry.register("get_stats_summary", "获取统计文字总结",
                this::getStatsSummary,
                Map.of("type", new ToolRegistry.ToolParam("type", "统计类型: BORROW/POPULAR/OVERDUE", true, "string")));

        // 12. 查询图书位置
        toolRegistry.register("get_book_location", "查询图书馆藏位置",
                this::getBookLocation,
                Map.of("bookId", new ToolRegistry.ToolParam("bookId", "图书ID", true, "integer")));
    }

    // ========== 工具实现 ==========

    private ToolRegistry.ToolResult searchBooks(Map<String, Object> args) {
        String keyword = (String) args.get("keyword");
        if (keyword == null || keyword.isBlank()) {
            return ToolRegistry.ToolResult.error("请提供搜索关键词");
        }
        try {
            List<Book> books = bookService.queryBooks(keyword);
            List<Map<String, Object>> result = books.stream().map(b -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("bookId", b.getBookId());
                m.put("title", b.getTitle());
                m.put("author", b.getAuthor());
                m.put("isbn", b.getIsbn());
                m.put("availableCopies", b.getAvailableCopies());
                m.put("publisher", b.getPublisher());
                return m;
            }).collect(Collectors.toList());
            return ToolRegistry.ToolResult.builder().success(true).data(result).toolName("search_books").build();
        } catch (Exception e) {
            log.error("搜索图书失败", e);
            return ToolRegistry.ToolResult.error("搜索失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getBookDetail(Map<String, Object> args) {
        Long bookId = toLong(args.get("bookId"));
        try {
            Book book = bookService.getBookById(bookId);
            List<String> locations = bookService.getBookCopies(bookId).stream()
                    .map(c -> c.getLocation())
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("bookId", book.getBookId());
            m.put("title", book.getTitle());
            m.put("author", book.getAuthor());
            m.put("isbn", book.getIsbn());
            m.put("publisher", book.getPublisher());
            m.put("description", book.getDescription());
            m.put("availableCopies", book.getAvailableCopies());
            m.put("totalCopies", book.getTotalCopies());
            m.put("locations", locations);
            return ToolRegistry.ToolResult.builder().success(true).data(m).toolName("get_book_detail").build();
        } catch (Exception e) {
            log.error("获取图书详情失败", e);
            return ToolRegistry.ToolResult.error("获取详情失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult applyBorrow(Map<String, Object> args) {
        Long bookId = toLong(args.get("bookId"));
        Integer days = args.get("days") != null ? toInt(args.get("days")) : 30;
        try {
            borrowService.userApplyBorrow(bookId, days);
            return ToolRegistry.ToolResult.builder()
                    .success(true).message("借阅申请已提交，等待管理员审批").toolName("apply_borrow").build();
        } catch (Exception e) {
            log.error("申请借阅失败", e);
            return ToolRegistry.ToolResult.error("申请借阅失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getMyBorrowRecords(Map<String, Object> args) {
        Long userId = getCurrentUserId();
        String status = (String) args.get("status");
        try {
            List<BorrowRecord> records = borrowService.listUserRecords(userId);
            if (status != null && !status.isBlank()) {
                records = records.stream().filter(r -> matchStatus(r, status)).collect(Collectors.toList());
            }
            List<Map<String, Object>> result = records.stream().map(r -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("recordId", r.getBorrowRecordId());
                m.put("bookId", r.getBookId());
                m.put("bookTitle", r.getBookTitle());
                m.put("borrowDate", r.getBorrowDate() != null ? r.getBorrowDate().toString() : null);
                m.put("dueDate", r.getReturnDate() != null ? r.getReturnDate().toString() : null);
                m.put("status", statusText(r.getStatus()));
                m.put("applyStatus", applyStatusText(r.getApplyStatus()));
                m.put("fineAmount", r.getFineAmount());
                return m;
            }).collect(Collectors.toList());
            return ToolRegistry.ToolResult.builder().success(true).data(result).toolName("get_my_borrow_records")
                    .build();
        } catch (Exception e) {
            log.error("获取借阅记录失败", e);
            return ToolRegistry.ToolResult.error("获取记录失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult requestReturn(Map<String, Object> args) {
        Long recordId = toLong(args.get("recordId"));
        try {
            borrowService.userRequestReturn(recordId);
            return ToolRegistry.ToolResult.builder()
                    .success(true).message("归还申请已提交，等待管理员确认").toolName("request_return").build();
        } catch (Exception e) {
            log.error("申请归还失败", e);
            return ToolRegistry.ToolResult.error("申请归还失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getMyFines(Map<String, Object> args) {
        Long userId = getCurrentUserId();
        try {
            List<BorrowRecord> fines = borrowService.listUserFines(userId);
            List<Map<String, Object>> result = fines.stream().map(r -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("recordId", r.getBorrowRecordId());
                m.put("bookTitle", r.getBookTitle());
                m.put("fineAmount", r.getFineAmount());
                m.put("status", statusText(r.getStatus()));
                return m;
            }).collect(Collectors.toList());
            return ToolRegistry.ToolResult.builder().success(true).data(result).toolName("get_my_fines").build();
        } catch (Exception e) {
            log.error("获取罚款记录失败", e);
            return ToolRegistry.ToolResult.error("获取罚款失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getBorrowRules(Map<String, Object> args) {
        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("borrowLimit", 10);
        rules.put("borrowDays", 90);
        rules.put("renewMaxCount", 2);
        rules.put("renewDays", 30);
        rules.put("overdueFinePerDay", 1.0);
        rules.put("borrowPrerequisites", List.of("邮箱已验证", "无未缴罚款", "图书存在可借副本"));
        return ToolRegistry.ToolResult.builder()
                .success(true)
                .toolName("get_borrow_rules")
                .data(rules)
                .build();
    }

    private ToolRegistry.ToolResult getUserBorrowLimit(Map<String, Object> args) {
        Long userId = getCurrentUserId();
        try {
            List<BorrowRecord> records = borrowService.listUserRecords(userId);
            int currentBorrow = 0;
            for (BorrowRecord record : records) {
                if ((record.getStatus() != null && record.getStatus() == 0)
                        || (record.getApplyStatus() != null && record.getApplyStatus() == 0)) {
                    currentBorrow++;
                }
            }

            List<BookReservation> reservations = bookReservationMapper.getByUserId(userId);
            int currentReserve = 0;
            for (BookReservation reservation : reservations) {
                if ("PENDING".equals(reservation.getStatus()) || "NOTIFIED".equals(reservation.getStatus())) {
                    currentReserve++;
                }
            }

            int maxLimit = 10;
            int used = currentBorrow + currentReserve;
            int remaining = Math.max(0, maxLimit - used);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("maxLimit", maxLimit);
            result.put("currentBorrowCount", currentBorrow);
            result.put("currentReservationCount", currentReserve);
            result.put("remainingCount", remaining);
            return ToolRegistry.ToolResult.builder().success(true).toolName("get_user_borrow_limit").data(result)
                    .build();
        } catch (Exception e) {
            log.error("查询借阅额度失败", e);
            return ToolRegistry.ToolResult.error("查询借阅额度失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getRenewalStatus(Map<String, Object> args) {
        Long userId = getCurrentUserId();
        Long recordId = toLong(args.get("recordId"));
        try {
            BorrowRecord record = borrowService.listUserRecords(userId).stream()
                    .filter(r -> r.getBorrowRecordId() != null && r.getBorrowRecordId().equals(recordId))
                    .findFirst()
                    .orElse(null);
            if (record == null) {
                return ToolRegistry.ToolResult.error("借阅记录不存在或无权限查看");
            }

            List<String> reasons = new ArrayList<>();
            if (record.getStatus() == null || record.getStatus() != 0) {
                reasons.add("当前记录不处于借阅中");
            }
            int renewCount = record.getRenewCount() == null ? 0 : record.getRenewCount();
            if (renewCount >= 2) {
                reasons.add("续借次数已达上限");
            }
            if (record.getReturnDate() != null && java.time.LocalDate.now().isAfter(record.getReturnDate())) {
                reasons.add("图书已逾期");
            }

            List<BookReservation> reservations = bookReservationMapper.getByBookId(record.getBookId());
            boolean hasQueue = reservations.stream()
                    .anyMatch(r -> "PENDING".equals(r.getStatus()) || "NOTIFIED".equals(r.getStatus()));
            if (hasQueue) {
                reasons.add("该图书存在预约队列");
            }

            boolean canRenew = reasons.isEmpty();
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("recordId", recordId);
            data.put("canRenew", canRenew);
            data.put("renewCount", renewCount);
            data.put("renewMaxCount", 2);
            data.put("renewDays", 30);
            data.put("reasons", reasons);
            return ToolRegistry.ToolResult.builder().success(true).toolName("get_renewal_status").data(data).build();
        } catch (Exception e) {
            log.error("查询续借状态失败", e);
            return ToolRegistry.ToolResult.error("查询续借状态失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getPurchaseSuggestions(Map<String, Object> args) {
        if (!isCurrentUserAdmin()) {
            return ToolRegistry.ToolResult.error("无权限访问管理员功能");
        }
        try {
            int limit = args.get("limit") == null ? 10 : Math.max(1, toInt(args.get("limit")));
            List<Map<String, Object>> data = purchaseSuggestionService.getSuggestions().stream()
                    .limit(limit)
                    .map(s -> {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("bookId", s.getBookId());
                        item.put("title", s.getTitle());
                        item.put("currentStock", s.getCurrentStock());
                        item.put("monthlyBorrowCount", s.getMonthlyBorrowCount());
                        item.put("growthRate", s.getGrowthRate());
                        item.put("suggestedPurchaseQty", s.getSuggestedPurchaseQty());
                        item.put("priority", s.getPriority());
                        item.put("reason", s.getReason());
                        return item;
                    })
                    .collect(Collectors.toList());
            return ToolRegistry.ToolResult.builder().success(true).toolName("get_purchase_suggestions").data(data)
                    .build();
        } catch (Exception e) {
            log.error("获取采购建议失败", e);
            return ToolRegistry.ToolResult.error("获取采购建议失败: " + e.getMessage());
        }
    }

    private ToolRegistry.ToolResult getStatsSummary(Map<String, Object> args) {
        if (!isCurrentUserAdmin()) {
            return ToolRegistry.ToolResult.error("无权限访问管理员功能");
        }
        String type = args.get("type") == null ? "BORROW" : String.valueOf(args.get("type")).toUpperCase();
        String summary;
        switch (type) {
            case "POPULAR" -> summary = reportService.generatePopularBooksSummary(10);
            case "OVERDUE" -> summary = reportService.generateOverdueSummary();
            default -> summary = reportService.generateBorrowSummary();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", type);
        result.put("summary", summary);
        return ToolRegistry.ToolResult.builder().success(true).toolName("get_stats_summary").data(result).build();
    }

    // ========== 辅助方法 ==========

    private Long getCurrentUserId() {
        return (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private boolean isCurrentUserAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private boolean matchStatus(BorrowRecord r, String status) {
        return switch (status.toUpperCase()) {
            case "BORROWED" -> r.getStatus() != null && r.getStatus() == 0;
            case "RETURNED" -> r.getStatus() != null && r.getStatus() == 1;
            case "PENDING" -> r.getApplyStatus() != null && r.getApplyStatus() == 0;
            default -> true;
        };
    }

    private String statusText(Integer status) {
        if (status == null)
            return "未知";
        return switch (status) {
            case 0 -> "借阅中";
            case 1 -> "已归还";
            case 2 -> "逾期";
            default -> "未知";
        };
    }

    private String applyStatusText(Integer applyStatus) {
        if (applyStatus == null)
            return null;
        return switch (applyStatus) {
            case 0 -> "待审核";
            case 1 -> "已通过";
            case 2 -> "已拒绝";
            default -> "未知";
        };
    }

    private Long toLong(Object val) {
        if (val instanceof Number)
            return ((Number) val).longValue();
        return Long.valueOf(val.toString());
    }

    private Integer toInt(Object val) {
        if (val instanceof Number)
            return ((Number) val).intValue();
        return Integer.valueOf(val.toString());
    }

    private ToolRegistry.ToolResult getBookLocation(Map<String, Object> args) {
        Long bookId = toLong(args.get("bookId"));
        try {
            Book book = bookService.getBookById(bookId);
            List<BookCopy> copies = bookService.getBookCopies(bookId);

            // 按位置分组，统计每个位置的可借副本数
            Map<String, Long> locationAvailableCount = copies.stream()
                    .filter(c -> c.getStatus() != null && "AVAILABLE".equals(c.getStatus()))
                    .collect(Collectors.groupingBy(BookCopy::getLocation, Collectors.counting()));

            // 构建位置详情列表
            List<Map<String, Object>> locationDetails = copies.stream()
                    .map(BookCopy::getLocation)
                    .filter(Objects::nonNull)
                    .distinct()
                    .map(loc -> {
                        Map<String, Object> locMap = new LinkedHashMap<>();
                        locMap.put("location", loc);
                        locMap.put("formattedLocation", formatLocation(loc));
                        locMap.put("availableCopies", locationAvailableCount.getOrDefault(loc, 0L));
                        locMap.put("totalCopies", copies.stream().filter(c -> loc.equals(c.getLocation())).count());
                        return locMap;
                    })
                    .collect(Collectors.toList());

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("bookId", book.getBookId());
            result.put("title", book.getTitle());
            result.put("author", book.getAuthor());
            result.put("locations", locationDetails);
            result.put("totalAvailable", book.getAvailableCopies());

            return ToolRegistry.ToolResult.builder()
                    .success(true)
                    .data(result)
                    .toolName("get_book_location")
                    .build();
        } catch (Exception e) {
            log.error("查询图书位置失败", e);
            return ToolRegistry.ToolResult.error("查询位置失败: " + e.getMessage());
        }
    }

    /**
     * 格式化位置字符串为可读格式
     * 输入格式: "A-001-003"
     * 输出格式: "馆区A，001号书架，003层"
     */
    private String formatLocation(String location) {
        if (location == null || location.isBlank()) {
            return "位置未设置";
        }
        try {
            String[] parts = location.split("-");
            if (parts.length >= 3) {
                return String.format("馆区%s，%s号书架，%s层", parts[0], parts[1], parts[2]);
            } else if (parts.length == 2) {
                return String.format("馆区%s，%s号书架", parts[0], parts[1]);
            }
        } catch (Exception e) {
            log.warn("位置格式解析失败: {}", location);
        }
        return location;
    }
}
