package com.lms.Service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.lms.Common.PageResult;
import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.MessageMapper;
import com.lms.Model.Entity.Message;
import com.lms.Model.Entity.Users;
import com.lms.Service.MessageService;
import com.lms.Utils.UserContextUtil;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class MessageServiceImpl implements MessageService {

    @Resource
    private MessageMapper messageMapper;

    @Resource
    private AccountMapper accountMapper;

    @Override
    @Transactional
    public void sendSystemMessage(String title, String content, String receiverType, List<Long> receiverIds) {
        if (title == null || title.isBlank()) {
            throw new BusinessException("标题不能为空");
        }
        if (receiverType == null || receiverType.isBlank()) {
            throw new BusinessException("receiverType不能为空");
        }

        Long senderId = getCurrentUserId();
        if (senderId == null) {
            senderId = 0L;
        }

        List<Users> targets;
        if ("ALL".equalsIgnoreCase(receiverType)) {
            targets = accountMapper.selectAll();
        } else if ("ADMIN".equalsIgnoreCase(receiverType)) {
            targets = accountMapper.selectByRole("ADMIN");
        } else if ("USER".equalsIgnoreCase(receiverType)) {
            if (receiverIds == null || receiverIds.isEmpty()) {
                throw new BusinessException("receiverIds不能为空");
            }
            targets = receiverIds.stream()
                    .distinct()
                    .map(id -> accountMapper.getUserById(id))
                    .filter(u -> u != null)
                    .toList();
        } else {
            throw new BusinessException("非法receiverType");
        }

        if (targets == null || targets.isEmpty()) {
            return;
        }

        final Long finalSenderId = senderId;
        LocalDateTime now = LocalDateTime.now();
        List<Message> list = targets.stream()
                .map(u -> Message.builder()
                        .senderId(finalSenderId)
                        .receiverId(u.getUserId())
                        .receiverType(receiverType.toUpperCase())
                        .title(title)
                        .content(content)
                        .status("UNREAD")
                        .createTime(now)
                        .updateTime(now)
                        .build())
                .toList();
        messageMapper.batchInsert(list);
    }

    @Override
    public PageResult getSystemMessages(Integer page, Integer size) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        if (page == null || page < 1)
            page = 1;
        if (size == null || size < 1)
            size = 10;
        if (size > 100)
            size = 100;
        PageHelper.startPage(page, size);
        List<Message> list = messageMapper.selectByReceiverId(userId);
        PageInfo<Message> pageInfo = new PageInfo<>(list);
        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }

    @Override
    @Transactional
    public void markAsRead(Long messageId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        int updated = messageMapper.markAsRead(messageId, userId);
        if (updated <= 0) {
            throw new BusinessException("消息不存在或无权限");
        }
    }

    @Override
    @Transactional
    public void deleteMessage(Long messageId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        int deleted;
        if (isAdmin()) {
            deleted = messageMapper.deleteAnyById(messageId);
        } else {
            deleted = messageMapper.deleteById(messageId, userId);
        }
        if (deleted <= 0) {
            throw new BusinessException("消息不存在或无权限");
        }
    }

    @Override
    public Long getUnreadCount() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        return messageMapper.countUnread(userId);
    }

    private Long getCurrentUserId() {
        return UserContextUtil.getCurrentUserId();
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null)
            return false;
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
