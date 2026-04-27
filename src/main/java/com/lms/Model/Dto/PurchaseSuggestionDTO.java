package com.lms.Model.Dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseSuggestionDTO {
    private Long bookId;
    private String title;
    private Integer currentStock;
    private Long monthlyBorrowCount;
    private BigDecimal growthRate;
    private Integer suggestedPurchaseQty;
    private String priority;
    private String reason;
    private String aiReason; // AI 增强的理由说明
}

