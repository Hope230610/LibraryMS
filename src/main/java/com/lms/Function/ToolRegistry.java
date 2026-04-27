package com.lms.Function;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Slf4j
@Component
public class ToolRegistry {

    private final Map<String, ToolDefinition> tools = new HashMap<>();

    public void register(String name, String description,
                         Function<Map<String, Object>, ToolResult> executor,
                         Map<String, ToolParam> params) {
        tools.put(name, ToolDefinition.builder()
                .name(name)
                .description(description)
                .executor(executor)
                .params(params)
                .build());
        log.info("注册工具: {}", name);
    }

    public ToolResult execute(String toolName, Map<String, Object> args) {
        ToolDefinition tool = tools.get(toolName);
        if (tool == null) {
            return ToolResult.error("工具不存在: " + toolName);
        }
        try {
            return tool.getExecutor().apply(args);
        } catch (Exception e) {
            log.error("工具执行失败: {}", toolName, e);
            return ToolResult.error("工具执行失败: " + e.getMessage());
        }
    }

    public Map<String, ToolDefinition> getAllTools() {
        return tools;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolDefinition {
        private String name;
        private String description;
        private Function<Map<String, Object>, ToolResult> executor;
        private Map<String, ToolParam> params;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolParam {
        private String name;
        private String description;
        private boolean required;
        private String type;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ToolResult {
        private boolean success;
        private String message;
        private Object data;
        private String toolName;

        public static ToolResult ok(Object data) {
            return ToolResult.builder().success(true).data(data).build();
        }

        public static ToolResult ok(String message, Object data) {
            return ToolResult.builder().success(true).message(message).data(data).build();
        }

        public static ToolResult error(String message) {
            return ToolResult.builder().success(false).message(message).build();
        }
    }
}
