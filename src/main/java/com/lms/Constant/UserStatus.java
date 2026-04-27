package com.lms.Constant;

/**
 * L1: 用户状态常量，替代魔法数字
 */
public final class UserStatus {
    private UserStatus() {}

    /** 正常 */
    public static final int NORMAL = 0;
    /** 冻结 */
    public static final int FROZEN = 1;
    /** 注销 */
    public static final int DELETED = 2;
}
