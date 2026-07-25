package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 题目版本快照
 * 每次更新题目时创建新版本，最多保留最近5个版本
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "problem_version")
public class ProblemVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** 所属题目ID */
    @Column(name = "problem_id", nullable = false)
    private Integer problemId;

    /** 当时的标题 */
    @Column(nullable = false)
    private String title;

    /** 当时的描述 */
    @Column(columnDefinition = "TEXT")
    private String description;

    /** 输入说明 */
    @Column(name = "input_desc", columnDefinition = "TEXT")
    private String inputDesc;

    /** 输出说明 */
    @Column(name = "output_desc", columnDefinition = "TEXT")
    private String outputDesc;

    /** 时间限制(ms) */
    @Column(name = "time_limit")
    private Integer timeLimit;

    /** 内存限制(KB) */
    @Column(name = "memory_limit")
    private Integer memoryLimit;

    /** 难度 */
    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty")
    private Difficulty difficulty;

    /** 标签（逗号分隔） */
    @Column(columnDefinition = "VARCHAR(500)")
    private String tags;

    /** 约束条件 */
    @Column(columnDefinition = "TEXT")
    private String constraints;

    /** 版本号（题目内递增） */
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
