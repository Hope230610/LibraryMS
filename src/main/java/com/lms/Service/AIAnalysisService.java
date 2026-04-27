package com.lms.Service;

import java.util.Map;

public interface AIAnalysisService {
    /**
     * 生成借阅统计的 AI 深度分析
     * @param stats 统计数据
     * @return AI 分析结果（包含趋势、原因、建议）
     */
    String generateBorrowDeepAnalysis(Map<String, Object> stats);

    /**
     * 生成热门图书的 AI 深度分析
     * @param stats 统计数据
     * @return AI 分析结果
     */
    String generatePopularBooksDeepAnalysis(Map<String, Object> stats);

    /**
     * 生成逾期分析的 AI 深度分析
     * @param stats 统计数据
     * @return AI 分析结果
     */
    String generateOverdueDeepAnalysis(Map<String, Object> stats);

    /**
     * 生成采购建议的 AI 增强解释
     * @param suggestion 采购建议数据
     * @return AI 增强的理由说明
     */
    String generatePurchaseSuggestionAIReason(Map<String, Object> suggestion);
}
