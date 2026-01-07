package com.lms.Model.Entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;
import java.time.LocalDateTime;

// 用户表

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Users implements Serializable {

    private Long userId;

    private String username;

    @JsonIgnore
    private String password;

    private String role;

    private String name;

    private String phone;

    private String email;

    private int status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
    private LocalDateTime updateTime;
}
