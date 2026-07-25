-- V15: 补全 User 实体缺失字段 (skills + api_key)
-- V1创建时未包含, V6/V7也未添加, 原依赖 ddl-auto=update 自动生成
-- 使用动态SQL兼容字段已存在的场景 (如从 update 模式迁移过来)

SET @col_exists = 0;
SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'skills';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `skills` VARCHAR(500) DEFAULT NULL',
    'SELECT "column skills already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @col_exists FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'api_key';
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE `user` ADD COLUMN `api_key` VARCHAR(64) DEFAULT NULL',
    'SELECT "column api_key already exists" AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
