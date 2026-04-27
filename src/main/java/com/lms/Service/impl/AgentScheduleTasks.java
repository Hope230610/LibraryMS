package com.lms.Service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.NotificationMapper;
import com.lms.Model.Entity.Notification;
import com.lms.Model.Entity.StatisticsResult;
import com.lms.Model.Entity.Users;
import com.lms.Service.ReportService;
import com.lms.Service.StatisticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class AgentScheduleTasks {

    private final ReportService reportService;
    private final StatisticsService statisticsService;
    private final StringRedisTemplate stringRedisTemplate;
    private final AccountMapper accountMapper;
    private final NotificationMapper notificationMapper;
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailFrom;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 每日统计任务：每天 00:00 执行
    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void dailyStatisticsTask() {
        executeStatisticsTask("DAILY", LocalDate.now());
    }

    // 每周统计任务：每周一 00:00 执行
    @Scheduled(cron = "0 0 0 ? * MON")
    @Transactional
    public void weeklyStatisticsTask() {
        executeStatisticsTask("WEEKLY", LocalDate.now());
    }

    // 每月统计任务：每月 1 日 00:00 执行
    @Scheduled(cron = "0 0 0 1 * ?")
    @Transactional
    public void monthlyStatisticsTask() {
        executeStatisticsTask("MONTHLY", LocalDate.now());
    }

    // 手动触发统计任务的方法（用于测试）
    @Transactional
    public void triggerStatisticsTask(String statType) {
        // 验证统计类型
        if (!"DAILY".equals(statType) && !"WEEKLY".equals(statType) && !"MONTHLY".equals(statType)) {
            throw new IllegalArgumentException("不支持的统计类型: " + statType);
        }
        executeStatisticsTask(statType, LocalDate.now());
    }

    private void executeStatisticsTask(String statType, LocalDate statDate) {
        String lockKey = "scheduled:statistics:" + statType;
        String lockValue = UUID.randomUUID().toString();

        // 尝试获取分布式锁
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, lockValue, 60, TimeUnit.MINUTES);

        if (Boolean.FALSE.equals(acquired)) {
            log.info("{} 统计任务已被其他实例执行，跳过", statType);
            return;
        }

        StatisticsResult result = null;
        try {
            log.info("开始执行 {} 统计任务: statDate={}", statType, statDate);

            // 创建统计结果记录
            result = StatisticsResult.builder()
                    .statType(statType)
                    .statDate(statDate)
                    .status("RUNNING")
                    .createdTime(LocalDateTime.now())
                    .updatedTime(LocalDateTime.now())
                    .build();

            statisticsService.saveStatisticsResult(result);

            // 执行统计
            Map<String, Object> stats = reportService.generateAllStatistics(statType, statDate);

            // 生成统计摘要
            String summary = reportService.generateStatisticsSummary(statType, stats);

            // 更新统计结果
            result.setStatData(objectMapper.writeValueAsString(stats));
            result.setSummary(summary);
            result.setStatus("SUCCESS");
            statisticsService.updateStatisticsResult(result);

            log.info("{} 统计任务执行完成: statDate={}, 摘要={}", statType, statDate, summary);

            // 发送通知
            sendStatisticsNotifications(statType, summary);

        } catch (Exception e) {
            log.error("{} 统计任务执行失败: statDate={}", statType, statDate, e);

            // 更新失败状态
            if (result != null) {
                result.setStatus("FAILED");
                result.setErrorMsg(e.getMessage());
                result.setUpdatedTime(LocalDateTime.now());
                statisticsService.updateStatisticsResult(result);
            }

            // 发送失败通知
            sendTaskFailedNotification(statType, e.getMessage());
        } finally {
            // 释放锁（仅当锁值匹配时删除，防止误删除）
            String currentLockValue = stringRedisTemplate.opsForValue().get(lockKey);
            if (lockValue.equals(currentLockValue)) {
                stringRedisTemplate.delete(lockKey);
            }
        }
    }

    /**
     * 发送统计完成通知
     */
    private void sendStatisticsNotifications(String statType, String summary) {
        // 获取所有管理员用户
        List<Users> admins = accountMapper.selectByRole("ADMIN");
        String subject = String.format("LibraryMS - %s统计报告", formatStatType(statType));

        for (Users admin : admins) {
            // 发送邮件通知
            if (admin.getEmail() != null && !admin.getEmail().isEmpty()) {
                sendStatisticsEmail(admin, subject, summary);
            }

            // 发送系统通知
            sendSystemNotification(admin, subject, summary);
        }
    }

    /**
     * 发送统计任务失败通知
     */
    private void sendTaskFailedNotification(String statType, String errorMessage) {
        List<Users> admins = accountMapper.selectByRole("ADMIN");
        String subject = String.format("LibraryMS - %s统计任务失败", formatStatType(statType));

        for (Users admin : admins) {
            if (admin.getEmail() != null && !admin.getEmail().isEmpty()) {
                sendFailureEmail(admin, subject, errorMessage);
            }

            sendSystemNotification(admin, subject, "统计任务执行失败，请查看系统日志");
        }
    }

    /**
     * 发送统计报告邮件
     */
    private void sendStatisticsEmail(Users user, String subject, String summary) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject(subject);
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                "系统已完成%s统计任务，以下是统计摘要：\n\n" +
                "%s\n\n" +
                "详细统计数据请登录系统查看。\n\n" +
                "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                subject,
                summary
        ));

        try {
            mailSender.send(message);
            log.info("统计报告邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送统计报告邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    /**
     * 发送任务失败邮件
     */
    private void sendFailureEmail(Users user, String subject, String errorMessage) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject(subject);
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                "%s任务执行失败。\n\n" +
                "错误信息：%s\n\n" +
                "请及时检查系统状态。\n\n" +
                "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                subject,
                errorMessage
        ));

        try {
            mailSender.send(message);
            log.info("任务失败通知邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送任务失败通知邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    /**
     * 发送系统通知
     */
    private void sendSystemNotification(Users user, String title, String content) {
        Notification notification = Notification.builder()
                .senderId(0L) // 0 表示系统发送
                .receiverId(user.getUserId())
                .receiverType("ADMIN")
                .title(title)
                .content(content)
                .status("UNREAD")
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();

        try {
            notificationMapper.insert(notification);
            log.info("系统通知已创建: userId={}", user.getUserId());
        } catch (Exception e) {
            log.error("创建系统通知失败: userId={}", user.getUserId(), e);
        }
    }

    /**
     * 格式化统计类型显示名称
     */
    private String formatStatType(String statType) {
        switch (statType) {
            case "DAILY":
                return "每日";
            case "WEEKLY":
                return "每周";
            case "MONTHLY":
                return "每月";
            default:
                return "统计";
        }
    }
}
