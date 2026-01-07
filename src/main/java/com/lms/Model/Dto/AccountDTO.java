package com.lms.Model.Dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


// 账号实体类
@AllArgsConstructor
@NoArgsConstructor
@Data
public class AccountDTO {

    private String username;
    private String password;
}
