package com.lms.Mapper;

import com.lms.Model.Entity.StatisticsResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface StatisticsResultMapper {

    int insert(StatisticsResult result);

    int updateById(StatisticsResult result);

    StatisticsResult selectById(@Param("id") Long id);

    List<StatisticsResult> selectByTypeAndDateRange(
            @Param("statType") String statType,
            @Param("status") String status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    StatisticsResult selectLatestByType(@Param("statType") String statType);

    List<StatisticsResult> selectAll();

    int deleteById(@Param("id") Long id);
}
