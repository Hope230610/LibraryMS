CREATE TABLE IF NOT EXISTS borrow_record (
    borrow_record_id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '借阅记录ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    book_id BIGINT NOT NULL COMMENT '图书ID',
    borrow_date DATE COMMENT '借阅日期',
    return_date DATE COMMENT '预计归还日期',
    actual_return_date DATE COMMENT '实际归还日期',
    status INT DEFAULT 0 COMMENT '状态：0: 借阅中, 1: 已归还, 2: 逾期',
    apply_status INT COMMENT '借阅申请状态：0 待审核, 1 通过, 2 拒绝',
    fine_amount DECIMAL(10, 2) DEFAULT 0.00 COMMENT '逾期罚款金额',
    renew_apply_days INT COMMENT '续借申请天数',
    renew_apply_status INT COMMENT '续借申请状态：0 待审核, 1 通过, 2 拒绝',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='借阅记录表';