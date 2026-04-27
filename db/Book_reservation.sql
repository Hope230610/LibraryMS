CREATE TABLE IF NOT EXISTS book_reservation (
    book_reservation_id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '预约ID',
    book_id BIGINT NOT NULL COMMENT '图书ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    reservation_date DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '预约日期',
    status VARCHAR(50) DEFAULT '待处理' COMMENT '预约状态：待处理、已处理、已取消'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='图书预约表';