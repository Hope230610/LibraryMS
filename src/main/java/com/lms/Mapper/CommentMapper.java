package com.lms.Mapper;

import com.lms.Model.Entity.Comment;
import com.lms.Model.Dto.AdminCommentDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CommentMapper {
    int insert(Comment comment);

    int deleteById(@Param("commentId") Long commentId);

    Comment selectById(@Param("commentId") Long commentId);

    List<Comment> selectByBookId(@Param("bookId") Long bookId);

    List<Comment> selectByUserId(@Param("userId") Long userId);

    List<Comment> selectAll();

    int countByUserIdAndBookId(@Param("userId") Long userId, @Param("bookId") Long bookId);

    int updateStatus(@Param("commentId") Long commentId, @Param("status") String status);

    int addLikeCount(@Param("commentId") Long commentId, @Param("delta") int delta);

    int insertLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

    int deleteLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

    int countLike(@Param("commentId") Long commentId, @Param("userId") Long userId);

    int insertReport(@Param("commentId") Long commentId, @Param("reporterId") Long reporterId, @Param("reason") String reason);

    List<AdminCommentDTO> selectAdminComments(@Param("status") String status);

    int countAdminComments(@Param("status") String status);
}
