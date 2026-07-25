-- ============================================================
-- V6: 用户设置字段 — 通知偏好 + 隐私设置 (F85 & F86)
-- ============================================================

-- 通知偏好（默认开启）
SET @col_exists = 0;
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'notify_on_reply';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `notify_on_reply` TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT "column notify_on_reply already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'notify_on_like';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `notify_on_like` TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT "column notify_on_like already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'notify_on_follow';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `notify_on_follow` TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT "column notify_on_follow already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 隐私设置（默认开启）
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'show_online_status';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `show_online_status` TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT "column show_online_status already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'show_submission_code';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `show_submission_code` TINYINT(1) NOT NULL DEFAULT 1',
    'SELECT "column show_submission_code already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
