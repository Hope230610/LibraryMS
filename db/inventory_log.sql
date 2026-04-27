CREATE TABLE IF NOT EXISTS inventory_log (
  inventory_log_id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '库存日志ID',
  book_id BIGINT NOT NULL COMMENT '图书ID',
  type INT NOT NULL COMMENT '类型：1: 入库, 2: 出库 (被借阅), 3: 报废',
  quantity INT NOT NULL COMMENT '数量',
  reason VARCHAR(255) COMMENT '原因',
  operator_id BIGINT COMMENT '操作员ID',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存日志表';
