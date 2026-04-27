package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Service.PurchaseSuggestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/purchase")
@RequiredArgsConstructor
@Tag(name = "采购建议", description = "库存分析与采购建议接口")
public class PurchaseSuggestionController {

    private final PurchaseSuggestionService purchaseSuggestionService;

    @GetMapping("/suggestions")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询采购建议", description = "支持规则模式与 AI 增强模式")
    public Result<?> suggestions(@RequestParam(defaultValue = "false") boolean aiEnhanced) {
        return Result.success(aiEnhanced
                ? purchaseSuggestionService.getSuggestionsWithAIReasons()
                : purchaseSuggestionService.getSuggestions());
    }

    @GetMapping("/suggestions/export")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出采购建议 Excel", description = "支持规则模式与 AI 增强模式")
    public ResponseEntity<byte[]> exportSuggestionsExcel(
            @RequestParam(defaultValue = "false") boolean aiEnhanced) {
        byte[] file = aiEnhanced
                ? purchaseSuggestionService.exportSuggestionsWithAIReasonsExcel()
                : purchaseSuggestionService.exportSuggestionsExcel();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename="
                        + (aiEnhanced ? "purchase_suggestions_ai.xlsx" : "purchase_suggestions.xlsx"))
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }

    @GetMapping("/suggestions/exportCsv")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "导出采购建议 CSV", description = "支持规则模式与 AI 增强模式")
    public ResponseEntity<String> exportSuggestionsCsv(
            @RequestParam(defaultValue = "false") boolean aiEnhanced) {
        String csv = aiEnhanced
                ? purchaseSuggestionService.exportSuggestionsWithAIReasonsCsv()
                : purchaseSuggestionService.exportSuggestionsCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename="
                        + (aiEnhanced ? "purchase_suggestions_ai.csv" : "purchase_suggestions.csv"))
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv);
    }
}
