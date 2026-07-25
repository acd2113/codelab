package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 资料实体
 * 收集自网上的学习资料（教程、视频、工具、书籍等），仅管理员可增删改
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "resource")
public class Resource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 添加者用户ID（管理员） */
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /** 资料标题 */
    @Column(nullable = false, length = 200)
    private String title;

    /** 资料链接 */
    @Column(length = 1000)
    private String url;

    /** 资料摘要/简介 */
    @Column(columnDefinition = "TEXT")
    private String summary;

    /** 资料正文（富文本/Markdown） */
    @Column(columnDefinition = "MEDIUMTEXT")
    private String content;

    /** 封面图片URL */
    @Column(name = "cover_image", length = 500)
    private String coverImage;

    /** 标签，逗号分隔 */
    @Column(length = 500)
    private String tags;

    /** 所属文件夹ID，关联 resource_category */
    @Column(name = "category_id")
    private Integer categoryId;

    /** 资料类型 */
    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type")
    private ResourceType resourceType = ResourceType.OTHER;

    /** 来源网站名称 */
    @Column(length = 500)
    private String source;

    /** 状态：PUBLISHED/HIDDEN */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ResourceStatus status = ResourceStatus.PUBLISHED;

    /** 浏览次数 */
    @Column(name = "view_count")
    private Integer viewCount = 0;

    /** 收藏数 */
    @Column(name = "bookmark_count")
    private Integer bookmarkCount = 0;

    /** 下载计数 */
    @Column(name = "download_count")
    private Integer downloadCount = 0;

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
