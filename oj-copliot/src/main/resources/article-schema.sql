-- =====================================================
-- 文章系统 DDL 参考
-- 执行前确保数据库 oj 已存在
-- =====================================================

-- 1. 文章分类表
CREATE TABLE IF NOT EXISTS `article_category` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '分类ID',
    `name` VARCHAR(100) NOT NULL COMMENT '分类名称',
    `parent_id` INT DEFAULT 0 COMMENT '父分类ID，0表示一级分类',
    `sort_order` INT DEFAULT 0 COMMENT '排序序号',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_parent_id` (`parent_id`),
    INDEX `idx_sort_order` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章分类表';

-- 2. 文章表
CREATE TABLE IF NOT EXISTS `article` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '文章ID',
    `user_id` INT NOT NULL COMMENT '作者用户ID',
    `title` VARCHAR(200) NOT NULL COMMENT '文章标题',
    `summary` TEXT COMMENT '文章摘要',
    `content` MEDIUMTEXT NOT NULL COMMENT '文章正文（富文本/Markdown）',
    `cover_image` VARCHAR(500) COMMENT '封面图片URL',
    `tags` VARCHAR(500) COMMENT '标签，逗号分隔',
    `category_id` INT COMMENT '分类ID',
    `status` VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED' COMMENT '文章状态：PUBLISHED/DRAFT/HIDDEN/SCHEDULED',
    `scheduled_publish_time` DATETIME COMMENT '定时发布时间',
    `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览次数',
    `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
    `comment_count` INT NOT NULL DEFAULT 0 COMMENT '评论数',
    `bookmark_count` INT NOT NULL DEFAULT 0 COMMENT '收藏数',
    `series_id` INT DEFAULT NULL COMMENT '系列/合集ID，同系列文章共享此ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_category_id` (`category_id`),
    INDEX `idx_status` (`status`),
    INDEX `idx_create_time` (`create_time`),
    INDEX `idx_series_id` (`series_id`),
    FULLTEXT INDEX `ft_article` (`title`, `summary`, `content`, `tags`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章表';

-- 3. 文章评论表
CREATE TABLE IF NOT EXISTS `article_comment` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '评论ID',
    `article_id` INT NOT NULL COMMENT '所属文章ID',
    `user_id` INT NOT NULL COMMENT '评论者用户ID',
    `content` TEXT NOT NULL COMMENT '评论内容',
    `parent_id` INT DEFAULT 0 COMMENT '父评论ID，0表示顶级评论',
    `reply_to_user_id` INT COMMENT '被回复的用户ID',
    `reply_to_username` VARCHAR(100) COMMENT '被回复的用户名',
    `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_article_id` (`article_id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_parent_id` (`parent_id`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章评论表';

-- 4. 文章点赞表
CREATE TABLE IF NOT EXISTS `article_like` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '点赞记录ID',
    `user_id` INT NOT NULL COMMENT '用户ID',
    `article_id` INT NOT NULL COMMENT '文章ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `uk_user_article` (`user_id`, `article_id`),
    INDEX `idx_article_id` (`article_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章点赞表';

-- 5. 文章收藏表
CREATE TABLE IF NOT EXISTS `article_bookmark` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '收藏记录ID',
    `user_id` INT NOT NULL COMMENT '用户ID',
    `article_id` INT NOT NULL COMMENT '文章ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `uk_user_article` (`user_id`, `article_id`),
    INDEX `idx_article_id` (`article_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章收藏表';

-- =====================================================
-- 分类初始化数据（由应用启动时自动插入）
-- 如果需要在数据库中手动初始化，执行以下 INSERT：
-- =====================================================
-- INSERT INTO article_category (id, name, parent_id, sort_order, create_time) VALUES
-- (1,  '算法',       0, 1, NOW()),
-- (2,  '系统设计',   0, 2, NOW()),
-- (3,  '语言',       0, 3, NOW()),
-- (4,  '经验',       0, 4, NOW()),
-- (5,  '其他',       0, 5, NOW()),
-- (6,  '动态规划',   1, 1, NOW()),
-- (7,  '贪心',       1, 2, NOW()),
-- (8,  '图论',       1, 3, NOW()),
-- (9,  '搜索',       1, 4, NOW()),
-- (10, '字符串',     1, 5, NOW()),
-- (11, '数学',       1, 6, NOW()),
-- (12, '数据结构',   1, 7, NOW()),
-- (13, '其他算法',   1, 8, NOW()),
-- (14, '分布式',     2, 1, NOW()),
-- (15, '数据库',     2, 2, NOW()),
-- (16, '微服务',     2, 3, NOW()),
-- (17, '高并发',     2, 4, NOW()),
-- (18, '架构',       2, 5, NOW()),
-- (19, '其他系统设计', 2, 6, NOW()),
-- (20, 'Java',       3, 1, NOW()),
-- (21, 'C++',        3, 2, NOW()),
-- (22, 'Python',     3, 3, NOW()),
-- (23, 'Go',         3, 4, NOW()),
-- (24, 'Rust',       3, 5, NOW()),
-- (25, 'JS/TS',      3, 6, NOW()),
-- (26, '其他语言',   3, 7, NOW()),
-- (27, '竞赛经验',   4, 1, NOW()),
-- (28, '面试经验',   4, 2, NOW()),
-- (29, '学习路线',   4, 3, NOW()),
-- (30, '工具推荐',   4, 4, NOW()),
-- (31, '其他经验',   4, 5, NOW()),
-- (32, '杂谈',       5, 1, NOW()),
-- (33, '随笔',       5, 2, NOW());

-- 评论点赞表
CREATE TABLE IF NOT EXISTS article_comment_like (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    comment_id INT NOT NULL,
    UNIQUE KEY uk_user_comment (user_id, comment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
