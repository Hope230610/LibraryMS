package com.lms.Model.Dto;

import lombok.Data;

@Data
public class ResetPasswordDTO {
    private String oldPassword;
    private String newPassword;
    private String token;
    private String email;
}
