package com.lms.Constant;

/**
 * L1: 借阅状态常量，替代魔法数字
 */
public final class BorrowStatus {
    private BorrowStatus() {}

    /** 借阅中 */
    public static final int BORROWING = 0;
    /** 已归还 */
    public static final int RETURNED = 1;
    /** 逾期 */
    public static final int OVERDUE = 2;
    /** 待审核借阅 */
    public static final int PENDING_BORROW = 9;

    /** 申请状态：待审核 */
    public static final int APPLY_PENDING = 0;
    /** 申请状态：已通过 */
    public static final int APPLY_APPROVED = 1;
    /** 申请状态：已拒绝 */
    public static final int APPLY_REJECTED = 2;
}
