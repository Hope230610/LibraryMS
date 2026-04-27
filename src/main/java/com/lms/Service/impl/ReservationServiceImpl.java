package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookCopyMapper;
import com.lms.Mapper.BookMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Model.Dto.BookReservationDTO;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BookCopy;
import com.lms.Model.Entity.BookReservation;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Users;
import com.lms.Service.FineService;
import com.lms.Service.ReservationService;
import com.lms.Utils.RedisKeyUtil;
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
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ReservationServiceImpl implements ReservationService {

    @Resource
    private BookReservationMapper bookReservationMapper;

    @Resource
    private BookMapper bookMapper;

    @Resource
    private AccountMapper accountMapper;

    @Resource
    private BookCopyMapper bookCopyMapper;

    @Resource
    private BorrowRecordMapper borrowRecordMapper;

    @Resource
    private FineService fineService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailFrom;

    @Override
    @Transactional
    public void reserveBook(Long bookId) {
        Long userId = UserContextUtil.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }

        // 预约条件检查1：用户状态正常（FROZEN和DELETED不可预约）
        Users user = accountMapper.getUserById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (user.getStatus() == 1) {
            throw new BusinessException("账户已冻结，无法预约");
        }
        if (user.getStatus() == 2) {
            throw new BusinessException("账户已注销，无法预约");
        }

        // 预约条件检查2：邮箱已验证（未验证不可预约）
        boolean emailVerified = user.getEmailVerified() != null && user.getEmailVerified() == 1;
        if (!emailVerified) {
            throw new BusinessException("邮箱未验证，无法预约");
        }

        // 预约条件检查3：当前借阅+预约数量是否≥10本（超额拒绝）
        List<BorrowRecord> currentBorrows = borrowRecordMapper.selectBorrowRecordsByUserId(userId);
        int currentBorrowCount = 0;
        for (BorrowRecord r : currentBorrows) {
            if (r.getStatus() == 0 || (r.getApplyStatus() != null && r.getApplyStatus() == 0)) {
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
            throw new BusinessException("当前借阅和预约数量已达上限（10本），无法继续预约");
        }

        // 预约条件检查4：是否有未缴纳的罚款（有罚款不可预约）
        if (fineService.hasUnpaidFines(userId)) {
            throw new BusinessException("您存在未缴纳的罚款，无法预约");
        }

        Book book = bookMapper.selectBookById(bookId);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }

        // 分布式锁机制：使用Redis分布式锁保护预约操作的原子性（参照BorrowServiceImpl模式）
        String lockKey = "reservation:book:" + bookId;
        String lockValue = UUID.randomUUID().toString();
        Boolean lockAcquired = redisTemplate.opsForValue().setIfAbsent(lockKey, lockValue, 30, TimeUnit.SECONDS);
        if (Boolean.FALSE.equals(lockAcquired)) {
            throw new BusinessException("该图书预约操作正在处理中，请稍后再试");
        }

        try {
            // 预约条件检查5：图书副本状态是否为BORROWED（已借出）
            List<BookCopy> copies = bookCopyMapper.selectByBookId(bookId);
            boolean hasBorrowedCopy = false;
            for (BookCopy copy : copies) {
                if ("BORROWED".equals(copy.getStatus())) {
                    hasBorrowedCopy = true;
                    break;
                }
            }
            if (!hasBorrowedCopy) {
                throw new BusinessException("该图书有可用副本，无需预约");
            }

            // 检查是否已预约过同一本书
            List<BookReservation> existingReservations = bookReservationMapper.getByUserId(userId);
            for (BookReservation existing : existingReservations) {
                if (existing.getBookId().equals(bookId) &&
                    ("PENDING".equals(existing.getStatus()) || "NOTIFIED".equals(existing.getStatus()))) {
                    throw new BusinessException("您已预约过该图书");
                }
            }

            // 预约操作：创建预约记录，状态为PENDING（待处理）
            BookReservation reservation = new BookReservation();
            reservation.setBookReservationId(null);
            reservation.setBookId(bookId);
            reservation.setUserId(userId);
            reservation.setReservationDate(new Date());
            reservation.setStatus("PENDING");
            bookReservationMapper.insertBookReservation(reservation);

            // 加入预约队列，队列长度+1
            String queueKey = RedisKeyUtil.reservationQueueKey(bookId);
            redisTemplate.opsForList().rightPush(queueKey, userId.toString());
            long queueLength = redisTemplate.opsForList().size(queueKey);

            // 通知用户：预约成功，当前排第X位
            log.info("预约成功: userId={}, bookId={}, queuePosition={}", userId, bookId, queueLength);
        } finally {
            // 释放锁：使用Lua脚本确保原子性，避免竞态条件（与BorrowServiceImpl一致）
            // Lua脚本：只有当锁的值匹配时才删除锁
            String luaScript = "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "    return redis.call('del', KEYS[1]) " +
                    "else " +
                    "    return 0 " +
                    "end";
            org.springframework.data.redis.core.script.DefaultRedisScript<Long> script = new org.springframework.data.redis.core.script.DefaultRedisScript<>();
            script.setScriptText(luaScript);
            script.setResultType(Long.class);
            redisTemplate.execute(script, Collections.singletonList(lockKey), lockValue);
        }
    }

    /**
     * 获取预约队列位置
     */
    public long getQueuePosition(Long bookId, Long userId) {
        String queueKey = RedisKeyUtil.reservationQueueKey(bookId);
        List<Object> queue = redisTemplate.opsForList().range(queueKey, 0, -1);
        if (queue == null) {
            return 0;
        }
        for (int i = 0; i < queue.size(); i++) {
            if (userId.toString().equals(queue.get(i).toString())) {
                return i + 1;
            }
        }
        return 0;
    }

    @Override
    @Transactional
    public void cancelReservation(Long reservationId) {
        Long userId = UserContextUtil.getCurrentUserId();
        BookReservation reservation = bookReservationMapper.getReservationById(reservationId);

        if (reservation == null) {
            throw new BusinessException("预约记录不存在");
        }
        if (!reservation.getUserId().equals(userId)) {
            throw new BusinessException("您没有权限取消此预约");
        }

        reservation.setStatus("CANCELLED");
        bookReservationMapper.update(reservation);

        // 同步移除 Redis 队列中的用户
        String queueKey = RedisKeyUtil.reservationQueueKey(reservation.getBookId());
        redisTemplate.opsForList().remove(queueKey, 1, reservation.getUserId().toString());
    }

    @Override
    public List<BookReservationDTO> getMyReservations() {
        Long userId = UserContextUtil.getCurrentUserId();
        List<BookReservation> reservations = bookReservationMapper.getByUserId(userId);
        return reservations.stream().map(this::convertToDto).collect(Collectors.toList());
    }

    private BookReservationDTO convertToDto(BookReservation reservation) {
        BookReservationDTO dto = new BookReservationDTO();
        dto.setReservationId(reservation.getBookReservationId());
        dto.setBookId(reservation.getBookId());
        dto.setReservationDate(reservation.getReservationDate());
        dto.setStatus(reservation.getStatus());

        Book book = bookMapper.selectBookById(reservation.getBookId());
        if (book != null) {
            dto.setBookName(book.getTitle());
        }

        Users user = accountMapper.getUserById(reservation.getUserId());
        if (user != null) {
            dto.setUsername(user.getUsername());
        }

        return dto;
    }

    @Override
    public List<BookReservationDTO> adminQueue(Long bookId) {
        // 查看指定图书的预约队列
        // 队列中的用户按预约时间升序排列
        List<BookReservation> reservations = bookReservationMapper.getByBookId(bookId);
        return reservations.stream()
                .filter(r -> "PENDING".equals(r.getStatus()) || "NOTIFIED".equals(r.getStatus()))
                .sorted((a, b) -> a.getReservationDate().compareTo(b.getReservationDate()))
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void autoNotify(Long bookId) {
        // 定时任务触发，每天检查一次
        // 检查条件：图书副本状态为AVAILABLE（可借），预约队列不为空
        List<BookCopy> copies = bookCopyMapper.selectByBookId(bookId);
        boolean hasAvailable = false;
        for (BookCopy copy : copies) {
            if ("AVAILABLE".equals(copy.getStatus())) {
                hasAvailable = true;
                break;
            }
        }

        if (!hasAvailable) {
            return;
        }

        // 通知队列头部的用户
        String queueKey = RedisKeyUtil.reservationQueueKey(bookId);
        Object firstUserId = redisTemplate.opsForList().leftPop(queueKey);
        if (firstUserId != null) {
            Long userId = Long.parseLong(firstUserId.toString());
            Users user = accountMapper.getUserById(userId);
            Book book = bookMapper.selectBookById(bookId);
            if (user != null && user.getEmail() != null && !user.getEmail().isEmpty() && book != null) {
                sendReservationNotificationEmail(user, book);
                // 通知后，预约记录状态改为NOTIFIED（已通知）
                List<BookReservation> reservations = bookReservationMapper.getByUserId(userId);
                for (BookReservation reservation : reservations) {
                    if (reservation.getBookId().equals(bookId) && "PENDING".equals(reservation.getStatus())) {
                        reservation.setStatus("NOTIFIED");
                        bookReservationMapper.update(reservation);
                        break;
                    }
                }
            }
        }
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
                book.getTitle()
        ));

        try {
            mailSender.send(message);
            log.info("预约通知邮件已发送: userId={}, email={}", user.getUserId(), user.getEmail());
        } catch (Exception e) {
            log.error("发送预约通知邮件失败: userId={}, email={}", user.getUserId(), user.getEmail(), e);
        }
    }

    @Override
    @Transactional
    public void adminComplete(Long recordId) {
        // 用户取书后，管理员调用此接口
        BookReservation reservation = bookReservationMapper.getReservationById(recordId);
        if (reservation == null) {
            throw new BusinessException("预约记录不存在");
        }

        // 更新预约记录状态为COMPLETED（已完成）
        reservation.setStatus("COMPLETED");
        bookReservationMapper.update(reservation);

        // 预约队列长度-1
        String queueKey = RedisKeyUtil.reservationQueueKey(reservation.getBookId());
        redisTemplate.opsForList().remove(queueKey, 1, reservation.getUserId().toString());

        // ???????????????
        java.time.LocalDate today = java.time.LocalDate.now();
        List<BookCopy> copies = bookCopyMapper.selectByBookId(reservation.getBookId());
        BookCopy availableCopy = null;
        for (BookCopy copy : copies) {
            if ("AVAILABLE".equals(copy.getStatus())) {
                availableCopy = copy;
                break;
            }
        }
        if (availableCopy == null) {
            throw new BusinessException("?????");
        }

        com.lms.Model.Entity.BorrowRecord record = com.lms.Model.Entity.BorrowRecord.builder()
                .userId(reservation.getUserId())
                .bookId(reservation.getBookId())
                .copyId(availableCopy.getCopyId())
                .borrowDate(today)
                .returnDate(today.plusDays(90)) // ????
                .status(0) // ???
                .applyStatus(1) // ???
                .createTime(java.time.LocalDateTime.now())
                .updateTime(java.time.LocalDateTime.now())
                .build();
        borrowRecordMapper.insertBorrowRecord(record);

        // ??????? BORROWED
        bookCopyMapper.updateStatus(availableCopy.getCopyId(), "BORROWED");

        autoNotify(reservation.getBookId());

        log.info("??????: recordId={}, userId={}, bookId={}", recordId, reservation.getUserId(), reservation.getBookId());
    }
}
