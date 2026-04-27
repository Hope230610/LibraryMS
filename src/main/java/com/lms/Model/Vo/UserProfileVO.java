package com.lms.Model.Vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * M4: 用户个人信息 VO，过滤敏感字段（密码、内部状态等）
 */
@Data
@Builder
public class UserProfileVO {
    private Long userId;
    private String username;
    private String role;
    private String name;
    private String phone;
    private String email;
    private Boolean emailVerified;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private LocalDateTime createTime;
}
