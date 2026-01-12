package com.lms.Model.Vo;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;

@Data
public class FineVO {
    private Long borrowRecordId;
    private BigDecimal amount;
    private String reason;
    private String status;
    private Date creationDate;
    private String bookName;
    private String username;
}
