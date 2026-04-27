package com.lms.Model.Entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

// 图书分类实体类
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Category implements Serializable {

    private Long categoryId;

    private String categoryName;

    private Long parentId;  // 父分类ID，null表示一级分类

    private Integer level;  // 分类层级（1, 2, 3...）

    private String path;  // 分类路径，格式：1/10/100

    private List<Category> children;  // 子分类列表（用于树形结构）

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
