package com.lms.Mapper;

import com.lms.Model.Entity.BookCopy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface BookCopyMapper {
    // 批量插入副本
    void batchInsert(@Param("copies") List<BookCopy> copies);
    
    // 根据图书ID查询副本
    List<BookCopy> selectByBookId(@Param("bookId") Long bookId);

    Integer countByBookId(@Param("bookId") Long bookId);

    Integer countByBookIdAndStatus(@Param("bookId") Long bookId, @Param("status") String status);
    
    // 更新副本状态
    void updateStatus(@Param("copyId") Long copyId, @Param("status") String status);
}
