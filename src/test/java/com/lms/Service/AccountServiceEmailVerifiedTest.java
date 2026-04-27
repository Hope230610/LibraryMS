package com.lms.Service;

import com.lms.Model.Dto.LoginDTO;
import com.lms.Model.Entity.Users;
import com.lms.Service.impl.AccountServiceImpl;
import com.lms.Utils.RedisKeyUtil;
import com.lms.properties.EmailProperties;
import com.lms.properties.JwtProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceEmailVerifiedTest {

    @InjectMocks
    private AccountServiceImpl accountService;

    @Mock
    private JwtProperties jwtProperties;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private com.lms.Mapper.AccountMapper accountMapper;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private JavaMailSender mailSender;
    @Mock
    private EmailProperties emailProperties;
    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Test
    void login_usesDbEmailVerifiedAndBackfillsRedisWhenCacheMissing() {
        String username = "alice";
        String rawPassword = "Password123!";
        Long userId = 7L;

        LoginDTO dto = new LoginDTO();
        dto.setUsername(username);
        dto.setPassword(rawPassword);

        Users user = Users.builder()
                .userId(userId)
                .username(username)
                .password("encoded")
                .role("USER")
                .emailVerified((byte) 1)
                .build();

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.hasKey(RedisKeyUtil.loginLockKey("uid:" + userId))).thenReturn(false);
        when(accountMapper.findByUsernameOrEmail(username)).thenReturn(user);
        when(passwordEncoder.matches(rawPassword, "encoded")).thenReturn(true);
        when(jwtProperties.getUserSecretKey()).thenReturn("test-secret");
        when(jwtProperties.getUserTtl()).thenReturn(3600_000L);
        when(accountMapper.getUserById(userId)).thenReturn(user);

        Map<String, Object> result = accountService.login(dto);

        assertTrue((Boolean) result.get("emailVerified"));
        assertEquals("USER", result.get("role"));
        verify(valueOperations).set(
                eq(RedisKeyUtil.emailVerifiedKey(userId)),
                eq(Boolean.TRUE),
                eq(30L),
                eq(TimeUnit.DAYS));
    }
}
