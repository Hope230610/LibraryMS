package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Model.Dto.Chat.*;
import com.lms.Service.AgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/chat")
@Tag(name = "智能对话", description = "智能助手对话接口")
public class ChatController {

    @Resource
    private AgentService agentService;

    @PostMapping("/send")
    @Operation(summary = "发送消息", description = "用户发送自然语言请求，AI Agent 处理并返回结果")
    public Result<ChatResponseDTO> sendMessage(@RequestBody @Valid ChatSendDTO request) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        ChatResponseDTO response = agentService.processMessage(userId, request.getMessage(), request.getSessionId());
        return Result.success(response);
    }

    @GetMapping("/history")
    @Operation(summary = "获取会话历史")
    public Result<ChatHistoryDTO> getHistory(@RequestParam String sessionId) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        ChatHistoryDTO history = agentService.getChatHistory(userId, sessionId);
        return Result.success(history);
    }

    @PostMapping("/session")
    @Operation(summary = "新建会话")
    public Result<ChatSessionDTO> createSession() {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        ChatSessionDTO session = agentService.createSession(userId);
        return Result.success(session);
    }

    @PostMapping("/confirm")
    @Operation(summary = "确认动作", description = "用户确认某个动作，如确认借阅、确认归还")
    public Result<ChatResponseDTO> confirmAction(@RequestBody @Valid ChatConfirmDTO request) {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        ChatResponseDTO response = agentService.executeConfirmAction(userId, request);
        return Result.success(response);
    }
}
