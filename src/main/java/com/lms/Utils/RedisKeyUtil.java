package com.lms.Utils;

public class RedisKeyUtil {

    private static final String LOGIN_TOKEN_PREFIX = "login:token:";

    public static String loginTokenKey(Long userId) {
        return LOGIN_TOKEN_PREFIX + userId;
    }
}
