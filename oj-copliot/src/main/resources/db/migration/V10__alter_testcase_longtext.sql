-- V10: 测试用例输入输出字段从 TEXT 扩展为 LONGTEXT，支持大数据量测试用例
ALTER TABLE `test_case` MODIFY COLUMN `input_data` LONGTEXT NOT NULL;
ALTER TABLE `test_case` MODIFY COLUMN `output_data` LONGTEXT NOT NULL;
