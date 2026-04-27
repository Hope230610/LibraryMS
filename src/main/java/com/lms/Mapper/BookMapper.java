package com.lms.Mapper;

import com.lms.Model.Dto.BookSearchDTO;
import com.lms.Model.Entity.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BookMapper {

    List<Book> selectByCondition(BookSearchDTO searchDto);

    List<Book> selectBooks(@Param("keyword") String keyword);

    List<Book> selectAllBooks();

    Book selectBookById(Long id);

    Book selectBookByIsbn(@Param("isbn") String isbn);

    void insertBook(Book book);

    void updateBook(Book book);

    void deleteById(Long id);

    void softDeleteById(Long id);

    List<Book> getCollectedBooks(Long userId);

    List<Book> selectLowStockBooks(@Param("threshold") int threshold);
}
