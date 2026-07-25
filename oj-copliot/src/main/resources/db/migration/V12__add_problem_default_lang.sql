-- V12: 题目默认显示语言
ALTER TABLE `problem` ADD COLUMN `default_lang` VARCHAR(10) DEFAULT 'en' AFTER `constraints_zh`;
