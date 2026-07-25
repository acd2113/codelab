package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 文章分类实体
 * 支持一级和二级分类，通过 parentId 关联
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "article_category")
public class ArticleCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String name;

    /** 父分类ID，0表示一级分类 */
    @Column(name = "parent_id")
    private Integer parentId = 0;

    /** 排序序号，数值越小越靠前 */
    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
