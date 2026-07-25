package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@Entity
@Table(name = "feedback")
public class Feedback {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private FeedbackStatus status = FeedbackStatus.PENDING;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private FeedbackVisibility visibility = FeedbackVisibility.PUBLIC;

    @Column(columnDefinition = "TEXT")
    private String reply;

    @Column(name = "create_time", nullable = false)
    private LocalDateTime createTime;

    @Column(name = "reply_time")
    private LocalDateTime replyTime;

    @PrePersist
    public void prePersist() {
        if (createTime == null) createTime = LocalDateTime.now();
    }
}
