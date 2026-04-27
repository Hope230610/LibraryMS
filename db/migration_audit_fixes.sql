-- Audit migration fixes (idempotent)

-- #13: Add soft-delete flag to book
SET @book_deleted_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'book'
      AND COLUMN_NAME = 'deleted'
);
SET @book_deleted_sql := IF(
    @book_deleted_exists = 0,
    'ALTER TABLE book ADD COLUMN deleted INT DEFAULT 0 COMMENT ''Soft-delete flag: 0 active, 1 deleted''',
    'SELECT 1'
);
PREPARE stmt FROM @book_deleted_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- #13: Add renew_count to borrow_record
SET @borrow_renew_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'borrow_record'
      AND COLUMN_NAME = 'renew_count'
);
SET @borrow_renew_sql := IF(
    @borrow_renew_exists = 0,
    'ALTER TABLE borrow_record ADD COLUMN renew_count INT DEFAULT 0 COMMENT ''Renew times, max 2''',
    'SELECT 1'
);
PREPARE stmt FROM @borrow_renew_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- #20: Borrow record binds copy
SET @borrow_copy_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'borrow_record'
      AND COLUMN_NAME = 'copy_id'
);
SET @borrow_copy_sql := IF(
    @borrow_copy_exists = 0,
    'ALTER TABLE borrow_record ADD COLUMN copy_id BIGINT NULL COMMENT ''Borrow copy ID''',
    'SELECT 1'
);
PREPARE stmt FROM @borrow_copy_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- #21: Add location to book_copy
SET @copy_location_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'book_copy'
      AND COLUMN_NAME = 'location'
);
SET @copy_location_sql := IF(
    @copy_location_exists = 0,
    'ALTER TABLE book_copy ADD COLUMN location VARCHAR(100) NULL COMMENT ''Shelf location''',
    'SELECT 1'
);
PREPARE stmt FROM @copy_location_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
