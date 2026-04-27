package com.lms.Model.Dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

@Data
public class FineDTO implements Serializable {
    private Long borrowRecordId;
    private BigDecimal amount;
    private String reason;
    private String status;
    private Date creationDate;
    private String bookName;
    private String username;
}
