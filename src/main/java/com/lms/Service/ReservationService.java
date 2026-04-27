package com.lms.Service;

import com.lms.Model.Dto.BookReservationDTO;

import java.util.List;

public interface ReservationService {
    void reserveBook(Long bookId);

    void cancelReservation(Long reservationId);

    List<BookReservationDTO> getMyReservations();

    // 管理员查看预约队列
    List<BookReservationDTO> adminQueue(Long bookId);

    // 自动通知预约用户
    void autoNotify(Long bookId);

    // 管理员完成预约处理
    void adminComplete(Long recordId);
}
