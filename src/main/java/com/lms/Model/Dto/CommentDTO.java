package com.lms.Model.Dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 安全审计#11: 评论请求DTO，替代Map接收输入
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CommentDTO {

    @NotBlank(message = "评论内容不能为空")
    @Size(max = 100, message = "评论内容不能超过100字")
    private String content;

    @Min(value = 1, message = "评分最小为1")
    @Max(value = 5, message = "评分最大为5")
    private Integer rating;
}
