package com.lms.Service;

import com.lms.Common.PageResult;
import com.lms.Model.Entity.Comment;

import java.util.List;

public interface CommentService {
    // 添加评论
    void addComment(Long bookId, String content, Integer rating);

    // 删除评论
    void deleteComment(Long commentId);

    // 查看图书评论列表
    PageResult getCommentsByBook(Long bookId, Integer page, Integer size);

    // 查看我的评论列表
    PageResult getMyComments(Integer page, Integer size);

    // 评论点赞/取消点赞
    void likeComment(Long commentId);

    // 评论举报
    void reportComment(Long commentId, String reason);

    // 管理员审核评论
    void adminReviewComment(Long commentId, String action);

    // 管理员获取评论列表（含待审核）
    PageResult adminGetComments(Integer page, Integer size, String status);
}
