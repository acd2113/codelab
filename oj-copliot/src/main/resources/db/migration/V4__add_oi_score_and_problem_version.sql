-- V4: OI 部分分 + 题目版本管理
-- 1. submission 表添加 score 字段（OI 总分）
-- 2. test_case 表添加 score 字段（单测试点分值）
-- 3. 创建 problem_version 表（题目版本快照）

DELIMITER //

CREATE PROCEDURE IF NOT EXISTS add_v4_columns()
BEGIN
    -- submission.score
    IF NOT EXISTS (
        SELECT * FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'submission'
          AND COLUMN_NAME = 'score'
    ) THEN
        ALTER TABLE `submission`
            ADD COLUMN `score` INT NOT NULL DEFAULT 0 AFTER `practice`;
    END IF;

    -- test_case.score
    IF NOT EXISTS (
        SELECT * FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'test_case'
          AND COLUMN_NAME = 'score'
    ) THEN
        ALTER TABLE `test_case`
            ADD COLUMN `score` INT DEFAULT 0 AFTER `spj_code`;
    END IF;

    -- problem_version 表
    CREATE TABLE IF NOT EXISTS `problem_version` (
        `id` INT NOT NULL AUTO_INCREMENT,
        `problem_id` INT NOT NULL,
        `title` VARCHAR(255) NOT NULL,
        `description` TEXT DEFAULT NULL,
        `input_desc` TEXT DEFAULT NULL,
        `output_desc` TEXT DEFAULT NULL,
        `time_limit` INT DEFAULT NULL,
        `memory_limit` INT DEFAULT NULL,
        `difficulty` VARCHAR(20) DEFAULT NULL,
        `tags` VARCHAR(500) DEFAULT NULL,
        `constraints` TEXT DEFAULT NULL,
        `version` INT NOT NULL DEFAULT 1,
        `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
        PRIMARY KEY (`id`),
        INDEX `idx_problem_version_problem_id` (`problem_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
END //

DELIMITER ;

CALL add_v4_columns();
DROP PROCEDURE IF EXISTS add_v4_columns;
