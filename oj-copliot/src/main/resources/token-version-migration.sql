-- F7: 强制登出所有设备 — 添加 token_version 列
-- 执行前请备份数据库
ALTER TABLE user ADD COLUMN token_version INT NOT NULL DEFAULT 0;
