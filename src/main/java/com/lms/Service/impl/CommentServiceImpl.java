package com.lms.Service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.lms.Common.PageResult;
import com.lms.Exception.BusinessException;
import com.lms.Mapper.CommentMapper;
import com.lms.Service.CommentService;
import com.lms.Utils.ThreadLocalUtil;
import com.lms.Model.Dto.AdminCommentDTO;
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
public class CommentServiceImpl implements CommentService {

    @Resource
    private CommentMapper commentMapper;

    @Override
    @Transactional
    public void addComment(Long bookId, String content, Integer rating) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }

        if (bookId == null) {
            throw new BusinessException("图书ID不能为空");
        }
        if (content == null || content.isBlank()) {
            throw new BusinessException("评论内容不能为空");
        }
        if (content.length() > 100) {
            throw new BusinessException("评论内容不能超过100字");
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new BusinessException("评分必须在1-5之间");
        }

        if (commentMapper.countByUserIdAndBookId(userId, bookId) > 0) {
            throw new BusinessException("每本书只能评论一次");
        }

        com.lms.Model.Entity.Comment comment = com.lms.Model.Entity.Comment.builder()
                .userId(userId)
                .bookId(bookId)
                .content(content)
                .rating(rating)
                .likeCount(0)
                .status("APPROVED")
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        commentMapper.insert(comment);
    }

    @Override
    @Transactional
    public void deleteComment(Long commentId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        com.lms.Model.Entity.Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        if (!userId.equals(comment.getUserId()) && !isAdmin()) {
            throw new BusinessException("无权限删除该评论");
        }
        commentMapper.deleteById(commentId);
    }

    @Override
    public PageResult getCommentsByBook(Long bookId, Integer page, Integer size) {
        if (page == null || page < 1)
            page = 1;
        if (size == null || size < 1)
            size = 10;
        // 安全审计#3: 分页size上限
        if (size > 100)
            size = 100;
        PageHelper.startPage(page, size);
        java.util.List<com.lms.Model.Entity.Comment> list = commentMapper.selectByBookId(bookId);
        PageInfo<com.lms.Model.Entity.Comment> pageInfo = new PageInfo<>(list);
        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }

    @Override
    public PageResult getMyComments(Integer page, Integer size) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        if (page == null || page < 1)
            page = 1;
        if (size == null || size < 1)
            size = 10;
        // 安全审计#3: 分页size上限
        if (size > 100)
            size = 100;
        PageHelper.startPage(page, size);
        java.util.List<com.lms.Model.Entity.Comment> list = commentMapper.selectByUserId(userId);
        PageInfo<com.lms.Model.Entity.Comment> pageInfo = new PageInfo<>(list);
        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }

    @Override
    @Transactional
    public void likeComment(Long commentId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        com.lms.Model.Entity.Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        if (userId.equals(comment.getUserId())) {
            throw new BusinessException("不能点赞自己的评论");
        }

        int liked = commentMapper.countLike(commentId, userId);
        if (liked > 0) {
            commentMapper.deleteLike(commentId, userId);
            commentMapper.addLikeCount(commentId, -1);
        } else {
            commentMapper.insertLike(commentId, userId);
            commentMapper.addLikeCount(commentId, 1);
        }
    }

    @Override
    @Transactional
    public void reportComment(Long commentId, String reason) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BusinessException("用户未登录");
        }
        com.lms.Model.Entity.Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        String realReason = (reason == null || reason.isBlank()) ? "举报" : reason;
        commentMapper.insertReport(commentId, userId, realReason);
    }

    @Override
    @Transactional
    public void adminReviewComment(Long commentId, String action) {
        if (commentMapper.selectById(commentId) == null) {
            throw new BusinessException("评论不存在");
        }
        if ("PASS".equalsIgnoreCase(action)) {
            commentMapper.updateStatus(commentId, "APPROVED");
            return;
        }
        if ("REJECT".equalsIgnoreCase(action)) {
            commentMapper.updateStatus(commentId, "REJECTED");
            return;
        }
        throw new BusinessException("非法操作");
    }

    private Long getCurrentUserId() {
        Long userId = ThreadLocalUtil.get();
        if (userId != null)
            return userId;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null)
            return null;
        Object principal = auth.getPrincipal();
        if (principal instanceof Long)
            return (Long) principal;
        if (principal instanceof Integer)
            return ((Integer) principal).longValue();
        return null;
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null)
            return false;
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @Override
    public PageResult adminGetComments(Integer page, Integer size, String status) {
        if (page == null || page < 1)
            page = 1;
        if (size == null || size < 1)
            size = 10;
        // 安全审计#3: 分页size上限
        if (size > 100)
            size = 100;

        // 转换状态参数，保持与前端一致
        String dbStatus = null;
        if (status != null && !status.isBlank()) {
            switch (status.toUpperCase()) {
                case "NORMAL":
                case "APPROVED":
                    dbStatus = "APPROVED";
                    break;
                case "PENDING":
                    dbStatus = "PENDING";
                    break;
                case "BLOCKED":
                case "REJECTED":
                    dbStatus = "REJECTED";
                    break;
                default:
                    dbStatus = status;
            }
        }

        PageHelper.startPage(page, size);
        List<AdminCommentDTO> list = commentMapper.selectAdminComments(dbStatus);
        PageInfo<AdminCommentDTO> pageInfo = new PageInfo<>(list);
        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }
}
