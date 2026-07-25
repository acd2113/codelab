package com.oj.ojcopilot.pojo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@Entity
@Table(name = "user")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "账号不能为空")
    @Column(nullable = false, unique = true)
    private String account;

    /** 存储BCrypt哈希，不在实体层校验长度 */
    @Column(nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String password;

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Column(nullable = false, unique = true)
    private String email;

    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    @Column(unique = true, length = 20)
    private String phone;

    private String gender;
    private String nationality;
    private java.time.LocalDate birthday;

    @Column(name = "team_group")
    private String teamGroup;

    @Column(name = "problem_permission", nullable = false)
    private Integer problemPermission = 0;

    @Column(name = "question_permission")
    private Integer questionPermission = 0;

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(nullable = false)
    private Boolean banned = false;

    @Column(nullable = false)
    private Boolean enabled = true;

    @Column(name = "email_verified", nullable = false)
    private Boolean emailVerified = false;

    @Column(name = "last_active")
    private LocalDateTime lastActive;

    @Column(length = 512)
    private String avatar;

    @Column(columnDefinition = "TEXT")
    private String signature;

    @Column(columnDefinition = "VARCHAR(500)")
    private String skills; // comma-separated skill tags

    @Column(length = 255)
    private String githubUrl;

    @Column(length = 100)
    private String codeforcesHandle;

    @Column(name = "token_version", nullable = false)
    private Integer tokenVersion = 0;

    /** API Key — 用于第三方工具/CLI 通过 Bearer Token 鉴权，UUID 格式 */
    @JsonIgnore // API Key 仅生成时返回一次明文，后续查询不泄露
    @Column(name = "api_key", length = 64)
    private String apiKey; // SHA-256 哈希存储（非明文）

    // ===== F85: 通知偏好（默认开启） =====
    @Column(name = "notify_on_reply", nullable = false)
    private Boolean notifyOnReply = true;

    @Column(name = "notify_on_like", nullable = false)
    private Boolean notifyOnLike = true;

    @Column(name = "notify_on_follow", nullable = false)
    private Boolean notifyOnFollow = true;

    // ===== F86: 隐私设置（默认开启） =====
    @Column(name = "show_online_status", nullable = false)
    private Boolean showOnlineStatus = true;

    @Column(name = "show_submission_code", nullable = false)
    private Boolean showSubmissionCode = true;

    @Column(name = "hide_from_rank", nullable = false)
    private Boolean hideFromRank = false;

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
