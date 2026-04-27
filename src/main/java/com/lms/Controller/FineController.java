package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Service.FineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/fines")
@RequiredArgsConstructor
@Tag(name = "罚款模块", description = "罚款相关接口")
public class FineController {

    @Autowired
    private FineService fineService;

    @PostMapping("/payFine/{fineId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "用户缴纳罚款")
    public Result payFine(@PathVariable Long fineId) {
        fineService.payFine(fineId);
        return Result.success("罚款缴纳成功");
    }

    @GetMapping("/getFineRecords")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询罚款记录")
    public Result getMyFines() {
        return Result.success(fineService.getMyFines());
    }

    @PostMapping("/adminReduceFine/{fineId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员减免罚款")
    public Result adminReduceFine(
            @PathVariable Long fineId,
            @RequestParam(defaultValue = "0.0") java.math.BigDecimal reduceAmount) {
        fineService.adminReduceFine(fineId, reduceAmount);
        return Result.success("罚款减免成功");
    }

    @GetMapping("/adminFineStats")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员查看罚款统计")
    public Result adminFineStats() {
        return Result.success(fineService.adminFineStats());
    }
}
