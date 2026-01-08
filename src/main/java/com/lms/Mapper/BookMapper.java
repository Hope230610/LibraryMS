package com.lms.Mapper;

import com.lms.Model.Entity.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BookMapper {

    List<Book> selectBooks(@Param("keyword") String keyword);

    Book selectById(Long id);

    void insertBook(Book book);

    void updateBook(Book book);

    void deleteById(Long id);

    List<Book> selectCollectedBooks(Long userId);

    List<Book> selectLowStockBooks(@Param("threshold") int threshold);
}
