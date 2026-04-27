package com.lms.Service;

import com.lms.Model.Entity.BorrowRecord;
import java.util.List;

/**
 * 借阅服务接口
 * 提供图书借阅、续借、归还、记录查询和罚款计算等功能
 */
public interface BorrowService {

    // ==================== 借阅相关 ====================

    // 用户申请借阅图书 bookId 图书ID days 借阅天数
    void userApplyBorrow(Long bookId, Integer days);

    // 管理员直接批准用户借阅（无需申请流程） userId 用户ID bookId 图书ID days 借阅天数
    void adminApproveBorrow(Long userId, Long bookId, Integer days);

    // 管理员批准借阅申请 recordId 借阅记录ID
    void adminApproveApply(Long recordId);

    // 管理员拒绝借阅申请 recordId 借阅记录ID
    void adminRejectApply(Long recordId);

    // ==================== 续借相关 ====================

    // 用户申请续借图书 recordId 借阅记录ID extendDays 续借天数
    void userApplyRenew(Long recordId, Integer extendDays);

    // 管理员直接办理图书续借（无需申请流程） recordId 借阅记录ID extendDays 续借天数
    void adminRenew(Long recordId, Integer extendDays);

    // 管理员批准续借申请 recordId 借阅记录ID
    void adminApproveRenew(Long recordId);

    // 管理员拒绝续借申请 recordId 借阅记录ID
    void adminRejectRenew(Long recordId);

    // ==================== 归还相关 ====================

    // 用户申请归还图书 recordId 借阅记录ID
    void userRequestReturn(Long recordId);

    // 管理员确认图书归还 recordId 借阅记录ID
    void adminConfirmReturn(Long recordId);

    // 管理员确认归还（含损坏登记）
    void adminConfirmReturnWithDamage(Long recordId, Boolean damage, String damageDescription, java.math.BigDecimal damageFine);

    // 待审核申请列表（区分借阅/续借）
    java.util.Map<String, Object> listPendingApplies(String type, Integer page, Integer size);

    // 计算单条逾期罚款（查询版，仅预览）
    java.util.Map<String, Object> computeFinePreview(Long recordId);

    // ==================== 记录查询 ====================

    // 查询用户自己的借阅记录 userId 用户ID 借阅记录列表
    List<BorrowRecord> listUserRecords(Long userId);

    // 查询待处理的借阅申请 待处理借阅申请列表
    List<BorrowRecord> listPendingBorrowApplies();

    // 查询待处理的续借申请 待处理续借申请列表
    List<BorrowRecord> listPendingRenewApplies();

    // ==================== 罚款计算 ====================

    // 管理员计算单条逾期记录的罚款 recordId 借阅记录ID ratePerDay 每日罚款利率
    void adminComputeFine(Long recordId, double ratePerDay);

    // 管理员计算所有逾期记录的罚款 ratePerDay 每日罚款利率 逾期记录数量
    int adminComputeOverdueFines(double ratePerDay);

    // ==================== 用户罚款查询 ====================
    // 用户查询自己的借阅罚款明细 userId 用户ID 返回有罚款的借阅记录列表
    List<BorrowRecord> listUserFines(Long userId);

    // 检查指定用户名是否存在未支付罚款（用于管理员删除前校验）
    boolean hasUnpaidFines(String username);
}
