package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Dto.CommentDTO;
import com.lms.Service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/comments")
@RequiredArgsConstructor
@Tag(name = "评论模块", description = "评论相关接口")
public class CommentController {

    @Resource
    private CommentService commentService;

    @PostMapping("/addComment/{bookId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "添加评论")
    public Result<?> addComment(
            @PathVariable Long bookId,
            @Valid @RequestBody CommentDTO commentDTO) {
        // 安全审计#11: 使用结构化DTO + @Valid替代Map接收
        commentService.addComment(bookId, commentDTO.getContent(), commentDTO.getRating());
        return Result.success("评论添加成功");
    }

    @DeleteMapping("/deleteComment/{commentId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "删除评论")
    public Result<?> deleteComment(@PathVariable Long commentId) {
        commentService.deleteComment(commentId);
        return Result.success("评论删除成功");
    }

    @GetMapping("/getCommentsByBook/{bookId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查看图书评论列表")
    public Result<?> getCommentsByBook(
            @PathVariable Long bookId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        // 安全审计#3: 分页参数上限
        if (size > 100) size = 100;
        return Result.success(commentService.getCommentsByBook(bookId, page, size));
    }

    @GetMapping("/getMyComments")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "查看我的评论列表")
    public Result<?> getMyComments(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        // 安全审计#3: 分页参数上限
        if (size > 100) size = 100;
        return Result.success(commentService.getMyComments(page, size));
    }

    @PostMapping("/likeComment/{commentId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "评论点赞/取消点赞")
    public Result<?> likeComment(@PathVariable Long commentId) {
        commentService.likeComment(commentId);
        return Result.success("操作成功");
    }

    @PostMapping("/reportComment/{commentId}")
    @PreAuthorize("hasAnyRole('" + PermissionConstants.USER + "', '" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "评论举报")
    public Result<?> reportComment(
            @PathVariable Long commentId,
            @RequestBody java.util.Map<String, String> request) {
        String reason = request.get("reason");
        commentService.reportComment(commentId, reason);
        return Result.success("举报已提交");
    }

    @PostMapping("/adminReviewComment/{commentId}")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员审核评论")
    public Result<?> adminReviewComment(
            @PathVariable Long commentId,
            @RequestBody java.util.Map<String, String> request) {
        String action = request.get("action"); // PASS, REJECT
        commentService.adminReviewComment(commentId, action);
        return Result.success("审核完成");
    }

    @GetMapping("/adminGetComments")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    @Operation(summary = "管理员获取评论列表（含待审核）")
    public Result<?> adminGetComments(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String status) {
        // 安全审计#3: 分页参数上限
        if (size > 100) size = 100;
        return Result.success(commentService.adminGetComments(page, size, status));
    }
}
