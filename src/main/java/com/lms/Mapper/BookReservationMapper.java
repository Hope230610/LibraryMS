package com.lms.Mapper;

import com.lms.Model.Entity.BookReservation;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface BookReservationMapper {

    void insertBookReservation(BookReservation bookReservation);

    BookReservation getReservationById(Long id);

    List<BookReservation> getByBookId(Long bookId);

    List<BookReservation> getByUserId(Long userId);

    List<BookReservation> getAllReservations();

    void update(BookReservation bookReservation);

    void deleteByUserId(Long userId);
}
