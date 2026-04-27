package com.lms.Utils;

public class RedisKeyUtil {

    private static final String LOGIN_TOKEN_PREFIX = "login:token:";
    private static final String LOGIN_FAIL_COUNT_PREFIX = "login:fail:count:";
    private static final String LOGIN_LOCK_PREFIX = "login:lock:";
    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";
    private static final String EMAIL_VERIFY_PREFIX = "email:verify:";
    private static final String EMAIL_VERIFIED_PREFIX = "email:verified:";
    private static final String RESET_PWD_PREFIX = "reset:pwd:";
    private static final String FORGOT_PWD_RATE_LIMIT_PREFIX = "forgot:pwd:rate:";

    public static String loginTokenKey(Long userId) {
        return LOGIN_TOKEN_PREFIX + userId;
    }

    public static String loginFailCountKey(String identity) {
        return LOGIN_FAIL_COUNT_PREFIX + identity;
    }

    public static String loginLockKey(String identity) {
        return LOGIN_LOCK_PREFIX + identity;
    }

    public static String tokenBlacklistKey(String token) {
        return TOKEN_BLACKLIST_PREFIX + token;
    }

    public static String emailVerifyKey(String token) {
        return EMAIL_VERIFY_PREFIX + token;
    }

    public static String emailVerifiedKey(Long userId) {
        return EMAIL_VERIFIED_PREFIX + userId;
    }

    public static String resetPwdKey(String token) {
        return RESET_PWD_PREFIX + token;
    }

    public static String forgotPwdRateLimitKey(String email) {
        return FORGOT_PWD_RATE_LIMIT_PREFIX + email;
    }

    private static final String RESERVATION_QUEUE_PREFIX = "reservation:queue:";

    public static String reservationQueueKey(Long bookId) {
        return RESERVATION_QUEUE_PREFIX + bookId;
    }
}
