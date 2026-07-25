-- V2: 为 test_case 表添加 SPJ (Special Judge) 支持
-- 新增 judge_mode 字段（STANDARD 默认，SPJ 自定义判题）
-- 新增 spj_code 字段（TEXT，存储 SPJ 程序源码）
-- 使用存储过程实现幂等（兼容 JPA ddl-auto:update 已加列的场景）

DELIMITER //

CREATE PROCEDURE IF NOT EXISTS add_spj_columns()
BEGIN
    IF NOT EXISTS (
        SELECT * FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'test_case'
          AND COLUMN_NAME = 'judge_mode'
    ) THEN
        ALTER TABLE `test_case`
            ADD COLUMN `judge_mode` VARCHAR(20) NOT NULL DEFAULT 'STANDARD' AFTER `sort_order`;
    END IF;

    IF NOT EXISTS (
        SELECT * FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'test_case'
          AND COLUMN_NAME = 'spj_code'
    ) THEN
        ALTER TABLE `test_case`
            ADD COLUMN `spj_code` TEXT DEFAULT NULL AFTER `judge_mode`;
    END IF;
END //

DELIMITER ;

CALL add_spj_columns();
DROP PROCEDURE IF EXISTS add_spj_columns;
