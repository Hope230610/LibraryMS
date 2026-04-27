package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/stats")
@RequiredArgsConstructor
@Tag(name = "数据统计模块", description = "数据统计与分析接口")
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/borrowStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "借阅统计（最近30天）")
    public Result<?> getBorrowStatistics() {
        return Result.success(reportService.getBorrowStatistics());
    }

    @GetMapping("/popularBooks")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "热门图书排行")
    public Result<?> getPopularBooks(@RequestParam(defaultValue = "10") int limit) {
        // M6: 限制 limit 参数上限
        if (limit > 100) limit = 100;
        if (limit < 1) limit = 10;
        return Result.success(reportService.getPopularBooks(limit));
    }

    @GetMapping("/overdueAnalysis")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "逾期分析")
    public Result<?> getOverdueAnalysis() {
        return Result.success(reportService.getOverdueAnalysis());
    }

    @GetMapping("/exportBorrowStatsCsv")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出借阅统计CSV")
    public ResponseEntity<String> exportBorrowStatsCsv() {
        String csv = reportService.exportBorrowStatisticsCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=borrow_stats.csv")
                .contentType(MediaType.valueOf("text/csv"))
                .body(csv);
    }

    @GetMapping("/exportPopularBooksCsv")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出热门图书CSV")
    public ResponseEntity<String> exportPopularBooksCsv(@RequestParam(defaultValue = "10") int limit) {
        // M6: 限制 limit 参数上限
        if (limit > 100) limit = 100;
        if (limit < 1) limit = 10;
        String csv = reportService.exportPopularBooksCsv(limit);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=popular_books.csv")
                .contentType(MediaType.valueOf("text/csv"))
                .body(csv);
    }

    @GetMapping("/exportBorrowStatsExcel")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出借阅统计Excel")
    public ResponseEntity<byte[]> exportBorrowStatsExcel() {
        byte[] file = reportService.exportBorrowStatisticsExcel();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=borrow_stats.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }

    @GetMapping("/exportBorrowStatsPdf")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出借阅统计PDF")
    public ResponseEntity<byte[]> exportBorrowStatsPdf() {
        byte[] file = reportService.exportBorrowStatisticsPdf();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=borrow_stats.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(file);
    }

    @GetMapping("/exportPopularBooksExcel")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出热门图书Excel")
    public ResponseEntity<byte[]> exportPopularBooksExcel(@RequestParam(defaultValue = "10") int limit) {
        if (limit > 100) limit = 100;
        if (limit < 1) limit = 10;
        byte[] file = reportService.exportPopularBooksExcel(limit);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=popular_books.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }

    @GetMapping("/exportPopularBooksPdf")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出热门图书PDF")
    public ResponseEntity<byte[]> exportPopularBooksPdf(@RequestParam(defaultValue = "10") int limit) {
        if (limit > 100) limit = 100;
        if (limit < 1) limit = 10;
        byte[] file = reportService.exportPopularBooksPdf(limit);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=popular_books.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(file);
    }

    @GetMapping("/borrowStatsReport")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "借阅统计+文字总结")
    public Result<?> getBorrowStatsReport() {
        return Result.success(reportService.getBorrowStatisticsWithSummary());
    }

    @GetMapping("/popularBooksReport")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "热门图书+文字总结")
    public Result<?> getPopularBooksReport(@RequestParam(defaultValue = "10") int limit) {
        if (limit > 100) limit = 100;
        if (limit < 1) limit = 10;
        return Result.success(reportService.getPopularBooksWithSummary(limit));
    }

    @GetMapping("/overdueAnalysisReport")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "逾期分析+文字总结")
    public Result<?> getOverdueAnalysisReport() {
        return Result.success(reportService.getOverdueAnalysisWithSummary());
    }

    @GetMapping("/borrowStatsReportWithAI")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "借阅统计+AI深度分析")
    public Result<?> getBorrowStatsReportWithAI() {
        return Result.success(reportService.getBorrowStatisticsWithAIAnalysis());
    }

    @GetMapping("/popularBooksReportWithAI")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "热门图书+AI深度分析")
    public Result<?> getPopularBooksReportWithAI(@RequestParam(defaultValue = "10") int limit) {
        if (limit > 100) limit = 100;
        if (limit < 1) limit = 10;
        return Result.success(reportService.getPopularBooksWithAIAnalysis(limit));
    }

    @GetMapping("/overdueAnalysisReportWithAI")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "逾期分析+AI深度分析")
    public Result<?> getOverdueAnalysisReportWithAI() {
        return Result.success(reportService.getOverdueAnalysisWithAIAnalysis());
    }

    @GetMapping("/bookBorrowStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询图书借阅统计")
    public Result<?> getBookBorrowStats(
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return Result.success(reportService.getBookBorrowStats(dimension, startDate, endDate));
    }

    @GetMapping("/userBorrowStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询用户借阅统计")
    public Result<?> getUserBorrowStats(
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return Result.success(reportService.getUserBorrowStats(dimension, startDate, endDate));
    }

    @GetMapping("/fineStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询罚款统计")
    public Result<?> getFineStats(
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return Result.success(reportService.getFineStats(dimension, startDate, endDate));
    }

    @GetMapping("/commentStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询评论统计")
    public Result<?> getCommentStats(
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return Result.success(reportService.getCommentStats(dimension, startDate, endDate));
    }

    @GetMapping("/reserveStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询预约统计")
    public Result<?> getReserveStats(
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return Result.success(reportService.getReserveStats(dimension, startDate, endDate));
    }

    @GetMapping("/userActivityStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询用户活跃度统计")
    public Result<?> getUserActivityStats(
            @RequestParam(required = false) String dimension,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return Result.success(reportService.getUserActivityStats(dimension, startDate, endDate));
    }
}
