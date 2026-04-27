package com.lms.Model.Dto.Chat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatMessageVO {
    private String role;    // user, assistant, function, system
    private String content;
    private String toolCallId;
    private String toolName;
    private String toolArgs;

    public ChatMessageVO(String role, String content) {
        this.role = role;
        this.content = content;
    }

    public static ChatMessageVO assistantToolCall(String content, String toolCallId, String toolName, String toolArgs) {
        return new ChatMessageVO("assistant", content, toolCallId, toolName, toolArgs);
    }

    public static ChatMessageVO toolResult(String content, String toolCallId, String toolName) {
        return new ChatMessageVO("tool", content, toolCallId, toolName, null);
    }
}
