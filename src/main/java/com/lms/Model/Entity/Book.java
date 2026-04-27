package com.lms.Model.Entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

// 图书类
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Book implements Serializable {

    private Long bookId;

    private String title;

    private String author;

    private String isbn;

    private Long categoryId;

    private String categoryName;

    private String publisher;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate publicationDate;

    private Integer stock;

    private String description;

    private int quantity;

    private String cover;

    private Integer totalCopies;

    private Integer availableCopies;

    private Integer borrowedCopies;

    private Integer reservationQueueLength;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    // 安全审计#13: 软删除标记，0=正常，1=已删除
    private Integer deleted;
}
