package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Dto.ResetPasswordDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.Users;
import com.lms.Model.Vo.UserProfileVO;
import com.lms.Service.UserService;
import com.lms.Utils.RedisKeyUtil;
import com.lms.Utils.UserContextUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
public class UserServiceImpl implements UserService {

    @Resource
    private AccountMapper accountMapper;

    @Resource
    private PasswordEncoder passwordEncoder;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    @Transactional
    public void updateUser(UserDTO user) {
        Long currentUserId = UserContextUtil.getCurrentUserId();
        if (currentUserId == null) {
            throw new BusinessException("用户未登录");
        }

        Users currentUser = accountMapper.getUserById(currentUserId);
        if (currentUser == null) {
            throw new BusinessException("用户不存在");
        }

        String oldEmail = currentUser.getEmail();
        String newEmail = user.getEmail();

        if (user.getName() != null) {
            currentUser.setName(user.getName());
        }
        if (user.getPhone() != null) {
            currentUser.setPhone(user.getPhone());
        }
        if (newEmail != null && !newEmail.equals(oldEmail)) {
            Users existingUser = accountMapper.findByEmail(newEmail);
            if (existingUser != null && !existingUser.getUserId().equals(currentUserId)) {
                throw new BusinessException("邮箱已被其他用户使用");
            }
            currentUser.setEmail(newEmail);
            currentUser.setEmailVerified((byte) 0);
            accountMapper.updateEmailVerified(currentUserId, (byte) 0);
            redisTemplate.delete(RedisKeyUtil.emailVerifiedKey(currentUserId));
            log.info("user email changed, verification reset: userId={}", currentUserId);
        }

        currentUser.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(currentUser);
        log.info("user profile updated: userId={}", currentUserId);
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordDTO request) {
        Long currentUserId = UserContextUtil.getCurrentUserId();
        if (currentUserId == null) {
            throw new BusinessException("用户未登录");
        }

        Users user = accountMapper.getUserById(currentUserId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        if (request == null || request.getOldPassword() == null || request.getOldPassword().isBlank()) {
            throw new BusinessException("旧密码不能为空");
        }
        if (request.getNewPassword() == null || request.getNewPassword().isBlank()) {
            throw new BusinessException("新密码不能为空");
        }

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException("旧密码错误");
        }

        validatePasswordFormat(request.getNewPassword());

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(user);

        redisTemplate.delete(RedisKeyUtil.loginTokenKey(currentUserId));
        log.info("password updated: userId={}", currentUserId);
    }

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
    public UserProfileVO getProfile() {
        Long currentUserId = UserContextUtil.getCurrentUserId();
        if (currentUserId == null) {
            throw new BusinessException("用户未登录");
        }

        Users user = accountMapper.getUserById(currentUserId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        boolean emailVerified = user.getEmailVerified() != null && user.getEmailVerified() == 1;
        String emailVerifiedKey = RedisKeyUtil.emailVerifiedKey(currentUserId);
        if (emailVerified) {
            redisTemplate.opsForValue().set(emailVerifiedKey, Boolean.TRUE);
        } else {
            redisTemplate.delete(emailVerifiedKey);
        }

        return UserProfileVO.builder()
                .userId(user.getUserId())
                .username(user.getUsername())
                .role(user.getRole())
                .name(user.getName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .emailVerified(emailVerified)
                .createTime(user.getCreateTime())
                .build();
    }
}
