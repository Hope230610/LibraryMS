-- 数据库迁移脚本：为 users 表添加 email_verified 字段
-- 解决错误：Unknown column 'email_verified' in 'field list'

-- 使用 lms 数据库
USE lms;

-- 检查字段是否已存在
SET @column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = 'lms'
      AND table_name = 'users'
      AND column_name = 'email_verified'
);

-- 只有在字段不存在时才执行添加操作
SET @sql = IF(
    @column_exists = 0,
    'ALTER TABLE users ADD COLUMN email_verified TINYINT DEFAULT 0 COMMENT ''邮箱验证：0-未验证，1-已验证'' AFTER status',
    'SELECT ''email_verified 字段已存在'' AS message'
);

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 为现有数据设置默认值（如果字段刚添加）
UPDATE users SET email_verified = 0 WHERE email_verified IS NULL;

-- 验证修改结果
SELECT column_name, data_type, is_nullable, column_default, column_comment
FROM information_schema.columns
WHERE table_schema = 'lms'
  AND table_name = 'users'
  AND column_name IN ('email_verified', 'status');

SELECT 'users 表结构更新成功' AS success;
