package com.lms.Model.Dto;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
public class BookReservationDTO implements Serializable {
    private Long reservationId;
    // 借阅书籍ID
    private Long bookId;
    // 预约时间
    private Date reservationDate;
    // 预约状态
    private String status;
    // 书籍名
    private String bookName;
    // 预约用户
    private String username;
}
