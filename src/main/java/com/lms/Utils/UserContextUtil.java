package com.lms.Utils;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 统一的用户上下文工具类，优先从 ThreadLocalUtil 获取 userId，
 * 若为 null 则从 SecurityContextHolder 回退获取。
 */
public class UserContextUtil {

    public static Long getCurrentUserId() {
        Long userId = ThreadLocalUtil.get();
        if (userId != null) {
            return userId;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long) {
            return (Long) auth.getPrincipal();
        }
        if (auth != null && auth.getPrincipal() instanceof Integer) {
            return ((Integer) auth.getPrincipal()).longValue();
        }
        return null;
    }
}
