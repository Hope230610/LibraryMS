package com.lms.Mapper;

import com.lms.Model.Entity.BorrowRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface BorrowRecordMapper {

    void insertBorrowRecord(BorrowRecord record);

    BorrowRecord selectBorrowRecordById(Long id);

     void updateBorrowRecord(BorrowRecord record);

    // 统计报表相关查询

    // 每日借阅量
    List<Map<String, Object>> countBorrowByDate();

    // 热门图书
    List<Map<String, Object>> getPopularBooks(@Param("limit") int limit);

    // 逾期记录
    List<BorrowRecord> getOverdueRecords();

    List<BorrowRecord> selectBorrowRecordsByUserId(Long userId);

    List<BorrowRecord> selectPendingBorrowApplies();

    List<BorrowRecord> selectPendingRenewApplies();

    void deleteBorrowRecordsByUserId(Long userId);


    List<BorrowRecord> findOverdueRecords(@Param("date") LocalDate date);

    List<BorrowRecord> selectAllBorrowRecords();

}
