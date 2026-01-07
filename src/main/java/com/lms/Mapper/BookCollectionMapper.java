package com.lms.Mapper;

import com.lms.Model.Entity.BookCollection;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BookCollectionMapper {

    void insert(BookCollection collection);

    void deleteByUserIdAndBookId(@Param("userId") Long userId, @Param("bookId") Long bookId);

    int countByUserIdAndBookId(@Param("userId") Long userId, @Param("bookId") Long bookId);

    List<BookCollection> selectByUserId(Long userId);
}
