package com.lms.Model.Entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BorrowRecord implements Serializable {
    private Long borrowRecordId;

    private Long userId;
    private Long bookId;
    private Long copyId;
    private String username;
    private String bookTitle;
    private Long waitHours;
    
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate borrowDate;

    // 预计归还日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate returnDate;

    // 实际归还日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate actualReturnDate;

    // 0: 借阅中, 1: 已归还, 2: 逾期
    private Integer status;
    
    // 借阅申请状态：0 待审核, 1 通过, 2 拒绝；默认 null 表示非申请记录
    private Integer applyStatus;
    
    // 逾期罚款金额
    private BigDecimal fineAmount;
    
    // 续借申请天数与状态：0 待审核, 1 通过, 2 拒绝
    private Integer renewApplyDays;
    private Integer renewApplyStatus;

    // 安全审计#13: 续借次数，最多2次
    private Integer renewCount;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
