package com.lms.Service;

import com.lms.Model.Dto.LoginDTO;
import com.lms.Model.Dto.RegisterDTO;
import com.lms.Model.Entity.Users;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface AccountService {

    // ==================== 账号管理 ====================
    // 用户登录  loginDto 登录信息DTO  return 登录结果（包含token等）
    Map<String, Object> login(LoginDTO loginDto);

    // 用户注册  request 注册信息DTO
    void register(RegisterDTO request);

    // 根据用户名查询用户信息  username 用户名  return 用户实体
    Users findByUsername(String username);

    // 用户注销登录  request HTTP请求对象
    void logout(HttpServletRequest request);

    // 验证邮箱
    void verifyEmail(String token);

    // 忘记密码（发送邮件）
    void forgotPassword(String email);

    // 重置密码（验证并重置）
    void resetPasswordVerify(String token, String newPassword);

    // 重置密码（旧密码换新版）
    void resetPassword(Long userId, String oldPassword, String newPassword);

    // 管理员获取用户列表
    com.lms.Common.PageResult getUserList(int page, int size, Integer status, String keyword);
}
