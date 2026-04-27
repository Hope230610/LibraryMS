package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Dto.SendNotificationDTO;
import com.lms.Service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
@Tag(name = "通知模块", description = "通知相关接口")
public class NotificationController {

    @Resource
    private NotificationService notificationService;

    @PostMapping("/sendNotification")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "发送通知")
    public Result<?> sendNotification(@Valid @RequestBody SendNotificationDTO dto) {
        notificationService.sendNotification(dto.getTitle(), dto.getContent(), dto.getReceiverType(), dto.getReceiverIds());
        return Result.success("通知发送成功");
    }

    @GetMapping("/getNotifications")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询通知列表")
    public Result<?> getNotifications(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        return Result.success(notificationService.getNotifications(page, size));
    }

    @PostMapping("/markAsRead/{notificationId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "标记通知为已读")
    public Result<?> markAsRead(@PathVariable Long notificationId) {
        notificationService.markAsRead(notificationId);
        return Result.success("标记成功");
    }

    @DeleteMapping("/deleteNotification/{notificationId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "删除通知")
    public Result<?> deleteNotification(@PathVariable Long notificationId) {
        notificationService.deleteNotification(notificationId);
        return Result.success("删除成功");
    }

    @GetMapping("/getUnreadCount")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询未读通知数量")
    public Result<?> getUnreadCount() {
        return Result.success(notificationService.getUnreadCount());
    }
}
