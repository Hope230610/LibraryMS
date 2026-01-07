package com.lms.Config;

import com.lms.Constant.JwtClaimsConstant;
import com.lms.Utils.JwtUtil;
import com.lms.properties.JwtProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

@Component
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {

    @Autowired
    private JwtProperties jwtProperties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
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

                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    // Create authority based on role
                    // Spring Security expects roles to start with "ROLE_" usually, but hasRole handles it if we pass it correctly or use hasAuthority
                    // hasRole('ADMIN') checks for authority 'ROLE_ADMIN'.
                    // If our DB stores "ADMIN", we should prepend "ROLE_".
                    
                    String roleName = role;
                    if (!roleName.startsWith("ROLE_")) {
                        roleName = "ROLE_" + roleName;
                    }
                    
                    SimpleGrantedAuthority authority = new SimpleGrantedAuthority(roleName);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            userId, null, Collections.singletonList(authority));
                    
                    // We can set details if needed
                    // authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (Exception e) {
                // Token invalid or expired, ignore, let SecurityConfig handle 403/401
                logger.error("Token parsing failed: " + e.getMessage());
            }
        }
        filterChain.doFilter(request, response);
    }
}
