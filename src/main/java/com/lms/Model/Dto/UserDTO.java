package com.lms.Model.Dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// 用户信息实体类
@AllArgsConstructor
@NoArgsConstructor
@Data
public class UserDTO {
        private String username;
        private String role;
        private String name;
        private String phone;
        private String email;
        private int status;
}
