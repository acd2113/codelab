-- V7: F58 踩/反对 + F75 GitHub/CF链接
SET @col_exists = 0;
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_like' AND COLUMN_NAME = 'vote_type';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE user_like ADD COLUMN vote_type VARCHAR(10) NOT NULL DEFAULT ''UP'' AFTER target_id',
    'SELECT "column vote_type already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'github_url';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE user ADD COLUMN github_url VARCHAR(255) AFTER show_submission_code',
    'SELECT "column github_url already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'codeforces_handle';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE user ADD COLUMN codeforces_handle VARCHAR(100) AFTER github_url',
    'SELECT "column codeforces_handle already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
