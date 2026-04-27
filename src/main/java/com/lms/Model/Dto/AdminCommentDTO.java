package com.lms.Model.Dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminCommentDTO {
    private Long commentId;
    private Long userId;
    private Long bookId;
    private String bookTitle;
    private String content;
    private Integer rating;
    private Integer likeCount;
    private Integer reportCount;
    private String reportReason;
    private String status;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
