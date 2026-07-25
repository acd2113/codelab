-- V11: 为题目表添加中文题面字段，支持中英双语切换
ALTER TABLE `problem` ADD COLUMN `description_zh` TEXT AFTER `description`;
ALTER TABLE `problem` ADD COLUMN `input_desc_zh` TEXT AFTER `input_desc`;
ALTER TABLE `problem` ADD COLUMN `output_desc_zh` TEXT AFTER `output_desc`;
ALTER TABLE `problem` ADD COLUMN `constraints_zh` TEXT AFTER `constraints`;
