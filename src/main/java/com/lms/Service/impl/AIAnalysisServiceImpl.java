package com.lms.Service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.Client.LlmClient;
import com.lms.Exception.BusinessException;
import com.lms.Service.AIAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AIAnalysisServiceImpl implements AIAnalysisService {

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String generateBorrowDeepAnalysis(Map<String, Object> stats) {
        try {
            String statsJson = objectMapper.writeValueAsString(stats);
            String prompt = """
                    请对以下借阅统计数据进行深度分析，要求包含：
                    1. 借阅趋势分析（增长/下降的幅度和原因）
                    2. 异常情况识别（如某类图书借阅量异常波动）
                    3. 管理建议（如何优化借阅流程、调整馆藏等）
                    4. 用中文回答，内容简洁易懂，专业且有深度

                    统计数据：
                    %s
                    """.formatted(statsJson);

            return callLLM(prompt);
        } catch (Exception e) {
            log.error("生成借阅统计深度分析失败", e);
            return "AI分析暂时不可用，请稍后重试";
        }
    }

    @Override
    public String generatePopularBooksDeepAnalysis(Map<String, Object> stats) {
        try {
            String statsJson = objectMapper.writeValueAsString(stats);
            String prompt = """
                    请对以下热门图书统计数据进行深度分析，要求包含：
                    1. 热门图书类型分布分析
                    2. 热门图书借阅趋势（上升/下降趋势）
                    3. 用户阅读偏好洞察
                    4. 采购和馆藏建议（如何优化热门图书的供应）
                    5. 用中文回答，内容简洁易懂，专业且有深度

                    统计数据：
                    %s
                    """.formatted(statsJson);

            return callLLM(prompt);
        } catch (Exception e) {
            log.error("生成热门图书深度分析失败", e);
            return "AI分析暂时不可用，请稍后重试";
        }
    }

    @Override
    public String generateOverdueDeepAnalysis(Map<String, Object> stats) {
        try {
            String statsJson = objectMapper.writeValueAsString(stats);
            String prompt = """
                    请对以下逾期分析数据进行深度分析，要求包含：
                    1. 逾期图书类型分布
                    2. 逾期原因分析（可能的因素）
                    3. 逾期用户行为特征
                    4. 管理建议（如何降低逾期率）
                    5. 用中文回答，内容简洁易懂，专业且有深度

                    统计数据：
                    %s
                    """.formatted(statsJson);

            return callLLM(prompt);
        } catch (Exception e) {
            log.error("生成逾期分析深度分析失败", e);
            return "AI分析暂时不可用，请稍后重试";
        }
    }

    @Override
    public String generatePurchaseSuggestionAIReason(Map<String, Object> suggestion) {
        try {
            String suggestionJson = objectMapper.writeValueAsString(suggestion);
            String prompt = """
                    请对以下图书采购建议进行AI增强解释，要求包含：
                    1. 采购风险评估（如是否存在滞销风险）
                    2. 建议采购量的依据（为什么建议这个数量）
                    3. 替代方案分析（如是否有类似图书可替代）
                    4. 长期馆藏策略建议
                    5. 用中文回答，内容简洁专业

                    采购建议数据：
                    %s
                    """.formatted(suggestionJson);

            return callLLM(prompt);
        } catch (Exception e) {
            log.error("生成采购建议AI解释失败", e);
            return "AI分析暂时不可用，请稍后重试";
        }
    }

    private String callLLM(String prompt) {
        try {
            // 使用 LlmClient 调用 AI，使用系统管理员身份（userId=1）
            LlmClient.LlmResponse response = llmClient.chat(1L, prompt, Collections.emptyList());
            return response.isHasFunctionCall() ? "AI分析需要调用工具，无法直接生成文本分析" : response.getContent();
        } catch (BusinessException e) {
            log.warn("LLM 配置未启用，返回默认分析");
            return getDefaultAnalysis();
        } catch (Exception e) {
            log.error("调用 LLM 失败", e);
            return "AI分析服务异常，请稍后重试";
        }
    }

    private String getDefaultAnalysis() {
        return "AI分析功能已优化，但当前环境未配置LLM服务，请联系管理员配置API密钥。您可以继续使用基础统计功能。";
    }
}
