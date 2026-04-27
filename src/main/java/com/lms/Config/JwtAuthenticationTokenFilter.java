package com.lms.Config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.Constant.JwtClaimsConstant;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Entity.Users;
import com.lms.Utils.JwtUtil;
import com.lms.Utils.RedisKeyUtil;
import com.lms.Utils.ThreadLocalUtil;
import com.lms.properties.JwtProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Component
@Slf4j
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private AccountMapper accountMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String token = request.getHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);

                // 检查黑名单；;
                String blacklistKey = RedisKeyUtil.tokenBlacklistKey(token);
                if (Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey))) {
                    logger.warn("Token已被加入黑名单");
                    sendUnauthorized(response, "Token已被加入黑名单");
                    return;
                }

                try {
                    Map<String, Object> claims = JwtUtil.parseToken(jwtProperties.getUserSecretKey(), token);
                    String role = (String) claims.get(JwtClaimsConstant.ROLE);
                    String username = (String) claims.get(JwtClaimsConstant.USERNAME);
                    Long userId = null;
                    Object userIdObj = claims.get(JwtClaimsConstant.USER_ID);
                    if (userIdObj instanceof Integer) {
                        userId = ((Integer) userIdObj).longValue();
                    } else if (userIdObj instanceof Long) {
                        userId = (Long) userIdObj;
                    }

                    if (userId != null) {
                        // 会话有效性校验：必须与当前登录 Token 一致
                        if (!isSessionValid(userId, token)) {
                            sendUnauthorized(response, "登录已失效");
                            return;
                        }

                        // 账号状态校验：冻结/注销账号不可继续访问
                        Users user = accountMapper.getUserById(userId);
                        if (user == null || user.getStatus() != com.lms.Constant.UserStatus.NORMAL) {
                            sendUnauthorized(response, "账号已禁用");
                            return;
                        }

                        ThreadLocalUtil.set(userId);
                    }

                    if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                        String roleName = role;
                        if (!roleName.startsWith("ROLE_")) {
                            roleName = "ROLE_" + roleName;
                        }

                        SimpleGrantedAuthority authority = new SimpleGrantedAuthority(roleName);
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                userId, null, Collections.singletonList(authority));

                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                } catch (Exception e) {
                    // 安全审计#9: token解析失败时返回401，不再继续filter chain
                    logger.error("Token parsing failed: " + e.getMessage());
                    sendUnauthorized(response, "Token无效或已过期");
                    return;
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            ThreadLocalUtil.remove();
        }
    }

    private boolean isSessionValid(Long userId, String token) {
        try {
            String key = RedisKeyUtil.loginTokenKey(userId);
            Object stored = redisTemplate.opsForValue().get(key);
            if (stored == null) {
                return false;
            }
            return token.equals(stored.toString());
        } catch (Exception e) {
            log.warn("Session validation failed for userId={}", userId, e);
            return false;
        }
    }

    private void sendUnauthorized(HttpServletResponse response, String msg) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        Map<String, Object> body = new HashMap<>();
        body.put("code", 401);
        body.put("msg", msg);
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
