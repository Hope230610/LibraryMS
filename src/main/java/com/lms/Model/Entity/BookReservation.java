package com.lms.Model.Entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Date;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookReservation implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long bookReservationId;

    private Long bookId;

    private Long userId;

    private Date reservationDate;

    // 预约状态：待处理、已处理、已取消
    private String status;
}
