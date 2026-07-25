package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 文章实体
 * 支持富文本内容、封面图、标签、分类、状态管理
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "article")
public class Article {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 作者用户ID */
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /** 文章标题 */
    @Column(nullable = false, length = 200)
    private String title;

    /** 文章摘要 */
    @Column(columnDefinition = "TEXT")
    private String summary;

    /** 文章正文（富文本/Markdown） */
    @Column(columnDefinition = "MEDIUMTEXT", nullable = false)
    private String content;

    /** 封面图片URL */
    @Column(name = "cover_image", length = 500)
    private String coverImage;

    /** 标签，逗号分隔 */
    @Column(length = 500)
    private String tags;

    /** 分类ID，关联 article_category */
    @Column(name = "category_id")
    private Integer categoryId;

    /** 文章状态 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ArticleStatus status = ArticleStatus.PUBLISHED;

    /** 定时发布时间（不为null表示定时发布，状态应为SCHEDULED） */
    @Column(name = "scheduled_publish_time")
    private LocalDateTime scheduledPublishTime;

    /** 浏览次数 */
    @Column(name = "view_count")
    private Integer viewCount = 0;

    /** 点赞数 */
    @Column(name = "like_count")
    private Integer likeCount = 0;

    /** 评论数 */
    @Column(name = "comment_count")
    private Integer commentCount = 0;

    /** 收藏数 */
    @Column(name = "bookmark_count")
    private Integer bookmarkCount = 0;

    /** 系列/合集ID，同系列文章共享此ID（可空） */
    @Column(name = "series_id")
    private Integer seriesId;

    /** 创建时间 */
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    /** 更新时间 */
    @Column(name = "update_time")
    private LocalDateTime updateTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
        if (updateTime == null) updateTime = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        updateTime = LocalDateTime.now();
    }
}
