package com.lms.Service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.lms.Common.PageResult;
import com.lms.Constant.JwtClaimsConstant;
import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Dto.LoginDTO;
import com.lms.Model.Dto.RegisterDTO;

import com.lms.Model.Entity.Users;
import com.lms.Service.AccountService;

import com.lms.Utils.JwtUtil;
import com.lms.Utils.RedisKeyUtil;
import com.lms.properties.EmailProperties;
import com.lms.properties.JwtProperties;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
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

    @Resource
    private JavaMailSender mailSender;

    @Resource
    private EmailProperties emailProperties;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    // 登录
    @Override
    public Map<String, Object> login(LoginDTO loginDto) {
        String principal = normalizePrincipal(loginDto.getUsername());
        String principalIdentity = buildPrincipalIdentityKey(principal);

        log.info("用户 {} 尝试登录", principal);

        // principal 支持用户名或邮箱（邮箱大小写不敏感）
        Users user = accountMapper.findByUsernameOrEmail(principal);
        if (user == null) {
            // 无法定位用户时，按 principal 维度实施锁定。
            assertNotLocked(principalIdentity);
            handleLoginFailure(principalIdentity, principal);
            throw new BusinessException("用户/密码有误");
        }

        // 可定位到用户后，按用户身份维度实施锁定。
        String userIdentity = buildUserIdentityKey(user.getUserId());
        assertNotLocked(userIdentity);

        // L1: 使用常量替代魔法数字
        if (user.getStatus() == com.lms.Constant.UserStatus.FROZEN) {
            throw new BusinessException("账户已冻结");
        }
        if (user.getStatus() == com.lms.Constant.UserStatus.DELETED) {
            throw new BusinessException("账户已注销");
        }

        // 校验密码
        if (!passwordEncoder.matches(loginDto.getPassword(), user.getPassword())) {
            handleLoginFailure(userIdentity, principal);
            throw new BusinessException("用户/密码有误");
        }

        // 登录成功，清理 principal + user 两类失败状态
        clearLoginFailure(principalIdentity);
        clearLoginFailure(userIdentity);

        // 构建 JWT Claims
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getUserId());
        claims.put(JwtClaimsConstant.USERNAME, user.getUsername());
        claims.put(JwtClaimsConstant.ROLE, user.getRole());

        // 生成 JWT token，有效期7天
        long ttlMillis = jwtProperties.getUserTtl();
        if (ttlMillis <= 0) {
            ttlMillis = 7L * 24 * 60 * 60 * 1000; // 7天兜底
        }
        String token = JwtUtil.getToken(
                claims,
                jwtProperties.getUserSecretKey(),
                ttlMillis);

        // token 存 Redis
        String redisKey = RedisKeyUtil.loginTokenKey(user.getUserId());
        safeSet(redisKey, token, ttlMillis, TimeUnit.MILLISECONDS);

        // 返回给前端的数据
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("role", user.getRole());
        result.put("userId", user.getUserId());
        result.put("username", user.getUsername());
        result.put("emailVerified", isEmailVerified(user.getUserId()));

        return result;
    }

    /**
     * 处理登录失败，累计失败次数，超过5次锁定30分钟
     */
    private void handleLoginFailure(String identityKey, String principalLabel) {
        String failCountKey = RedisKeyUtil.loginFailCountKey(identityKey);
        // 返回一个ValueOperations对象（用于Redis的String数据类型的操作）
        // 根据failCountKey获取失败次数，默认0
        Object countObj = safeGet(failCountKey);
        int failCount = countObj == null ? 0 : ((Number) countObj).intValue();
        failCount++;
        log.info("账号 {} 登录失败次数: {}", principalLabel, failCount);

        if (failCount >= 5) {
            // 锁定账户30分钟
            String lockKey = RedisKeyUtil.loginLockKey(identityKey);
            safeSet(lockKey, "locked", 30, TimeUnit.MINUTES);
            safeDelete(failCountKey);
            throw new BusinessException("登录失败次数过多，账户已被锁定30分钟");
        } else {
            // 更新失败计数，有效期30分钟（与锁定时间一致）
            safeSet(failCountKey, failCount, 30, TimeUnit.MINUTES);
        }
    }

    private void assertNotLocked(String identityKey) {
        String lockKey = RedisKeyUtil.loginLockKey(identityKey);
        if (safeHasKey(lockKey)) {
            throw new BusinessException("账户已被锁定，请30分钟后再试");
        }
    }

    private void clearLoginFailure(String identityKey) {
        safeDelete(RedisKeyUtil.loginFailCountKey(identityKey));
        safeDelete(RedisKeyUtil.loginLockKey(identityKey));
    }

    private String buildUserIdentityKey(Long userId) {
        return "uid:" + userId;
    }

    private String buildPrincipalIdentityKey(String principal) {
        if (isEmailLike(principal)) {
            return "principal:email:" + normalizeEmail(principal);
        }
        return "principal:username:" + principal;
    }

    private String normalizePrincipal(String value) {
        if (value == null) {
            throw new BusinessException("用户名或邮箱不能为空");
        }
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new BusinessException("用户名或邮箱不能为空");
        }
        return normalized;
    }

    private boolean isEmailLike(String value) {
        return value != null && value.contains("@");
    }

    private String normalizeEmail(String email) {
        if (email == null) return "";
        return email.trim().toLowerCase(Locale.ROOT);
    }

    // 注册
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterDTO request) {
        String username = request.getUsername() == null ? null : request.getUsername().trim();
        String email = normalizeEmail(request.getEmail());
        if (email.isEmpty()) {
            email = null;
        }

        log.info("register request: username={}, hasEmail={}",
                username,
                email != null && !email.isEmpty());

        // 校验用户名是否存在
        if (accountMapper.existsByUsername(username)) {
            throw new BusinessException("用户名已存在");
        }

        // 校验邮箱是否已存在（如果有邮箱）
        if (email != null) {
            Users existingUser = accountMapper.findByEmail(email);
            if (existingUser != null) {
                throw new BusinessException("邮箱已被注册");
            }
        }

        // 安全审计#4: 注册时强制执行密码强度校验
        validatePasswordFormat(request.getPassword());

        // 密码加密（使用BCrypt）
        String encodedPassword = passwordEncoder.encode(request.getPassword());

        // 构建用户
        Users user = new Users();
        user.setUsername(username);
        user.setPassword(encodedPassword);
        user.setRole("USER");
        user.setName(username);
        user.setPhone("");
        user.setEmail(email != null ? email : "");
        // 初始状态为NORMAL(0)
        user.setStatus(0);
        // emailVerified初始为0（存储在Redis中）
        user.setEmailVerified((byte) 0);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());

        // 入库
        accountMapper.insertUser(user);

        // 如果提供了邮箱，发送验证邮件
        if (email != null) {
            sendVerificationEmail(user);
        } else {
            // 没有邮箱的用户视为已验证（不需要验证）
            setEmailVerified(user.getUserId(), (byte) 1);
        }
    }

    /**
     * 发送邮箱验证邮件，使用JWT token
     */
    private void sendVerificationEmail(Users user) {
        // 构建JWT Claims，包含userId和email
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getUserId());
        claims.put("email", user.getEmail());
        claims.put("type", "email_verify");

        // 生成JWT token，有效期24小时
        long ttlMillis = 24L * 60 * 60 * 1000;
        String token = JwtUtil.getToken(
                claims,
                jwtProperties.getUserSecretKey(),
                ttlMillis);

        // 存储token到Redis，用于验证
        String verifyKey = RedisKeyUtil.emailVerifyKey(token);
        redisTemplate.opsForValue().set(verifyKey, user.getUserId().toString(), 24, TimeUnit.HOURS);

        SimpleMailMessage message = new SimpleMailMessage();
        applyMailFrom(message);
        message.setTo(user.getEmail());
        message.setSubject("LibraryMS - 邮箱验证");
        message.setText("请点击链接验证邮箱: " + emailProperties.getVerificationUrl() + "?token=" + token);

        try {
            mailSender.send(message);
            log.info("验证邮件已发送到: {}", user.getEmail());
        } catch (Exception e) {
            log.error("Failed to send email to {}", user.getEmail(), e);
        }
    }

    /**
     * 设置邮箱验证状态（存储在Redis中）
     */
    private void setEmailVerified(Long userId, Byte verified) {
        if (userId == null) {
            return;
        }
        String key = RedisKeyUtil.emailVerifiedKey(userId);
        byte normalized = (verified != null && verified == 1) ? (byte) 1 : (byte) 0;
        try {
            accountMapper.updateEmailVerified(userId, normalized);
        } catch (Exception e) {
            log.warn("updateEmailVerified failed: userId={}", userId, e);
        }

        if (normalized == 1) {
            safeSet(key, Boolean.TRUE, 30, TimeUnit.DAYS);
        } else {
            safeDelete(key);
        }
    }

    /**
     * 检查邮箱是否已验证
     */
    private boolean isEmailVerified(Long userId) {
        if (userId == null) {
            return false;
        }
        Users user = accountMapper.getUserById(userId);
        boolean verified = user != null && user.getEmailVerified() != null && user.getEmailVerified() == 1;

        String key = RedisKeyUtil.emailVerifiedKey(userId);
        if (verified) {
            safeSet(key, Boolean.TRUE, 30, TimeUnit.DAYS);
        } else {
            safeDelete(key);
        }
        return verified;
    }

    private boolean safeHasKey(String key) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            // 安全审计#8: Redis异常时按锁定处理，防止绕过登录锁定
            log.warn("Redis hasKey 失败，安全降级为true: {}", key, e);
            return true;
        }
    }

    private Object safeGet(String key) {
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("Redis get 失败: {}", key, e);
            return null;
        }
    }

    private void safeSet(String key, Object value, long timeout, TimeUnit unit) {
        try {
            redisTemplate.opsForValue().set(key, value, timeout, unit);
        } catch (Exception e) {
            log.warn("Redis set 失败: {}", key, e);
        }
    }

    private void safeDelete(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis delete 失败: {}", key, e);
        }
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

        // 从 token 中获取 userId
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

        // 将token加入黑名单（使用token的剩余有效期作为黑名单有效期）
        try {
            // ????? TTL????? token ???????
            long blacklistTtl = jwtProperties.getUserTtl();
            if (blacklistTtl <= 0) {
                blacklistTtl = 7L * 24 * 60 * 60 * 1000;
            }
            try {
                java.util.Date exp = JwtUtil.getExpiresAt(token);
                if (exp != null) {
                    long remaining = exp.getTime() - System.currentTimeMillis();
                    if (remaining > 0) {
                        blacklistTtl = remaining;
                    }
                }
            } catch (Exception ignore) {
                // fallback to configured ttl
            }
            String blacklistKey = RedisKeyUtil.tokenBlacklistKey(token);
            redisTemplate.opsForValue().set(blacklistKey, "blacklisted", blacklistTtl, TimeUnit.MILLISECONDS);

            log.info("Token已加入黑名单: userId={}", userId);
        } catch (Exception e) {
            log.warn("将token加入黑名单失败", e);
        }

        // 删除 Redis 中的登录token
        String redisKey = RedisKeyUtil.loginTokenKey(userId);
        redisTemplate.delete(redisKey);
    }

    private String getTokenFromRequest(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        return authHeader.substring(7);
    }

    @Override
    public void verifyEmail(String token) {
        // 先检查Redis中是否有该token
        String verifyKey = RedisKeyUtil.emailVerifyKey(token);
        Object storedUserId = redisTemplate.opsForValue().get(verifyKey);
        if (storedUserId == null) {
            throw new BusinessException("验证链接无效或已过期");
        }

        // 解析JWT token，验证userId和email
        Map<String, Object> claims;
        try {
            claims = JwtUtil.parseToken(jwtProperties.getUserSecretKey(), token);
        } catch (Exception e) {
            throw new BusinessException("验证链接无效或已过期");
        }

        // 验证 token 类型
        Object type = claims.get("type");
        if (!"email_verify".equals(type)) {
            throw new BusinessException("验证链接类型错误");
        }

        // 获取 userId
        Object userIdObj = claims.get(JwtClaimsConstant.USER_ID);
        Long userId;
        if (userIdObj instanceof Integer) {
            userId = ((Integer) userIdObj).longValue();
        } else if (userIdObj instanceof Long) {
            userId = (Long) userIdObj;
        } else {
            throw new BusinessException("Token数据异常");
        }

        // 验证 Redis 中存储的 userId 与 token 中的 userId 是否一致
        if (!userId.toString().equals(storedUserId.toString())) {
            throw new BusinessException("验证链接无效");
        }

        // 获取 email
        String email = (String) claims.get("email");

        // 查询用户并验证 email
        Users user = accountMapper.getUserById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (email != null && !email.equals(user.getEmail())) {
            throw new BusinessException("邮箱不匹配");
        }

        // 设置 emailVerified 为1（已验证）
        setEmailVerified(userId, (byte) 1);

        // 删除验证 token
        redisTemplate.delete(verifyKey);

        log.info("邮箱验证成功: userId={}, email={}", userId, email);
    }

    @Override
    public void forgotPassword(String email) {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail.isEmpty()) {
            throw new BusinessException("邮箱不能为空");
        }

        // 频率限制：同一邮箱5分钟内只能发送一次
        String rateLimitKey = RedisKeyUtil.forgotPwdRateLimitKey(normalizedEmail);
        if (Boolean.TRUE.equals(redisTemplate.hasKey(rateLimitKey))) {
            throw new BusinessException("操作过于频繁，请5分钟后再试");
        }

        Users user = accountMapper.findByEmail(normalizedEmail);
        // 如果邮箱不存在，也返回成功（防止邮箱枚举攻击）
        if (user == null) {
            log.warn("尝试重置不存在的邮箱: {}", normalizedEmail);
            return;
        }

        // 构建JWT Claims，包含userId和email
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getUserId());
        claims.put("email", normalizedEmail);
        claims.put("type", "reset_password");

        // 生成JWT token，有效期1小时
        long ttlMillis = 60L * 60 * 1000; // 1小时
        String token = JwtUtil.getToken(
                claims,
                jwtProperties.getUserSecretKey(),
                ttlMillis);

        // 存储token到Redis，标记为未使用
        String resetKey = RedisKeyUtil.resetPwdKey(token);
        redisTemplate.opsForValue().set(resetKey, user.getUserId().toString() + ":unused", 1, TimeUnit.HOURS);

        // 设置频率限制（5分钟）
        redisTemplate.opsForValue().set(rateLimitKey, "sent", 5, TimeUnit.MINUTES);

        SimpleMailMessage message = new SimpleMailMessage();
        applyMailFrom(message);
        message.setTo(normalizedEmail);
        message.setSubject("LibraryMS - 找回密码");
        message.setText("点击链接重置密码: " + emailProperties.getResetPasswordUrl() + "?token=" + token + "\n链接1小时内有效。");

        try {
            mailSender.send(message);
            log.info("重置密码邮件已发送到: {}", normalizedEmail);
        } catch (Exception e) {
            log.error("Failed to send reset email to {}", normalizedEmail, e);
            // 发送失败，清除频率限制
            redisTemplate.delete(rateLimitKey);
            throw new BusinessException("发送邮件失败");
        }
    }

    private void applyMailFrom(SimpleMailMessage message) {
        if (mailFrom != null && !mailFrom.isBlank()) {
            message.setFrom(mailFrom.trim());
        }
    }

    @Override
    public void resetPasswordVerify(String token, String newPassword) {
        // 验证密码格式：8-20位，必须包含字母和数字
        validatePasswordFormat(newPassword);

        // 检查Redis中是否有该token
        String resetKey = RedisKeyUtil.resetPwdKey(token);
        Object storedValue = redisTemplate.opsForValue().get(resetKey);
        if (storedValue == null) {
            throw new BusinessException("Token无效或已过期");
        }

        String storedValueStr = storedValue.toString();
        // 检查token是否已被使用
        if (!storedValueStr.endsWith(":unused")) {
            throw new BusinessException("Token已被使用，请重新申请");
        }

        // 解析JWT token
        Map<String, Object> claims;
        try {
            claims = JwtUtil.parseToken(jwtProperties.getUserSecretKey(), token);
        } catch (Exception e) {
            throw new BusinessException("Token无效或已过期");
        }

        // 验证token类型
        Object type = claims.get("type");
        if (!"reset_password".equals(type)) {
            throw new BusinessException("Token类型错误");
        }

        // 获取userId
        Object userIdObj = claims.get(JwtClaimsConstant.USER_ID);
        Long userId;
        if (userIdObj instanceof Integer) {
            userId = ((Integer) userIdObj).longValue();
        } else if (userIdObj instanceof Long) {
            userId = (Long) userIdObj;
        } else {
            throw new BusinessException("Token数据异常");
        }

        // 验证Redis中存储的userId与token中的userId是否一致
        String storedUserId = storedValueStr.split(":")[0];
        if (!userId.toString().equals(storedUserId)) {
            throw new BusinessException("Token无效");
        }

        // 获取email并验证
        String email = (String) claims.get("email");
        Users user = accountMapper.getUserById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (email != null && !email.equals(user.getEmail())) {
            throw new BusinessException("邮箱不匹配");
        }

        // 更新密码
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(user);

        // 修改密码后使当前会话失效
        String loginTokenKey = RedisKeyUtil.loginTokenKey(userId);
        redisTemplate.delete(loginTokenKey);

        // 标记token为已使用（保留一段时间，用于审计）
        redisTemplate.opsForValue().set(resetKey, userId.toString() + ":used", 24, TimeUnit.HOURS);

        log.info("密码重置成功: userId={}, email={}", userId, email);
    }

    /**
     * 验证密码格式：8-20位，必须包含字母和数字
     */
    // H2: 增强密码策略 — 要求大写、小写、数字、特殊字符
    private void validatePasswordFormat(String password) {
        if (password == null || password.length() < 8 || password.length() > 20) {
            throw new BusinessException("密码长度必须在8-20位之间");
        }
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;
        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            } else {
                hasSpecial = true;
            }
        }
        if (!hasUpper || !hasLower || !hasDigit || !hasSpecial) {
            throw new BusinessException("密码必须包含大写字母、小写字母、数字和特殊字符");
        }
    }


    @Override
    public void resetPassword(Long userId, String oldPassword, String newPassword) {
        // 验证密码格式：8-20位，必须包含字母和数字
        validatePasswordFormat(newPassword);

        Users user = accountMapper.getUserById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("旧密码错误");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(user);

        // 修改密码后使当前会话失效
        String loginTokenKey = RedisKeyUtil.loginTokenKey(userId);
        redisTemplate.delete(loginTokenKey);

        log.info("密码修改成功: userId={}", userId);
    }

    @Override
    public PageResult getUserList(int page, int size, Integer status, String keyword) {
        if (size > 100) size = 100;
        if (size < 1) size = 10;
        if (page < 1) page = 1;
        PageHelper.startPage(page, size);
        List<Users> list = accountMapper.selectUsers(status, keyword);
        PageInfo<Users> pageInfo = new PageInfo<>(list);
        return new PageResult(pageInfo.getTotal(), pageInfo.getList());
    }

}
