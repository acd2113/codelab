-- V14: 为文章评论点赞表添加 create_time 字段
-- 使用 INFORMATION_SCHEMA 检查，兼容 MySQL 8.0
DROP PROCEDURE IF EXISTS add_article_comment_like_time;
DELIMITER //
CREATE PROCEDURE add_article_comment_like_time()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'article_comment_like'
          AND COLUMN_NAME = 'create_time'
    ) THEN
        ALTER TABLE article_comment_like ADD COLUMN create_time DATETIME NULL;
    END IF;
END //
DELIMITER ;
CALL add_article_comment_like_time();
DROP PROCEDURE add_article_comment_like_time;
