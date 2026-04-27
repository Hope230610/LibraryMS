package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/reserve")
@RequiredArgsConstructor
@Tag(name = "预约模块", description = "预约相关接口")
public class ReservationController {

    @Autowired
    private ReservationService reservationService;

    @PostMapping("/applyReserve/{bookId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "用户提交预约申请")
    public Result reserveBook(@PathVariable Long bookId) {
        reservationService.reserveBook(bookId);
        return Result.success("预约申请已提交");
    }

    @DeleteMapping("/cancelReservation/{reservationId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "取消预约")
    public Result cancelReservation(@PathVariable Long reservationId) {
        reservationService.cancelReservation(reservationId);
        return Result.success("预约已取消");
    }

    @GetMapping("/myReservations")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查看我的预约")
    public Result getMyReservations() {
        return Result.success(reservationService.getMyReservations());
    }

    @GetMapping("/adminQueue/{bookId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员查看预约队列")
    public Result adminQueue(@PathVariable Long bookId) {
        return Result.success(reservationService.adminQueue(bookId));
    }

    @PostMapping("/autoNotify/{bookId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "自动通知预约用户")
    public Result autoNotify(@PathVariable Long bookId) {
        reservationService.autoNotify(bookId);
        return Result.success("通知已发送");
    }

    @PostMapping("/adminComplete/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员完成预约处理")
    public Result adminComplete(@PathVariable Long recordId) {
        reservationService.adminComplete(recordId);
        return Result.success("预约处理完成");
    }
}
