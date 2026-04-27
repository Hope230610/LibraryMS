package com.lms.Controller;

import com.github.pagehelper.PageInfo;
import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Entity.StatisticsResult;
import com.lms.Service.StatisticsService;
import com.lms.Service.impl.AgentScheduleTasks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/admin/statistics")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "统计结果管理模块", description = "统计结果查询和管理接口")
public class StatisticsController {

    private final StatisticsService statisticsService;
    private final AgentScheduleTasks agentScheduleTasks;

    @GetMapping("/history")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查询统计历史列表")
    public Result<?> getStatisticsHistory(
            @Parameter(description = "统计类型 (DAILY/WEEKLY/MONTHLY)")
            @RequestParam(required = false) String statType,

            @Parameter(description = "执行状态 (SUCCESS/FAILED/RUNNING)")
            @RequestParam(required = false) String status,

            @Parameter(description = "开始日期 (yyyy-MM-dd)")
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,

            @Parameter(description = "结束日期 (yyyy-MM-dd)")
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,

            @Parameter(description = "页码，默认 1")
            @RequestParam(defaultValue = "1") int pageNum,

            @Parameter(description = "每页条数，默认 10")
            @RequestParam(defaultValue = "10") int pageSize) {

        log.info("查询统计历史: statType={}, status={}, startDate={}, endDate={}, pageNum={}, pageSize={}",
                statType, status, startDate, endDate, pageNum, pageSize);

        PageInfo<StatisticsResult> pageInfo = statisticsService.getStatisticsHistory(
                statType, status, startDate, endDate, pageNum, pageSize);

        Map<String, Object> result = new HashMap<>();
        result.put("total", pageInfo.getTotal());
        result.put("list", pageInfo.getList());
        result.put("pageNum", pageInfo.getPageNum());
        result.put("pageSize", pageInfo.getPageSize());
        result.put("pages", pageInfo.getPages());

        return Result.success(result);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "获取统计详情")
    public Result<?> getStatisticsDetail(@PathVariable Long id) {
        log.info("获取统计详情: id={}", id);
        StatisticsResult result = statisticsService.getStatisticsResultById(id);
        if (result == null) {
            return Result.error("统计结果不存在");
        }
        return Result.success(result);
    }

    @GetMapping("/latest/{type}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "获取最新统计")
    public Result<?> getLatestStatistics(
            @Parameter(description = "统计类型 (DAILY/WEEKLY/MONTHLY)")
            @PathVariable String type) {

        log.info("获取最新统计: type={}", type);
        StatisticsResult result = statisticsService.getLatestStatistics(type);
        return Result.success(result);
    }

    @PostMapping("/execute")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "手动触发统计任务")
    public Result<?> executeStatisticsTask(
            @Parameter(description = "统计类型 (DAILY/WEEKLY/MONTHLY)")
            @RequestParam String statType) {

        log.info("手动触发统计任务: statType={}", statType);
        try {
            agentScheduleTasks.triggerStatisticsTask(statType);
            return Result.success("统计任务已触发");
        } catch (Exception e) {
            log.error("触发统计任务失败: statType={}", statType, e);
            return Result.error("触发统计任务失败: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "删除统计结果")
    public Result<?> deleteStatistics(@PathVariable Long id) {
        log.info("删除统计结果: id={}", id);
        try {
            statisticsService.deleteStatisticsResult(id);
            return Result.success("删除成功");
        } catch (Exception e) {
            log.error("删除统计结果失败: id={}", id, e);
            return Result.error("删除失败: " + e.getMessage());
        }
    }
}
