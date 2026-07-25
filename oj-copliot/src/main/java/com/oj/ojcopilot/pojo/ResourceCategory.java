package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/** 资料分类实体，支持两级树结构（parentId=0为一级） */
@Data
@NoArgsConstructor
@Entity
@Table(name = "resource_category")
public class ResourceCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "parent_id")
    private Integer parentId = 0;

    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
