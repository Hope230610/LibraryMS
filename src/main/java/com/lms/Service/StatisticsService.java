package com.lms.Service;

import com.lms.Model.Entity.StatisticsResult;
import com.github.pagehelper.PageInfo;

import java.time.LocalDate;
import java.util.List;

public interface StatisticsService {
    // 保存统计结果
    Long saveStatisticsResult(StatisticsResult result);

    // 更新统计结果
    void updateStatisticsResult(StatisticsResult result);

    // 根据ID查询统计结果
    StatisticsResult getStatisticsResultById(Long id);

    // 查询统计历史（分页）
    PageInfo<StatisticsResult> getStatisticsHistory(String statType, String status, LocalDate startDate, LocalDate endDate,
                                                    int pageNum, int pageSize);

    // 获取最新的统计结果
    StatisticsResult getLatestStatistics(String statType);

    // 查询所有统计结果
    List<StatisticsResult> getAllStatistics();

    // 删除统计结果
    void deleteStatisticsResult(Long id);
}
