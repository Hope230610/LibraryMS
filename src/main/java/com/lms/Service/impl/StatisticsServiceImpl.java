package com.lms.Service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.lms.Mapper.StatisticsResultMapper;
import com.lms.Model.Entity.StatisticsResult;
import com.lms.Service.StatisticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class StatisticsServiceImpl implements StatisticsService {

    private final StatisticsResultMapper statisticsResultMapper;

    @Override
    @Transactional
    public Long saveStatisticsResult(StatisticsResult result) {
        log.info("保存统计结果: statType={}, statDate={}", result.getStatType(), result.getStatDate());
        statisticsResultMapper.insert(result);
        return result.getId();
    }

    @Override
    @Transactional
    public void updateStatisticsResult(StatisticsResult result) {
        log.info("更新统计结果: id={}", result.getId());
        statisticsResultMapper.updateById(result);
    }

    @Override
    public StatisticsResult getStatisticsResultById(Long id) {
        return statisticsResultMapper.selectById(id);
    }

    @Override
    public PageInfo<StatisticsResult> getStatisticsHistory(String statType, String status, LocalDate startDate,
                                                           LocalDate endDate, int pageNum, int pageSize) {
        log.info("查询统计历史: statType={}, status={}, startDate={}, endDate={}, pageNum={}, pageSize={}",
                statType, status, startDate, endDate, pageNum, pageSize);
        PageHelper.startPage(pageNum, pageSize);
        List<StatisticsResult> list = statisticsResultMapper.selectByTypeAndDateRange(
                statType, status, startDate, endDate);
        return new PageInfo<>(list);
    }

    @Override
    public StatisticsResult getLatestStatistics(String statType) {
        return statisticsResultMapper.selectLatestByType(statType);
    }

    @Override
    public List<StatisticsResult> getAllStatistics() {
        return statisticsResultMapper.selectAll();
    }

    @Override
    @Transactional
    public void deleteStatisticsResult(Long id) {
        log.info("删除统计结果: id={}", id);
        statisticsResultMapper.deleteById(id);
    }
}
