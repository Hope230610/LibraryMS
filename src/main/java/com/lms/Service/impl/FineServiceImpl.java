package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.FineMapper;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Fine;
import com.lms.Model.Entity.Users;
import com.lms.Model.Vo.FineVO;
import com.lms.Service.FineService;
import com.lms.Utils.UserContextUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Slf4j
public class FineServiceImpl implements FineService {

    @Resource
    private FineMapper fineMapper;

    @Resource
    private BorrowRecordMapper borrowRecordMapper;

    @Resource
    private BookMapper bookMapper;

    @Resource
    private AccountMapper accountMapper;

    @Resource
    private JavaMailSender mailSender;

    // M2: 注入 StringRedisTemplate 用于定时任务分布式锁
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Value("${spring.mail.username}")
    private String mailFrom;

    private static final BigDecimal DAILY_FINE_RATE = new BigDecimal("0.50");

    @Override
    @Scheduled(cron = "0 0 9 * * ?")
    @Transactional
    public void generateOverdueFines() {
        // M2: 分布式锁，防止多实例重复执行定时任务
        String lockKey = "scheduled:generateOverdueFines";
        String lockValue = UUID.randomUUID().toString();
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, lockValue, 30, TimeUnit.MINUTES);
        if (Boolean.FALSE.equals(acquired)) {
            log.info("generateOverdueFines 已被其他实例执行，跳过");
            return;
        }
        try {
            doGenerateOverdueFines();
        } finally {
            // 释放锁：仅当锁值匹配时删除
            String current = stringRedisTemplate.opsForValue().get(lockKey);
            if (lockValue.equals(current)) {
                stringRedisTemplate.delete(lockKey);
            }
        }
    }

    private void doGenerateOverdueFines() {
        List<BorrowRecord> overdueRecords = borrowRecordMapper.findOverdueRecords(LocalDate.now());
        for (BorrowRecord record : overdueRecords) {
            // 检查是否已经存在未支付的罚款，避免重复生成
            List<Fine> existingFines = fineMapper.getUnpaidByUserId(record.getUserId());
            boolean alreadyHasFine = existingFines.stream()
                    .anyMatch(f -> f.getBorrowRecordId() != null &&
                            f.getBorrowRecordId().equals(record.getBorrowRecordId()) &&
                            "OVERDUE".equals(f.getReason()));

            if (alreadyHasFine) {
                continue; // 如果已存在未支付的逾期罚款，跳过
            }

            long overdueDays = ChronoUnit.DAYS.between(record.getReturnDate(), LocalDate.now());
            if (overdueDays > 0) {
                BigDecimal amount = DAILY_FINE_RATE.multiply(new BigDecimal(overdueDays));

                Fine fine = new Fine();
                fine.setFineId(null); // 让数据库自动生成ID
                fine.setUserId(record.getUserId());
                fine.setBorrowRecordId(record.getBorrowRecordId());
                fine.setAmount(amount);
                fine.setReason("OVERDUE");
                fine.setStatus("UNPAID");
                fine.setCreationDate(LocalDateTime.now());
                fineMapper.insertFine(fine);
            }
        }
    }

    @Override
    @Transactional
    public void payFine(Long fineId) {
        Long userId = UserContextUtil.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        Fine fine = fineMapper.getFineById(fineId);

        if (fine == null) {
            throw new BusinessException("罚款不存在");
        }

        if (!fine.getUserId().equals(userId)) {
            throw new BusinessException("您没有权限支付此罚款");
        }

        if ("PAID".equals(fine.getStatus())) {
            throw new BusinessException("此罚款已支付");
        }

        fine.setStatus("PAID");
        fine.setPaymentDate(LocalDateTime.now());
        fineMapper.update(fine);
    }

    @Override
    public List<FineVO> getMyFines() {
        Long userId = UserContextUtil.getCurrentUserId();
        List<Fine> fines = fineMapper.getFineByUserId(userId);
        return fines.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    @Override
    public boolean hasUnpaidFines(Long userId) {
        return !fineMapper.getUnpaidByUserId(userId).isEmpty();
    }

    private FineVO convertToVO(Fine fine) {
        FineVO vo = new FineVO();
        vo.setFineId(fine.getFineId());
        vo.setBorrowRecordId(fine.getBorrowRecordId());
        vo.setAmount(fine.getAmount());
        vo.setReason(fine.getReason());
        vo.setStatus(fine.getStatus());

        // L4: 直接使用 LocalDateTime，无需转换
        vo.setCreationDate(fine.getCreationDate());

        // 获取图书信息
        if (fine.getBorrowRecordId() != null) {
            BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(fine.getBorrowRecordId());
            if (record != null) {
                Book book = bookMapper.selectBookById(record.getBookId());
                if (book != null) {
                    vo.setBookName(book.getTitle());
                }
            }
        }

        // 获取用户信息
        if (fine.getUserId() != null) {
            Users user = accountMapper.getUserById(fine.getUserId());
            if (user != null) {
                vo.setUsername(user.getUsername());
            }
        }

        return vo;
    }

    @Override
    @Transactional
    public void adminReduceFine(Long fineId, java.math.BigDecimal reduceAmount) {
        Fine fine = fineMapper.getFineById(fineId);
        if (fine == null) {
            throw new BusinessException("罚款不存在");
        }

        // 减免金额不能超过原罚款金额
        if (reduceAmount == null || reduceAmount.compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new BusinessException("减免金额必须大于0");
        }
        if (reduceAmount.compareTo(fine.getAmount()) > 0) {
            throw new BusinessException("减免金额不能超过原罚款金额");
        }

        // 减免后，罚款记录状态仍为UNPAID（未缴纳）
        fine.setAmount(fine.getAmount().subtract(reduceAmount));
        fineMapper.update(fine);

        // 通知用户：罚款已减免，新的罚款金额为XXX元
        Users user = accountMapper.getUserById(fine.getUserId());
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
            sendFineReductionEmail(user, fine, reduceAmount);
        }

        log.info("罚款已减免: fineId={}, userId={}, reduceAmount={}, newAmount={}", 
                fineId, fine.getUserId(), reduceAmount, fine.getAmount());
    }

    /**
     * 发送罚款减免邮件（M3: 失败时记录警告日志并标记）
     */
    private void sendFineReductionEmail(Users user, Fine fine, java.math.BigDecimal reduceAmount) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 罚款已减免");
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                "您的罚款已减免。\n\n" +
                "减免金额：%.2f 元\n" +
                "新的罚款金额：%.2f 元\n\n" +
                "感谢您的配合。\n\n" +
                "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                reduceAmount,
                fine.getAmount()
        ));

        try {
            mailSender.send(message);
            log.info("罚款减免邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            // M3: 邮件发送失败时记录详细警告，便于运维排查和重试
            log.error("【邮件发送失败-需关注】罚款减免邮件发送失败: userId={}, email={}, fineId={}, error={}",
                    user.getUserId(), user.getEmail(), fine.getFineId(), e.getMessage(), e);
        }
    }

    @Override
    public java.util.Map<String, Object> adminFineStats() {
        // 安全审计#9: 使用专用的getAllFines方法替代传null参数
        List<Fine> allFines = fineMapper.getAllFines();

        java.math.BigDecimal totalUnpaid = java.math.BigDecimal.ZERO;
        java.math.BigDecimal totalPaid = java.math.BigDecimal.ZERO;

        for (Fine fine : allFines) {
            if ("UNPAID".equals(fine.getStatus())) {
                totalUnpaid = totalUnpaid.add(fine.getAmount());
            } else if ("PAID".equals(fine.getStatus())) {
                totalPaid = totalPaid.add(fine.getAmount());
            }
        }

        java.util.Map<String, Object> result = new HashMap<>();
        result.put("totalUnpaid", totalUnpaid);
        result.put("totalPaid", totalPaid);
        result.put("totalFines", allFines.size());

        // 按月份统计罚款金额分布（这里简化处理）
        // 实际应该按月份分组统计

        log.info("罚款统计查询完成: totalUnpaid={}, totalPaid={}", totalUnpaid, totalPaid);
        return result;
    }
}
