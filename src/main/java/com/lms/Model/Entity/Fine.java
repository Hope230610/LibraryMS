package com.lms.Model.Entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Fine implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long fineId;
    private Long userId;
    private Long borrowRecordId;
    private BigDecimal amount;
    private String reason;
    private String status;
    private LocalDateTime creationDate;
    private LocalDateTime paymentDate;
}
