package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookCopyMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.Users;
import com.lms.Service.BorrowService;
import com.lms.Service.FineService;
import com.lms.Service.InventoryService;
import com.lms.Utils.UserContextUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class BorrowServiceImpl implements BorrowService {

    @Resource
    private BorrowRecordMapper borrowRecordMapper;

    @Resource
    private BookMapper bookMapper;

    @Resource
    private InventoryService inventoryService;

    @Resource
    private AccountMapper accountMapper;

    @Resource
    private FineService fineService;

    @Resource
    private BookReservationMapper bookReservationMapper;

    @Resource
    private BookCopyMapper bookCopyMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailFrom;

    @Resource
    private com.lms.Mapper.FineMapper fineMapper;

    private static final int DEFAULT_BORROW_DAYS = 30;
    private static final int DEFAULT_RENEW_DAYS = 15;
    private static final int MIN_BORROW_DAYS = 1;
    private static final int MAX_BORROW_DAYS = 180;
    private static final int MIN_RENEW_DAYS = 1;
    private static final int MAX_RENEW_DAYS = 60;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminApproveBorrow(Long userId, Long bookId, Integer days) {
        if (fineService.hasUnpaidFines(userId)) {
            throw new BusinessException("您存在未缴纳的罚款，暂时无法借书");
        }
        int borrowDays = validateBorrowDays(days, DEFAULT_BORROW_DAYS);
        Book book = bookMapper.selectBookById(bookId);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }

        // 查找可用副本
        List<BookCopy> copies = bookCopyMapper.selectByBookId(bookId);
        BookCopy availableCopy = null;
        for (BookCopy copy : copies) {
            if ("AVAILABLE".equals(copy.getStatus())) {
                availableCopy = copy;
                break;
            }
        }
        if (availableCopy == null) {
            throw new BusinessException("该图书暂无可用副本");
        }

        // 审批通过后，借阅记录状态改为APPROVED（已批准）
        LocalDate today = LocalDate.now();
        BorrowRecord record = BorrowRecord.builder()
                .userId(userId)
                .bookId(bookId)
                .copyId(availableCopy.getCopyId())
                .borrowDate(today)
                .returnDate(today.plusDays(borrowDays))
                .status(0) // 借阅中
                .applyStatus(1) // 已批准
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        borrowRecordMapper.insertBorrowRecord(record);

        // 副本状态改为BORROWED（已借出）
        bookCopyMapper.updateStatus(availableCopy.getCopyId(), "BORROWED");

        // 发送邮件通知用户：借阅成功，到期日期
        Users user = accountMapper.getUserById(userId);
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty()) {
            sendBorrowApprovalEmail(user, book, record.getReturnDate());
        }

        log.info("管理员直接批准借阅: userId={}, bookId={}, recordId={}", userId, bookId, record.getBorrowRecordId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void userApplyBorrow(Long bookId, Integer days) {
        Long userId = UserContextUtil.getCurrentUserId();

        // 前置检查1：用户状态是否正常（FROZEN和DELETED不可借阅）
        Users user = accountMapper.getUserById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (user.getStatus() == com.lms.Constant.UserStatus.FROZEN) {
            throw new BusinessException("账户已冻结，无法借阅图书");
        }
        if (user.getStatus() == com.lms.Constant.UserStatus.DELETED) {
            throw new BusinessException("账户已注销，无法借阅图书");
        }

        // 前置检查2：邮箱是否已验证（未验证不可借阅）
        int borrowDays = validateBorrowDays(days, DEFAULT_BORROW_DAYS);

        if (!isEmailVerified(user)) {
            throw new BusinessException("邮箱未验证，无法借阅图书");
        }

        // 前置检查3：当前借阅+预约数量是否≥10本（超额拒绝）
        List<BorrowRecord> currentBorrows = borrowRecordMapper.selectBorrowRecordsByUserId(userId);
        int currentBorrowCount = 0;
        for (BorrowRecord r : currentBorrows) {
            if (r.getStatus() == com.lms.Constant.BorrowStatus.BORROWING || (r.getApplyStatus() != null && r.getApplyStatus() == com.lms.Constant.BorrowStatus.APPLY_PENDING)) {
                currentBorrowCount++;
            }
        }
        List<BookReservation> currentReservations = bookReservationMapper.getByUserId(userId);
        int reservationCount = 0;
        for (BookReservation r : currentReservations) {
            if ("PENDING".equals(r.getStatus()) || "NOTIFIED".equals(r.getStatus())) {
                reservationCount++;
            }
        }
        if (currentBorrowCount + reservationCount >= 10) {
            throw new BusinessException("当前借阅和预约数量已达上限（10本），无法继续借阅");
        }

        // 前置检查4：是否有未缴纳的罚款（有罚款不可借阅）
        if (fineService.hasUnpaidFines(userId)) {
            throw new BusinessException("您存在未缴纳的罚款，暂时无法借书");
        }

        // 前置检查5：图书副本状态是否为AVAILABLE（不可借则拒绝）
        List<BookCopy> copies = bookCopyMapper.selectByBookId(bookId);
        BookCopy availableCopy = null;
        for (BookCopy copy : copies) {
            if ("AVAILABLE".equals(copy.getStatus())) {
                availableCopy = copy;
                break;
            }
        }
        if (availableCopy == null) {
            throw new BusinessException("该图书暂无可用副本");
        }

        // 分布式锁机制：使用Redis分布式锁锁定该副本
        // 将copyId保存为final变量，避免lambda表达式中变量必须是final的问题
        final Long copyId = availableCopy.getCopyId();
        // M1: 分布式锁超时从 30s 增加到 60s，防止长事务导致锁提前释放
        String lockKey = "borrow:copy:" + copyId;
        String lockValue = UUID.randomUUID().toString();
        Boolean lockAcquired = redisTemplate.opsForValue().setIfAbsent(lockKey, lockValue, 60, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(lockAcquired)) {
            throw new BusinessException("该副本正在被其他用户借阅，请稍后再试");
        }

        try {
            // 双重检查副本状态，确保并发安全
            BookCopy copyCheck = bookCopyMapper.selectByBookId(bookId).stream()
                    .filter(c -> c.getCopyId().equals(copyId))
                    .findFirst()
                    .orElse(null);
            if (copyCheck == null || !"AVAILABLE".equals(copyCheck.getStatus())) {
                throw new BusinessException("该副本已被其他用户借阅");
            }

            // 预扣减库存：创建借阅记录（状态：PENDING）
            LocalDate today = LocalDate.now();
            BorrowRecord record = BorrowRecord.builder()
                    .userId(userId)
                    .bookId(bookId)
                    .copyId(copyId)
                    .borrowDate(null)
                    .returnDate(today.plusDays(borrowDays))
                    .status(9) // 待审核借阅
                    .applyStatus(0) // 待审核
                    .createTime(LocalDateTime.now())
                    .updateTime(LocalDateTime.now())
                    .build();
            borrowRecordMapper.insertBorrowRecord(record);

            // 副本状态改为RESERVED（预约保留）
            bookCopyMapper.updateStatus(copyId, "RESERVED");

            // 发送通知给管理员待审核（这里简化处理，实际应该发送邮件或系统消息）
            log.info("用户提交借阅申请: userId={}, bookId={}, recordId={}", userId, bookId, record.getBorrowRecordId());

        } finally {
            // 释放锁：使用Lua脚本确保原子性，避免竞态条件
            // Lua脚本：只有当锁的值匹配时才删除锁
            String luaScript = "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "    return redis.call('del', KEYS[1]) " +
                    "else " +
                    "    return 0 " +
                    "end";
            org.springframework.data.redis.core.script.DefaultRedisScript<Long> script = new org.springframework.data.redis.core.script.DefaultRedisScript<>();
            script.setScriptText(luaScript);
            script.setResultType(Long.class);
            redisTemplate.execute(script, java.util.Collections.singletonList(lockKey), lockValue);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminApproveApply(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null || (record.getApplyStatus() == null || record.getApplyStatus() != 0)) {
            throw new BusinessException("申请记录不存在或状态非法");
        }

        // 批准操作：借阅记录状态改为APPROVED（已批准）
        LocalDate today = LocalDate.now();
        record.setBorrowDate(today);
        if (record.getReturnDate() == null) {
            record.setReturnDate(today.plusDays(DEFAULT_BORROW_DAYS));
        }
        record.setStatus(0); // 借阅中
        record.setApplyStatus(1); // 已批准
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);

        // ??????? BORROWED
        Long copyId = record.getCopyId();
        if (copyId == null) {
            List<BookCopy> copies = bookCopyMapper.selectByBookId(record.getBookId());
            for (BookCopy copy : copies) {
                if ("RESERVED".equals(copy.getStatus())) {
                    copyId = copy.getCopyId();
                    record.setCopyId(copyId);
                    borrowRecordMapper.updateBorrowRecord(record);
                    break;
                }
            }
        }
        if (copyId == null) {
            throw new BusinessException("???????");
        }
        bookCopyMapper.updateStatus(copyId, "BORROWED");

        // 发送邮件通知用户：借阅成功，到期日期
        Users user = accountMapper.getUserById(record.getUserId());
        Book book = bookMapper.selectBookById(record.getBookId());
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty() && book != null) {
            sendBorrowApprovalEmail(user, book, record.getReturnDate());
        }

        log.info("借阅申请已批准: recordId={}, userId={}, bookId={}", recordId, record.getUserId(), record.getBookId());
    }

    /**
     * 发送借阅批准邮件
     */
    private void sendBorrowApprovalEmail(Users user, Book book, LocalDate returnDate) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 借阅申请已批准");
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                        "您的借阅申请已通过审核。\n\n" +
                        "图书信息：\n" +
                        "书名：《%s》\n" +
                        "作者：%s\n\n" +
                        "借阅日期：%s\n" +
                        "到期日期：%s\n\n" +
                        "请按时归还，逾期将产生罚款。\n\n" +
                        "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                book.getTitle(),
                book.getAuthor() != null ? book.getAuthor() : "未知",
                LocalDate.now(),
                returnDate));

        try {
            mailSender.send(message);
            log.info("借阅批准邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送借阅批准邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminRejectApply(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null || (record.getApplyStatus() == null || record.getApplyStatus() != 0)) {
            throw new BusinessException("申请记录不存在或状态非法");
        }

        // 拒绝操作：借阅记录状态改为REJECTED（已拒绝）
        record.setApplyStatus(2); // 已拒绝
        record.setStatus(10); // 申请被拒
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);

        // ??????? AVAILABLE
        Long copyId = record.getCopyId();
        if (copyId != null) {
            bookCopyMapper.updateStatus(copyId, "AVAILABLE");
        } else {
            List<BookCopy> copies = bookCopyMapper.selectByBookId(record.getBookId());
            for (BookCopy copy : copies) {
                if ("RESERVED".equals(copy.getStatus())) {
                    bookCopyMapper.updateStatus(copy.getCopyId(), "AVAILABLE");
                    break;
                }
            }
        }


        // 发送邮件通知用户：申请被拒绝
        Users user = accountMapper.getUserById(record.getUserId());
        Book book = bookMapper.selectBookById(record.getBookId());
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty() && book != null) {
            sendBorrowRejectionEmail(user, book);
        }

        log.info("借阅申请已拒绝: recordId={}, userId={}, bookId={}", recordId, record.getUserId(), record.getBookId());
    }

    /**
     * 发送借阅拒绝邮件
     */
    private void sendBorrowRejectionEmail(Users user, Book book) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 借阅申请未通过");
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                        "很抱歉，您的借阅申请未通过审核。\n\n" +
                        "图书信息：\n" +
                        "书名：《%s》\n" +
                        "作者：%s\n\n" +
                        "如有疑问，请联系管理员。\n\n" +
                        "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                book.getTitle(),
                book.getAuthor() != null ? book.getAuthor() : "未知"));

        try {
            mailSender.send(message);
            log.info("借阅拒绝邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送借阅拒绝邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminConfirmReturn(Long recordId) {
        adminConfirmReturn(recordId, false, null, null);
    }

    /**
     * 管理员确认归还（含损坏登记）
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminConfirmReturn(Long recordId, Boolean damage, String damageDescription,
            java.math.BigDecimal damageFine) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null) {
            throw new BusinessException("借阅记录不存在");
        }
        if (record.getStatus() != 0) {
            throw new BusinessException("该借阅记录已归还，无法重复确认");
        }

        LocalDate today = LocalDate.now();
        java.math.BigDecimal totalFine = java.math.BigDecimal.ZERO;

        // 自动计算逾期罚款
        if (record.getReturnDate() != null && today.isAfter(record.getReturnDate())) {
            long overdueDays = today.toEpochDay() - record.getReturnDate().toEpochDay();
            java.math.BigDecimal overdueFine = java.math.BigDecimal.valueOf(1.0) // 每天1元
                    .multiply(java.math.BigDecimal.valueOf(overdueDays));
            totalFine = totalFine.add(overdueFine);
        }

        // 损坏罚款
        if (Boolean.TRUE.equals(damage) && damageFine != null) {
            totalFine = totalFine.add(damageFine);
        }

        // 创建罚款记录（如果有罚款）
        if (totalFine.compareTo(java.math.BigDecimal.ZERO) > 0) {
            // 安全审计#14: 使用注入的fineMapper创建罚款记录
            com.lms.Model.Entity.Fine fine = new com.lms.Model.Entity.Fine();
            fine.setUserId(record.getUserId());
            fine.setBorrowRecordId(recordId);
            fine.setAmount(totalFine);
            fine.setReason(Boolean.TRUE.equals(damage) ? "OVERDUE_AND_DAMAGE" : "OVERDUE");
            fine.setStatus("UNPAID");
            fine.setCreationDate(LocalDateTime.now());
            fineMapper.insertFine(fine);
            record.setFineAmount(totalFine);
        }

        // ??????? AVAILABLE
        Long copyId = record.getCopyId();
        if (copyId != null) {
            bookCopyMapper.updateStatus(copyId, "AVAILABLE");
        } else {
            List<BookCopy> copies = bookCopyMapper.selectByBookId(record.getBookId());
            for (BookCopy copy : copies) {
                if ("BORROWED".equals(copy.getStatus())) {
                    bookCopyMapper.updateStatus(copy.getCopyId(), "AVAILABLE");
                    break;
                }
            }
        }

        // 触发预约通知（如果有预约队列）
        List<BookReservation> reservations = bookReservationMapper.getByBookId(record.getBookId());
        if (reservations != null && !reservations.isEmpty()) {
            for (BookReservation reservation : reservations) {
                if ("PENDING".equals(reservation.getStatus())) {
                    // 通知队列头部的用户
                    Users nextUser = accountMapper.getUserById(reservation.getUserId());
                    Book book = bookMapper.selectBookById(record.getBookId());
                    if (nextUser != null && nextUser.getEmail() != null && !nextUser.getEmail().isEmpty()
                            && book != null) {
                        sendReservationNotificationEmail(nextUser, book);
                    }
                    break;
                }
            }
        }

        // 归还记录
        record.setActualReturnDate(today);
        record.setStatus(1); // 已归还
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);

        log.info("图书归还确认: recordId={}, userId={}, bookId={}, totalFine={}",
                recordId, record.getUserId(), record.getBookId(), totalFine);
    }

    /**
     * 发送预约通知邮件
     */
    private void sendReservationNotificationEmail(Users user, Book book) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 预约图书已到");
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                        "您预约的图书《%s》已到，请于3天内取书，逾期预约将自动取消。\n\n" +
                        "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                book.getTitle()));

        try {
            mailSender.send(message);
            log.info("预约通知邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送预约通知邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminRenew(Long recordId, Integer extendDays) {
        extendDays = validateRenewDays(extendDays, DEFAULT_RENEW_DAYS);
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null) {
            throw new BusinessException("借阅记录不存在");
        }
        if (record.getStatus() != 0) {
            throw new BusinessException("仅借阅中记录可续借");
        }
        record.setReturnDate(record.getReturnDate().plusDays(extendDays));
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void userApplyRenew(Long recordId, Integer extendDays) {
        Long userId = UserContextUtil.getCurrentUserId();

        extendDays = validateRenewDays(extendDays, DEFAULT_RENEW_DAYS);

        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null) {
            throw new BusinessException("借阅记录不存在");
        }

        // 安全审计#1: 校验借阅记录归属当前用户，防止越权续借
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException("无权操作此借阅记录");
        }

        // 续借条件检查1：借阅记录状态必须是BORROWED（已借出）
        if (record.getStatus() != 0) {
            throw new BusinessException("仅借阅中的记录可以申请续借");
        }

        // 安全审计#13: 续借次数校验，最多续借2次
        if (record.getRenewCount() != null && record.getRenewCount() >= 2) {
            throw new BusinessException("续借次数已达上限（最多2次）");
        }

        // 续借条件检查3：不能处于逾期状态（逾期无法续借）
        if (record.getReturnDate() != null && LocalDate.now().isAfter(record.getReturnDate())) {
            throw new BusinessException("逾期图书无法续借，请先归还");
        }

        // 续借条件检查4：该图书无预约队列（有人预约则不可续借）
        List<BookReservation> reservations = bookReservationMapper.getByBookId(record.getBookId());
        for (BookReservation reservation : reservations) {
            if ("PENDING".equals(reservation.getStatus()) || "NOTIFIED".equals(reservation.getStatus())) {
                throw new BusinessException("该图书有预约队列，无法续借");
            }
        }

        // 创建续借申请，等待管理员审核
        record.setRenewApplyDays(extendDays);
        record.setRenewApplyStatus(0); // 待审核
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);

        log.info("续借申请已提交: recordId={}, userId={}, extendDays={}", recordId, userId, extendDays);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminApproveRenew(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null || (record.getRenewApplyStatus() == null || record.getRenewApplyStatus() != 0)) {
            throw new BusinessException("续借申请不存在或状态非法");
        }

        // 批准操作：到期日期延长30天，续借次数+1
        Integer extendDays = record.getRenewApplyDays();
        extendDays = validateRenewDays(extendDays, DEFAULT_RENEW_DAYS);
        record.setReturnDate(record.getReturnDate().plusDays(extendDays));
        record.setRenewApplyStatus(1); // 已批准
        record.setRenewApplyDays(null);
        // 安全审计#13: 续借次数+1
        record.setRenewCount(record.getRenewCount() != null ? record.getRenewCount() + 1 : 1);
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);

        // 通知用户续借成功，新的到期日期
        Users user = accountMapper.getUserById(record.getUserId());
        Book book = bookMapper.selectBookById(record.getBookId());
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty() && book != null) {
            sendRenewApprovalEmail(user, book, record.getReturnDate());
        }

        log.info("续借申请已批准: recordId={}, userId={}, newReturnDate={}",
                recordId, record.getUserId(), record.getReturnDate());
    }

    /**
     * 发送续借批准邮件
     */
    private void sendRenewApprovalEmail(Users user, Book book, LocalDate newReturnDate) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 续借申请已批准");
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                        "您的续借申请已通过审核。\n\n" +
                        "图书信息：\n" +
                        "书名：《%s》\n" +
                        "作者：%s\n\n" +
                        "新的到期日期：%s\n\n" +
                        "请按时归还，逾期将产生罚款。\n\n" +
                        "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                book.getTitle(),
                book.getAuthor() != null ? book.getAuthor() : "未知",
                newReturnDate));

        try {
            mailSender.send(message);
            log.info("续借批准邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送续借批准邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminRejectRenew(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null || (record.getRenewApplyStatus() == null || record.getRenewApplyStatus() != 0)) {
            throw new BusinessException("续借申请不存在或状态非法");
        }

        // 拒绝操作：不占用续借次数
        record.setRenewApplyStatus(2); // 已拒绝
        record.setRenewApplyDays(null);
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);

        // 通知用户拒绝原因
        Users user = accountMapper.getUserById(record.getUserId());
        Book book = bookMapper.selectBookById(record.getBookId());
        if (user != null && user.getEmail() != null && !user.getEmail().isEmpty() && book != null) {
            sendRenewRejectionEmail(user, book);
        }

        log.info("续借申请已拒绝: recordId={}, userId={}", recordId, record.getUserId());
    }

    /**
     * 发送续借拒绝邮件
     */
    private void sendRenewRejectionEmail(Users user, Book book) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 续借申请未通过");
        message.setText(String.format(
                "尊敬的%s，\n\n" +
                        "很抱歉，您的续借申请未通过审核。\n\n" +
                        "图书信息：\n" +
                        "书名：《%s》\n" +
                        "作者：%s\n\n" +
                        "如有疑问，请联系管理员。\n\n" +
                        "LibraryMS 系统",
                user.getName() != null ? user.getName() : user.getUsername(),
                book.getTitle(),
                book.getAuthor() != null ? book.getAuthor() : "未知"));

        try {
            mailSender.send(message);
            log.info("续借拒绝邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送续借拒绝邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    @Override
    public void userRequestReturn(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null) {
            throw new BusinessException("借阅记录不存在");
        }
        // 安全审计#3: 添加用户归属校验，防止IDOR越权
        Long currentUserId = UserContextUtil.getCurrentUserId();
        if (!record.getUserId().equals(currentUserId)) {
            throw new BusinessException("无权操作此记录");
        }
        if (record.getStatus() != 0) {
            throw new BusinessException("记录状态不可申请归还");
        }
        record.setUpdateTime(LocalDateTime.now());
        borrowRecordMapper.updateBorrowRecord(record);
    }

    @Override
    public List<BorrowRecord> listUserRecords(Long userId) {
        return borrowRecordMapper.selectBorrowRecordsByUserId(userId);
    }

    @Override
    public List<BorrowRecord> listPendingBorrowApplies() {
        return borrowRecordMapper.selectPendingBorrowApplies();
    }

    @Override
    public List<BorrowRecord> listPendingRenewApplies() {
        return borrowRecordMapper.selectPendingRenewApplies();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adminComputeFine(Long recordId, double ratePerDay) {
        // 仅计算预览，不创建罚款记录
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null) {
            throw new BusinessException("借阅记录不存在");
        }

        LocalDate today = LocalDate.now();
        java.math.BigDecimal fineAmount = java.math.BigDecimal.ZERO;
        long overdueDays = 0;

        if (record.getReturnDate() != null && today.isAfter(record.getReturnDate()) && record.getStatus() == 0) {
            overdueDays = today.toEpochDay() - record.getReturnDate().toEpochDay();
            fineAmount = java.math.BigDecimal.valueOf(ratePerDay)
                    .multiply(java.math.BigDecimal.valueOf(overdueDays));
        }

        // 返回计算结果（这里简化处理，实际应该返回计算结果对象）
        log.info("计算逾期罚款预览: recordId={}, borrowDate={}, returnDate={}, today={}, overdueDays={}, fineAmount={}",
                recordId, record.getBorrowDate(), record.getReturnDate(), today, overdueDays, fineAmount);

        // 注意：这里不更新记录，仅计算预览
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int adminComputeOverdueFines(double ratePerDay) {
        List<BorrowRecord> overdueCandidates = borrowRecordMapper.getOverdueRecords();
        int count = 0;
        for (BorrowRecord record : overdueCandidates) {
            long overdueDays = LocalDate.now().toEpochDay() - record.getReturnDate().toEpochDay();
            java.math.BigDecimal fine = java.math.BigDecimal.valueOf(ratePerDay)
                    .multiply(java.math.BigDecimal.valueOf(overdueDays));
            record.setFineAmount(fine);
            record.setStatus(2);
            record.setUpdateTime(LocalDateTime.now());
            borrowRecordMapper.updateBorrowRecord(record);
            count++;
        }
        return count;
    }

    @Override
    public List<BorrowRecord> listUserFines(Long userId) {
        List<BorrowRecord> all = borrowRecordMapper.selectBorrowRecordsByUserId(userId);
        java.util.ArrayList<BorrowRecord> fined = new java.util.ArrayList<>();
        for (BorrowRecord r : all) {
            if (r.getFineAmount() != null) {
                fined.add(r);
            }
        }
        return fined;
    }

    @Override
    public boolean hasUnpaidFines(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        Users user = accountMapper.findByUsername(username);
        if (user == null) {
            return false;
        }
        return fineService.hasUnpaidFines(user.getUserId());
    }

    @Override
    public void adminConfirmReturnWithDamage(Long recordId, Boolean damage, String damageDescription,
            java.math.BigDecimal damageFine) {
        adminConfirmReturn(recordId, damage, damageDescription, damageFine);
    }

    @Override
    public java.util.Map<String, Object> listPendingApplies(String type, Integer page, Integer size) {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        if ("RENEW".equals(type)) {
            result.put("borrowApplies", java.util.Collections.emptyList());
            result.put("renewApplies", listPendingRenewApplies());
        } else if ("BORROW".equals(type)) {
            result.put("borrowApplies", listPendingBorrowApplies());
            result.put("renewApplies", java.util.Collections.emptyList());
        } else {
            result.put("borrowApplies", listPendingBorrowApplies());
            result.put("renewApplies", listPendingRenewApplies());
        }
        return result;
    }

    @Override
    public java.util.Map<String, Object> computeFinePreview(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectBorrowRecordById(recordId);
        if (record == null) {
            throw new BusinessException("借阅记录不存在");
        }

        LocalDate today = LocalDate.now();
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("borrowDate", record.getBorrowDate());
        result.put("returnDate", record.getReturnDate());
        result.put("currentDate", today);

        long overdueDays = 0;
        java.math.BigDecimal fineAmount = java.math.BigDecimal.ZERO;

        if (record.getReturnDate() != null && today.isAfter(record.getReturnDate()) && record.getStatus() == 0) {
            overdueDays = today.toEpochDay() - record.getReturnDate().toEpochDay();
            fineAmount = java.math.BigDecimal.valueOf(1.0) // 每天1元
                    .multiply(java.math.BigDecimal.valueOf(overdueDays));
        }

        result.put("overdueDays", overdueDays);
        result.put("fineAmount", fineAmount);
        result.put("hasFineRecord",
                record.getFineAmount() != null && record.getFineAmount().compareTo(java.math.BigDecimal.ZERO) > 0);

        return result;
    }

    private int validateBorrowDays(Integer days, int defaultValue) {
        int finalDays = (days == null || days <= 0) ? defaultValue : days;
        if (finalDays < MIN_BORROW_DAYS || finalDays > MAX_BORROW_DAYS) {
            throw new BusinessException("借阅天数必须在1到180天之间");
        }
        return finalDays;
    }

    private int validateRenewDays(Integer days, int defaultValue) {
        int finalDays = (days == null || days <= 0) ? defaultValue : days;
        if (finalDays < MIN_RENEW_DAYS || finalDays > MAX_RENEW_DAYS) {
            throw new BusinessException("续借天数必须在1到60天之间");
        }
        return finalDays;
    }

    private boolean isEmailVerified(Users user) {
        return user != null && user.getEmailVerified() != null && user.getEmailVerified() == 1;
    }
}
