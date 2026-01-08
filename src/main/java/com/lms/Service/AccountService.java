package com.lms.Service;

import com.lms.Model.Dto.AccountDTO;
import com.lms.Model.Entity.Users;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface AccountService {

    // ==================== 账号管理 ====================
    // 用户登录  loginDto 登录信息DTO  return 登录结果（包含token等）
    Map<String, Object> login(AccountDTO loginDto);

    // 用户注册  request 注册信息DTO
    void register(AccountDTO request);

    // 根据用户名查询用户信息  username 用户名  return 用户实体
    Users findByUsername(String username);

    // 用户注销登录  request HTTP请求对象
    void logout(HttpServletRequest request);

}
