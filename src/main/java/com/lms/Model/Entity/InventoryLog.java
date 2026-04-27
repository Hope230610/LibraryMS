package com.lms.Model.Entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class InventoryLog implements Serializable {
    private Long inventoryLogId;

    private Long bookId;

    // 1: 入库, 2: 出库 (被借阅), 3: 报废
    private Integer type;

    private Integer quantity;

    private String reason;

    // 管理员ID
    private Long operatorId;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
