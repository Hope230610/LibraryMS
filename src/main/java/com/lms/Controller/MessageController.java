package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Dto.SendMessageDTO;
import com.lms.Service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/messages")
@RequiredArgsConstructor
@Tag(name = "消息模块", description = "消息相关接口")
public class MessageController {

    @Resource
    private MessageService messageService;

    @PostMapping("/sendSystemMessage")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "发送系统消息")
    public Result<?> sendSystemMessage(@Valid @RequestBody SendMessageDTO dto) {
        messageService.sendSystemMessage(dto.getTitle(), dto.getContent(), dto.getReceiverType(), dto.getReceiverIds());
        return Result.success("消息发送成功");
    }

    @GetMapping("/getSystemMessages")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询系统消息列表")
    public Result<?> getSystemMessages(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return Result.success(messageService.getSystemMessages(page, size));
    }

    @PostMapping("/markAsRead/{messageId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "标记消息为已读")
    public Result<?> markAsRead(@PathVariable Long messageId) {
        messageService.markAsRead(messageId);
        return Result.success("标记成功");
    }

    @DeleteMapping("/deleteMessage/{messageId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "删除消息")
    public Result<?> deleteMessage(@PathVariable Long messageId) {
        messageService.deleteMessage(messageId);
        return Result.success("删除成功");
    }

    @GetMapping("/getUnreadCount")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询未读消息数量")
    public Result<?> getUnreadCount() {
        return Result.success(messageService.getUnreadCount());
    }
}
