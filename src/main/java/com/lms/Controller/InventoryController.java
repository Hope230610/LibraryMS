package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/inventory")
@RequiredArgsConstructor
@Tag(name = "库存管理", description = "库存采购与管理接口")
public class InventoryController {

    private final InventoryService inventoryService;

    @PostMapping("/bookInbound")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "图书入库")
    public Result<?> inbound(@RequestParam Long bookId, @RequestParam Integer quantity,
            @RequestParam(required = false) String reason) {
        inventoryService.inbound(bookId, quantity, reason);
        return Result.success("入库成功");
    }

    @PostMapping("/bookScrap")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "图书报废")
    public Result<?> scrap(@RequestParam Long bookId, @RequestParam Integer quantity,
            @RequestParam(required = false) String reason) {
        inventoryService.scrap(bookId, quantity, reason);
        return Result.success("报废登记成功");
    }

    @GetMapping("/lowStockBooks")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "采购预警（库存查询）")
    public Result<?> getLowStockBooks(@RequestParam(defaultValue = "10") int threshold) {
        return Result.success(inventoryService.getLowStockBooks(threshold));
    }

    @GetMapping("/bookInventoryLogs/{bookId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查看库存日志")
    public Result<?> getInventoryLogs(@PathVariable Long bookId) {
        return Result.success(inventoryService.getInventoryLogs(bookId));
    }

    @GetMapping("/auditAllStock")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "库存盘点（全部库存）")
    public Result<?> auditAllStock() {
        return Result.success(inventoryService.getAllStock());
    }
}
