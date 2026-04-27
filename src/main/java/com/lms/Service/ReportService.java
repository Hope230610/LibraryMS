package com.lms.Service;

import com.lms.Model.Entity.BorrowRecord;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface ReportService {
    // 借阅统计（近30天）
    List<Map<String, Object>> getBorrowStatistics();
    
    // 热门图书排行
    List<Map<String, Object>> getPopularBooks(int limit);
    
    // 逾期分析
    List<BorrowRecord> getOverdueAnalysis();

    // 导出CSV：借阅统计
    String exportBorrowStatisticsCsv();

    // 导出CSV：热门图书
    String exportPopularBooksCsv(int limit);

    // 导出Excel：借阅统计
    byte[] exportBorrowStatisticsExcel();

    // 导出PDF：借阅统计
    byte[] exportBorrowStatisticsPdf();

    // 导出Excel：热门图书
    byte[] exportPopularBooksExcel(int limit);

    // 导出PDF：热门图书
    byte[] exportPopularBooksPdf(int limit);

    // 获取统计结果（含文字总结）
    Map<String, Object> getBorrowStatisticsWithSummary();

    // 获取热门图书（含文字总结）
    Map<String, Object> getPopularBooksWithSummary(int limit);

    // 获取逾期分析（含文字总结）
    Map<String, Object> getOverdueAnalysisWithSummary();

    // 统计文字总结
    String generateBorrowSummary();

    String generatePopularBooksSummary(int limit);

    String generateOverdueSummary();

    // 查询图书借阅统计
    Map<String, Object> getBookBorrowStats(String dimension, LocalDate startDate, LocalDate endDate);

    // 查询用户借阅统计
    Map<String, Object> getUserBorrowStats(String dimension, LocalDate startDate, LocalDate endDate);

    // 查询罚款统计
    Map<String, Object> getFineStats(String dimension, LocalDate startDate, LocalDate endDate);

    // 查询评论统计
    Map<String, Object> getCommentStats(String dimension, LocalDate startDate, LocalDate endDate);

    // 查询预约统计
    Map<String, Object> getReserveStats(String dimension, LocalDate startDate, LocalDate endDate);

    // 查询用户活跃度统计
    Map<String, Object> getUserActivityStats(String dimension, LocalDate startDate, LocalDate endDate);

    // 生成所有统计数据
    Map<String, Object> generateAllStatistics(String statType, LocalDate statDate);

    // 生成统计摘要
    String generateStatisticsSummary(String statType, Map<String, Object> stats);

    // AI 深度分析相关
    Map<String, Object> getBorrowStatisticsWithAIAnalysis();
    Map<String, Object> getPopularBooksWithAIAnalysis(int limit);
    Map<String, Object> getOverdueAnalysisWithAIAnalysis();

    // 借阅趋势预测
    Map<String, Object> getBorrowTrendPrediction(int days);
}
