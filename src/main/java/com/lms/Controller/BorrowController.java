package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Service.BorrowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/borrow")
@RequiredArgsConstructor
@Tag(name = "借阅归还", description = "借阅与归还相关接口")
public class BorrowController {

    @Resource
    private BorrowService borrowService;

    @PostMapping("/adminApprove")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员审核通过借阅")
    public Result<?> adminApprove(@RequestParam Long userId, @RequestParam Long bookId,
            @RequestParam(defaultValue = "30") Integer days) {
        borrowService.adminApproveBorrow(userId, bookId, days);
        return Result.success("借阅审核通过");
    }

    @PostMapping("/applyBorrow")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "用户提交借阅申请")
    public Result<?> userApplyBorrow(@RequestParam Long bookId, @RequestParam(defaultValue = "30") Integer days) {
        borrowService.userApplyBorrow(bookId, days);
        return Result.success("已提交借阅申请");
    }

    @GetMapping("/adminPendingBorrow")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员查看待审核借阅申请")
    public Result<?> listPendingBorrowApplies() {
        return Result.success(borrowService.listPendingBorrowApplies());
    }

    @PostMapping("/adminApproveApply/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员审批通过借阅申请")
    public Result<?> adminApproveApply(@PathVariable Long recordId) {
        borrowService.adminApproveApply(recordId);
        return Result.success("借阅申请已通过");
    }

    @PostMapping("/adminRejectApply/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员拒绝借阅申请")
    public Result<?> adminRejectApply(@PathVariable Long recordId) {
        borrowService.adminRejectApply(recordId);
        return Result.success("借阅申请已拒绝");
    }

    @PostMapping("/adminConfirmReturn/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员确认归还入库")
    public Result<?> adminConfirmReturn(@PathVariable Long recordId) {
        borrowService.adminConfirmReturn(recordId);
        return Result.success("归还确认成功");
    }

    @PostMapping("/adminRenew/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员审批续借")
    public Result<?> adminRenew(@PathVariable Long recordId, @RequestParam(defaultValue = "15") Integer extendDays) {
        borrowService.adminRenew(recordId, extendDays);
        return Result.success("续借成功");
    }

    @PostMapping("/userApplyRenew/{recordId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "用户提交续借申请")
    public Result<?> userApplyRenew(@PathVariable Long recordId,
            @RequestParam(defaultValue = "15") Integer extendDays) {
        borrowService.userApplyRenew(recordId, extendDays);
        return Result.success("续借申请已提交");
    }
    @GetMapping("/adminPendingRenew")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员查看待审核续借申请")
    public Result<?> listPendingRenewApplies() {
        return Result.success(borrowService.listPendingRenewApplies());
    }

    @PostMapping("/adminApproveRenew/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员审批通过续借申请")
    public Result<?> adminApproveRenew(@PathVariable Long recordId) {
        borrowService.adminApproveRenew(recordId);
        return Result.success("续借申请已通过");
    }

    @PostMapping("/adminRejectRenew/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员拒绝续借申请")
    public Result<?> adminRejectRenew(@PathVariable Long recordId) {
        borrowService.adminRejectRenew(recordId);
        return Result.success("续借申请已拒绝");
    }

    @PostMapping("/userRequestReturn/{recordId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "用户申请归还（等待管理员确认）")
    public Result<?> requestReturn(@PathVariable Long recordId) {
        borrowService.userRequestReturn(recordId);
        return Result.success("已提交归还申请");
    }

    @GetMapping("/myBorrowRecords")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查看我的借阅记录")
    public Result<?> myBorrowRecords() {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return Result.success(borrowService.listUserRecords(userId));
    }

    @GetMapping("/adminPending")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "待审核申请列表（区分借阅/续借）")
    public Result<?> adminPending(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        // 安全审计#3: 分页参数上限
        if (size > 100) size = 100;
        return Result.success(borrowService.listPendingApplies(type, page, size));
    }

    @GetMapping("/adminComputeFine/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "计算单条逾期罚款（查询版）")
    public Result<?> adminComputeFineGet(@PathVariable Long recordId) {
        return Result.success(borrowService.computeFinePreview(recordId));
    }

    @PatchMapping("/adminConfirmReturn/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员确认归还（含损坏登记）")
    public Result<?> adminConfirmReturnWithDamage(
            @PathVariable Long recordId,
            @RequestBody(required = false) java.util.Map<String, Object> request) {
        Boolean damage = request != null && request.containsKey("damage") ? 
                (Boolean) request.get("damage") : false;
        String damageDescription = request != null && request.containsKey("damageDescription") ? 
                (String) request.get("damageDescription") : null;
        java.math.BigDecimal damageFine = request != null && request.containsKey("damageFine") ? 
                new java.math.BigDecimal(request.get("damageFine").toString()) : null;
        borrowService.adminConfirmReturnWithDamage(recordId, damage, damageDescription, damageFine);
        return Result.success("归还确认成功");
    }

    @GetMapping("/checkMyFines")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查看我的罚款明细")
    public Result<?> myFines() {
        Long userId = (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return Result.success(borrowService.listUserFines(userId));
    }

    @PostMapping("/adminComputeFine/{recordId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员计算单条逾期罚款")
    public Result<?> adminComputeFine(@PathVariable Long recordId, @RequestParam(defaultValue = "1.0") double ratePerDay) {
        borrowService.adminComputeFine(recordId, ratePerDay);
        return Result.success("罚款计算完成");
    }

    @PostMapping("/adminComputeOverdueFines")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员批量计算逾期罚款")
    public Result<?> adminComputeOverdueFines(@RequestParam(defaultValue = "1.0") double ratePerDay) {
        int count = borrowService.adminComputeOverdueFines(ratePerDay);
        return Result.success("批量计算完成，共处理: " + count + "条记录");
    }
}
