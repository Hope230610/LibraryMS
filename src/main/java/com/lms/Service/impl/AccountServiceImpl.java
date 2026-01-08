package com.lms.Service.impl;

import com.lms.Config.SecurityConfig;
import com.lms.Constant.JwtClaimsConstant;
import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Dto.AccountDTO;

import com.lms.Model.Entity.Users;
import com.lms.Service.AccountService;

import com.lms.Utils.JwtUtil;
import com.lms.Utils.RedisKeyUtil;
import com.lms.properties.JwtProperties;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {

    @Resource
    private JwtProperties jwtProperties;

    @Resource
    private PasswordEncoder passwordEncoder;

    @Resource
    private AccountMapper accountMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    // 登录
    @Override
    public Map<String, Object> login(AccountDTO loginDto) {

        // 查询用户
        Users user = accountMapper.findByUsername(loginDto.getUsername());
        if (user == null) {
            throw new BusinessException("用户/密码有误");
        }

        // 校验密码
        if (!passwordEncoder.matches(
                loginDto.getPassword(), user.getPassword())) {
            throw new BusinessException("用户/密码有误");
        }

        // 构建 JWT Claims
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getUserId());
        claims.put(JwtClaimsConstant.USERNAME, user.getUsername());
        claims.put(JwtClaimsConstant.ROLE, user.getRole());

        // 生成 JWT
        String token = JwtUtil.getToken(
                claims,
                jwtProperties.getUserSecretKey(),
                jwtProperties.getUserTtl());

        // token 存 Redis
        String redisKey = RedisKeyUtil.loginTokenKey((long) user.getUserId());
        redisTemplate.opsForValue().set(
                redisKey,
                token,
                jwtProperties.getUserTtl(),
                TimeUnit.MILLISECONDS);

        // 返回给前端的数据
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("role", user.getRole());

        return result;
    }

    // 注册
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(AccountDTO request) {
        // 校验用户名是否存在
        log.info("register:{}", request);
        if (accountMapper.existsByUsername(request.getUsername())) {
            throw new BusinessException("用户名已存在");
        }
    
        // 密码加密
        String encodedPassword = passwordEncoder.encode(request.getPassword());
    
        // 构建用户
        Users user = new Users();
        user.setUsername(request.getUsername());
        user.setPassword(encodedPassword);
        user.setRole("USER");
        user.setName(request.getUsername()); 
        user.setPhone("");
        user.setEmail("");
        user.setStatus(0);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
    
        // 入库
        accountMapper.insertUser(user);
    }

    // 根据用户名查询用户
    @Override
    public Users findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return accountMapper.findByUsername(username);
    }

    // 退出登录
    @Override
    public void logout(HttpServletRequest request) {

        // 从请求头中获取 token
        String token = getTokenFromRequest(request);
        if (token == null) {
            throw new BusinessException("未登录或 token 缺失");
        }

        // 解析 token，获取 userId
        Long userId;
        try {
            Map<String, Object> claims = JwtUtil.parseToken(jwtProperties.getUserSecretKey(), token);
            Object userIdObj = claims.get(JwtClaimsConstant.USER_ID);

            if (userIdObj instanceof Integer) {
                userId = ((Integer) userIdObj).longValue();
            } else if (userIdObj instanceof Long) {
                userId = (Long) userIdObj;
            } else {
                throw new BusinessException("Token数据异常");
            }
        } catch (Exception e) {
            throw new BusinessException("token无效");
        }

        // 删除 Redis 中的 token
        String redisKey = RedisKeyUtil.loginTokenKey(userId);
        redisTemplate.delete(redisKey);
    }

    private String getTokenFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer")) {
            return null;
        }
        return authHeader.substring(7);
    }

}