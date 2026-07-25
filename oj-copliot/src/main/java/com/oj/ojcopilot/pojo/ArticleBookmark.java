package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 文章收藏实体
 * 同一用户对同一文章只能收藏一次
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "article_bookmark", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"user_id", "article_id"})
})
public class ArticleBookmark {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 用户ID */
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /** 文章ID */
    @Column(name = "article_id", nullable = false)
    private Integer articleId;

    /** 收藏时间 */
    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
