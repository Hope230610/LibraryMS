package com.lms.Service;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.CommentMapper;
import com.lms.Model.Entity.Comment;
import com.lms.Service.impl.CommentServiceImpl;
import com.lms.Utils.ThreadLocalUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * CommentService 全面测试
 * 覆盖：添加评论、获取评论、点赞/取消点赞、举报
 */
@ExtendWith(MockitoExtension.class)
class CommentServiceImplTest {

    @Mock
    private CommentMapper commentMapper;

    @InjectMocks
    private CommentServiceImpl commentService;

    private static final Long TEST_USER_ID = 1L;
    private static final Long TEST_BOOK_ID = 10L;
    private static final Long TEST_COMMENT_ID = 100L;

    @BeforeEach
    void setUp() {
        ThreadLocalUtil.set(TEST_USER_ID);
    }

    @AfterEach
    void tearDown() {
        ThreadLocalUtil.remove();
    }

    // ==================== addComment 测试 ====================

    @Test
    void addComment_success_createsApprovedComment() {
        when(commentMapper.countByUserIdAndBookId(TEST_USER_ID, TEST_BOOK_ID)).thenReturn(0);

        commentService.addComment(TEST_BOOK_ID, "很不错的书！", 5);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentMapper).insert(captor.capture());

        Comment saved = captor.getValue();
        assertEquals(TEST_USER_ID, saved.getUserId());
        assertEquals(TEST_BOOK_ID, saved.getBookId());
        assertEquals("很不错的书！", saved.getContent());
        assertEquals(5, saved.getRating());
        assertEquals("APPROVED", saved.getStatus());
    }

    @Test
    void addComment_emptyContent_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.addComment(TEST_BOOK_ID, "", 4));
        assertEquals("评论内容不能为空", ex.getMessage());
    }

    @Test
    void addComment_contentTooLong_throwsException() {
        String longContent = "a".repeat(101);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.addComment(TEST_BOOK_ID, longContent, 4));
        assertEquals("评论内容不能超过100字", ex.getMessage());
    }

    @Test
    void addComment_ratingOutOfRange_high_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.addComment(TEST_BOOK_ID, "内容", 6));
        assertEquals("评分必须在1-5之间", ex.getMessage());
    }

    @Test
    void addComment_ratingOutOfRange_low_throwsException() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.addComment(TEST_BOOK_ID, "内容", 0));
        assertEquals("评分必须在1-5之间", ex.getMessage());
    }

    @Test
    void addComment_duplicateReview_throwsException() {
        when(commentMapper.countByUserIdAndBookId(TEST_USER_ID, TEST_BOOK_ID)).thenReturn(1);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.addComment(TEST_BOOK_ID, "第二次评论", 5));
        assertEquals("每本书只能评论一次", ex.getMessage());
    }

    // ==================== likeComment 测试 ====================

    @Test
    void likeComment_toggleOn_incrementsLikeCount() {
        Comment comment = Comment.builder()
                .commentId(TEST_COMMENT_ID).userId(2L).bookId(TEST_BOOK_ID)
                .content("Good").likeCount(5).build();

        when(commentMapper.selectById(TEST_COMMENT_ID)).thenReturn(comment);
        when(commentMapper.countLike(TEST_COMMENT_ID, TEST_USER_ID)).thenReturn(0); // 未点赞

        commentService.likeComment(TEST_COMMENT_ID);

        verify(commentMapper).insertLike(TEST_COMMENT_ID, TEST_USER_ID);
        verify(commentMapper).addLikeCount(TEST_COMMENT_ID, 1);
    }

    @Test
    void likeComment_toggleOff_decrementsLikeCount() {
        Comment comment = Comment.builder()
                .commentId(TEST_COMMENT_ID).userId(2L).bookId(TEST_BOOK_ID)
                .content("Good").likeCount(5).build();

        when(commentMapper.selectById(TEST_COMMENT_ID)).thenReturn(comment);
        when(commentMapper.countLike(TEST_COMMENT_ID, TEST_USER_ID)).thenReturn(1); // 已点赞

        commentService.likeComment(TEST_COMMENT_ID);

        verify(commentMapper).deleteLike(TEST_COMMENT_ID, TEST_USER_ID);
        verify(commentMapper).addLikeCount(TEST_COMMENT_ID, -1);
    }

    @Test
    void likeComment_selfLike_throwsException() {
        Comment comment = Comment.builder()
                .commentId(TEST_COMMENT_ID).userId(TEST_USER_ID) // 自己评论
                .build();

        when(commentMapper.selectById(TEST_COMMENT_ID)).thenReturn(comment);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.likeComment(TEST_COMMENT_ID));
        assertEquals("不能点赞自己的评论", ex.getMessage());
    }

    @Test
    void likeComment_notExists_throwsException() {
        when(commentMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.likeComment(999L));
        assertEquals("评论不存在", ex.getMessage());
    }

    // ==================== reportComment 测试 ====================

    @Test
    void reportComment_withReason_savesReport() {
        Comment comment = Comment.builder()
                .commentId(TEST_COMMENT_ID).userId(2L).build();

        when(commentMapper.selectById(TEST_COMMENT_ID)).thenReturn(comment);

        commentService.reportComment(TEST_COMMENT_ID, "垃圾内容");

        verify(commentMapper).insertReport(TEST_COMMENT_ID, TEST_USER_ID, "垃圾内容");
    }

    @Test
    void reportComment_nullReason_defaultsTo举报() {
        Comment comment = Comment.builder()
                .commentId(TEST_COMMENT_ID).userId(2L).build();

        when(commentMapper.selectById(TEST_COMMENT_ID)).thenReturn(comment);

        commentService.reportComment(TEST_COMMENT_ID, null);

        verify(commentMapper).insertReport(TEST_COMMENT_ID, TEST_USER_ID, "举报");
    }

    @Test
    void reportComment_notExists_throwsException() {
        when(commentMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> commentService.reportComment(999L, "reason"));
        assertEquals("评论不存在", ex.getMessage());
    }
}
