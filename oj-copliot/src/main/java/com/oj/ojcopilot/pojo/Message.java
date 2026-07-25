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
@Table(name = "message")
public class Message {
    // senderUserId convention:
    //   -1 = system-generated notification (likes, replies, mentions)
    //   -2 = admin-sent system message
    //   positive int = private message from that user (future)

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "sender_user_id", nullable = false)
    private Integer senderUserId;

    @Column(name = "recipient_user_id", nullable = false)
    private Integer recipientUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageType type; // REPLY, LIKE, MENTION, SYSTEM_ANNOUNCE, PRIVATE_MSG

    @Column(name = "post_id")
    private Integer postId;

    @Column(name = "comment_id")
    private Integer commentId;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "is_read", nullable = false)
    private Boolean isRead = false;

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

    @Transient
    public String getCategory() {
        if (senderUserId != null) {
            if (senderUserId == -1) return "NOTIFICATION";
            if (senderUserId == -2) return "SYSTEM";
        }
        return "PRIVATE";
    }
}
