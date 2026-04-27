CREATE TABLE IF NOT EXISTS category (
  category_id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '分类ID',
  category_name VARCHAR(100) NOT NULL COMMENT '分类名称',
  parent_id BIGINT DEFAULT 0 COMMENT '父分类ID，0表示一级分类',
  level INT DEFAULT 1 COMMENT '分类层级（1, 2, 3...）',
  path VARCHAR(500) DEFAULT '' COMMENT '分类路径，格式：1/10/100',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='图书分类表';

INSERT INTO category (category_id, category_name, parent_id, level, path)
VALUES (1, '未分类', 0, 1, '1')
ON DUPLICATE KEY UPDATE category_name = '未分类';
