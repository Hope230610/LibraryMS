package com.lms.Model.Entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 图书收藏实体类
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BookCollection {
    private Long id;
    private Long userId;
    private Long bookId;
    private LocalDateTime createTime;
}
