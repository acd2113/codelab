package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 文章版本快照
 * 每次发布/定时发布时创建新版本，最多保留最近5个版本
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "article_version")
public class ArticleVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 所属文章ID */
    @Column(name = "article_id", nullable = false)
    private Integer articleId;

    /** 当时的标题 */
    @Column(columnDefinition = "TEXT")
    private String title;

    /** 当时的正文 */
    @Column(columnDefinition = "MEDIUMTEXT", nullable = false)
    private String content;

    /** 当时的摘要 */
    @Column(columnDefinition = "TEXT")
    private String summary;

    /** 版本号（文章内递增） */
    @Column(nullable = false)
    private Integer version = 1;

    /** 版本创建时间 */
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
