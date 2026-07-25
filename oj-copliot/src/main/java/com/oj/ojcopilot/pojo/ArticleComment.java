package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 文章评论实体
 * 支持多级回复（parentId），可回复特定用户（replyToUserId）
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "article_comment")
public class ArticleComment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 所属文章ID */
    @Column(name = "article_id", nullable = false)
    private Integer articleId;

    /** 评论者用户ID */
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /** 评论内容 */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    /** 父评论ID，0表示顶级评论 */
    @Column(name = "parent_id")
    private Integer parentId = 0;

    /** 被回复的用户ID */
    @Column(name = "reply_to_user_id")
    private Integer replyToUserId;

    /** 被回复的用户名 */
    @Column(name = "reply_to_username", length = 100)
    private String replyToUsername;

    /** 点赞数 */
    @Column(name = "like_count")
    private Integer likeCount = 0;

    /** 创建时间 */
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
