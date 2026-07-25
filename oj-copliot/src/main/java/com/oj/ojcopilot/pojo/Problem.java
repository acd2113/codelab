package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Data
@NoArgsConstructor
@Entity
@Table(name = "problem")
public class Problem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "description_zh", columnDefinition = "TEXT")
    private String descriptionZh;

    @Column(name = "input_desc", columnDefinition = "TEXT", nullable = false)
    private String inputDesc;

    @Column(name = "input_desc_zh", columnDefinition = "TEXT")
    private String inputDescZh;

    @Column(name = "output_desc", columnDefinition = "TEXT", nullable = false)
    private String outputDesc;

    @Column(name = "output_desc_zh", columnDefinition = "TEXT")
    private String outputDescZh;

    @Column(name = "time_limit", nullable = false)
    private Integer timeLimit;

    @Column(name = "memory_limit", nullable = false)
    private Integer memoryLimit;

    @Column(columnDefinition = "VARCHAR(500)")
    private String tags; // comma-separated tags

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty")
    private Difficulty difficulty; // EASY, MEDIUM, HARD

    @Column(name = "constraints", columnDefinition = "TEXT")
    private String constraints;

    @Column(name = "constraints_zh", columnDefinition = "TEXT")
    private String constraintsZh;

    @Column(name = "default_lang", length = 10)
    private String defaultLang = "en";

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
