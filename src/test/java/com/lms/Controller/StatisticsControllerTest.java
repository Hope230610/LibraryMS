package com.lms.Controller;

import com.github.pagehelper.PageInfo;
import com.lms.Common.Result;
import com.lms.Model.Entity.StatisticsResult;
import com.lms.Service.StatisticsService;
import com.lms.Service.impl.AgentScheduleTasks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatisticsControllerTest {

    @Mock
    private StatisticsService statisticsService;

    @Mock
    private AgentScheduleTasks agentScheduleTasks;

    private StatisticsController statisticsController;

    @BeforeEach
    void setUp() {
        statisticsController = new StatisticsController(statisticsService, agentScheduleTasks);
    }

    @Test
    void getStatisticsHistory_passesStatusAndReturnsPageData() {
        StatisticsResult stat = StatisticsResult.builder().id(1L).statType("DAILY").status("SUCCESS").build();
        PageInfo<StatisticsResult> pageInfo = new PageInfo<>(List.of(stat));
        pageInfo.setTotal(1);
        pageInfo.setPageNum(2);
        pageInfo.setPageSize(20);
        pageInfo.setPages(1);

        when(statisticsService.getStatisticsHistory(
                "DAILY", "SUCCESS", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 21), 2, 20
        )).thenReturn(pageInfo);

        Result<?> result = statisticsController.getStatisticsHistory(
                "DAILY", "SUCCESS", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 21), 2, 20);

        assertEquals(1, result.getCode());
        Map<?, ?> data = assertInstanceOf(Map.class, result.getData());
        assertEquals(1L, data.get("total"));
        assertEquals(List.of(stat), data.get("list"));
        verify(statisticsService).getStatisticsHistory(
                "DAILY", "SUCCESS", LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 21), 2, 20);
    }

    @Test
    void getStatisticsDetail_existingRecord_returnsSuccess() {
        StatisticsResult stat = StatisticsResult.builder().id(9L).summary("summary").build();
        when(statisticsService.getStatisticsResultById(9L)).thenReturn(stat);

        Result<?> result = statisticsController.getStatisticsDetail(9L);

        assertEquals(1, result.getCode());
        assertSame(stat, result.getData());
    }

    @Test
    void getStatisticsDetail_missingRecord_returnsError() {
        when(statisticsService.getStatisticsResultById(10L)).thenReturn(null);

        Result<?> result = statisticsController.getStatisticsDetail(10L);

        assertEquals(0, result.getCode());
        assertEquals("统计结果不存在", result.getMsg());
    }

    @Test
    void executeStatisticsTask_callsScheduler() {
        doNothing().when(agentScheduleTasks).triggerStatisticsTask("MONTHLY");

        Result<?> result = statisticsController.executeStatisticsTask("MONTHLY");

        assertEquals(1, result.getCode());
        assertEquals("统计任务已触发", result.getMsg());
        verify(agentScheduleTasks).triggerStatisticsTask("MONTHLY");
    }

    @Test
    void deleteStatistics_callsService() {
        doNothing().when(statisticsService).deleteStatisticsResult(12L);

        Result<?> result = statisticsController.deleteStatistics(12L);

        assertEquals(1, result.getCode());
        assertEquals("删除成功", result.getMsg());
        verify(statisticsService).deleteStatisticsResult(12L);
    }
}
