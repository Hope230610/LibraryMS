package com.lms.Model.Vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class FineVO {
    private Long fineId;
    private Long borrowRecordId;
    private BigDecimal amount;
    private String reason;
    private String status;
    // L4: 统一使用 LocalDateTime 替代 java.util.Date
    private LocalDateTime creationDate;
    private String bookName;
    private String username;
}
