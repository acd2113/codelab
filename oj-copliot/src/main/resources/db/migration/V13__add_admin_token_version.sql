-- V13: 为管理员表添加 token_version 字段（支持强制登出所有设备）
-- 使用 INFORMATION_SCHEMA 检查，兼容 MySQL 8.0
DROP PROCEDURE IF EXISTS add_admin_token_version;
DELIMITER //
CREATE PROCEDURE add_admin_token_version()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'sys_admin'
          AND COLUMN_NAME = 'token_version'
    ) THEN
        ALTER TABLE sys_admin ADD COLUMN token_version INT NOT NULL DEFAULT 0;
    END IF;
END //
DELIMITER ;
CALL add_admin_token_version();
DROP PROCEDURE add_admin_token_version;
