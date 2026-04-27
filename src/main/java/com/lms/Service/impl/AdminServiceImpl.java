package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.FineMapper;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Users;
import com.lms.Service.AdminService;
import com.lms.Utils.RedisKeyUtil;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Service
@Slf4j
public class AdminServiceImpl implements AdminService {

    @Resource
    AccountMapper accountMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    PasswordEncoder passwordEncoder;

    @Resource
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailFrom;

    @Resource(name = "mailTaskExecutor")
    private Executor mailTaskExecutor;

    // 修改用户状态( 0: NORMAL正常, 1: FROZEN冻结, 2: DELETED注销 )
    @Override
    @Transactional
    public void ModifyStatus(UserDTO userDTO) {
        Users user = accountMapper.findByUsername(userDTO.getUsername());
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        int oldStatus = user.getStatus();
        int newStatus = userDTO.getStatus();

        // 如果状态没有变化，直接返回
        if (oldStatus == newStatus) {
            log.info("用户状态未变化: username={}, status={}", userDTO.getUsername(), newStatus);
            return;
        }

        user.setStatus(newStatus);
        user.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(user);

        // 账号状态变更为非正常时，强制失效会话
        if (newStatus != com.lms.Constant.UserStatus.NORMAL) {
            String loginTokenKey = RedisKeyUtil.loginTokenKey(user.getUserId());
            redisTemplate.delete(loginTokenKey);
        }

        // 发送状态变更通知邮件
        sendStatusChangeNotification(user, oldStatus, newStatus);

        log.info("用户状态已修改: username={}, oldStatus={}, newStatus={}", 
                userDTO.getUsername(), oldStatus, newStatus);
    }

    /**
     * 发送状态变更通知邮件
     */
    private void sendStatusChangeNotification(Users user, int oldStatus, int newStatus) {
        if (user.getEmail() == null || user.getEmail().isEmpty()) {
            log.warn("用户没有邮箱，跳过发送通知: username={}", user.getUsername());
            return;
        }

        final String toEmail = user.getEmail();
        final String username = user.getUsername();
        final String displayName = user.getName() != null ? user.getName() : user.getUsername();

        String statusText;
        String message;
        switch (newStatus) {
            case 0:
                statusText = "正常";
                message = "您的账户状态已恢复正常，可以正常使用所有功能。";
                break;
            case 1:
                statusText = "冻结";
                message = "您的账户已被冻结。您可以登录查看信息，但无法借阅图书。如有疑问，请联系管理员。";
                break;
            case 2:
                statusText = "注销";
                message = "您的账户已被注销。已注销的账户无法登录，历史借阅记录将保留。";
                break;
            default:
                statusText = "未知";
                message = "您的账户状态已发生变更。";
        }

        final String finalStatusText = statusText;
        final String finalMessage = message;

        CompletableFuture.runAsync(() -> {
            SimpleMailMessage mailMessage = new SimpleMailMessage();
            mailMessage.setFrom(mailFrom);
            mailMessage.setTo(toEmail);
            mailMessage.setSubject("LibraryMS - 账户状态变更通知");
            mailMessage.setText(String.format(
                    "尊敬的%s，\n\n" +
                            "您的账户状态已变更为：%s\n\n" +
                            "%s\n\n" +
                            "如有疑问，请联系管理员。\n\n" +
                            "LibraryMS 系统",
                    displayName,
                    finalStatusText,
                    finalMessage
            ));

            try {
                mailSender.send(mailMessage);
                log.info("状态变更通知邮件已发送: username={}, email={}", username, toEmail);
            } catch (Exception e) {
                // M3: 邮件发送失败时记录详细警告，便于运维排查和重试
                log.error("【邮件发送失败-需关注】状态变更通知邮件发送失败: username={}, email={}, newStatus={}, error={}",
                        username, toEmail, finalStatusText, e.getMessage(), e);
            }
        }, mailTaskExecutor);
    }

    @Resource
    private BorrowRecordMapper borrowRecordMapper;

    @Resource
    private FineMapper fineMapper;

    @Resource
    private BookReservationMapper bookReservationMapper;

    // 批量添加用户
    @Override
    @Transactional
    public Map<String, Object> batchAddUser(String userList) {
        int successCount = 0;
        List<Map<String, String>> failureList = new ArrayList<>();

        if (userList == null || userList.isBlank()) {
            Map<String, Object> result = new HashMap<>();
            result.put("successCount", 0);
            result.put("failureList", failureList);
            return result;
        }

        String[] lines = userList.split("\\r?\\n");
        int lineNumber = 0;

        for (String line : lines) {
            lineNumber++;
            if (line.isBlank()) {
                continue;
            }

            String[] parts = line.trim().split("\\s+");
            if (parts.length < 2) {
                Map<String, String> failure = new HashMap<>();
                failure.put("line", String.valueOf(lineNumber));
                failure.put("username", parts.length > 0 ? parts[0] : "");
                failure.put("reason", "格式错误：需要至少包含用户名和姓名");
                failureList.add(failure);
                log.warn("跳过无效行 {}: {}", lineNumber, line);
                continue;
            }

            String username = parts[0];
            String name = parts[1];

            // 检查用户名是否已存在
            if (accountMapper.existsByUsername(username)) {
                Map<String, String> failure = new HashMap<>();
                failure.put("line", String.valueOf(lineNumber));
                failure.put("username", username);
                failure.put("reason", "用户名已存在");
                failureList.add(failure);
                log.info("用户名 {} 已存在，跳过。", username);
                continue;
            }

            try {
                Users user = new Users();
                user.setUsername(username);
                user.setName(name);
                // 默认密码123456，建议首次登录强制修改
                user.setPassword(passwordEncoder.encode("123456"));
                user.setRole("USER");
                user.setEmail("");
                user.setPhone("");
                user.setStatus(0);
                user.setEmailVerified((byte) 0);
                user.setCreateTime(LocalDateTime.now());
                user.setUpdateTime(LocalDateTime.now());

                accountMapper.insertUser(user);
                successCount++;

                // 如果有邮箱，发送激活邮件（这里暂时不处理，因为API文档说格式是username name）
                // 可以根据实际需求扩展格式支持邮箱

                log.info("成功添加用户: username={}, name={}", username, name);
            } catch (Exception e) {
                Map<String, String> failure = new HashMap<>();
                failure.put("line", String.valueOf(lineNumber));
                failure.put("username", username);
                failure.put("reason", "添加失败: " + e.getMessage());
                failureList.add(failure);
                log.error("添加用户失败: username={}, name={}", username, name, e);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("successCount", successCount);
        result.put("failureList", failureList);
        log.info("批量添加用户完成: 成功={}, 失败={}", successCount, failureList.size());
        return result;
    }

    @Override
    @Transactional
    public void deleteUser(String username, Long currentUserId) {
        Users user = accountMapper.findByUsername(username);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        // 管理员不能删除自己的账号
        if (currentUserId != null && user.getUserId().equals(currentUserId)) {
            throw new BusinessException("管理员不能删除自己的账号");
        }

        // 检查用户是否有未归还图书
        List<BorrowRecord> borrowRecords = borrowRecordMapper.selectBorrowRecordsByUserId(user.getUserId());
        for (BorrowRecord record : borrowRecords) {
            if (record.getStatus() == com.lms.Constant.BorrowStatus.BORROWING) {  // 借阅中
                throw new BusinessException("该用户还有未归还的图书，无法删除");
            }
        }

        // 检查用户是否有未缴纳罚款
        if (!fineMapper.getUnpaidByUserId(user.getUserId()).isEmpty()) {
            throw new BusinessException("该用户还有未缴纳的罚款，无法删除");
        }

        // 软删除：将用户状态改为DELETED，不真正删除数据
        user.setStatus(com.lms.Constant.UserStatus.DELETED);
        user.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(user);

        log.info("用户已软删除: username={}, userId={}", username, user.getUserId());
    }
}
