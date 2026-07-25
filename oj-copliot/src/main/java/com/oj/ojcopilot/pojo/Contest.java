package com.oj.ojcopilot.pojo;

import com.oj.ojcopilot.enums.ContestType;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Data
@NoArgsConstructor
@Entity
@Table(name = "contest")
public class Contest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "duration")
    private Integer duration; // minutes

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private ContestStatus status; // UPCOMING, RUNNING, ENDED

    @Enumerated(EnumType.STRING)
    @Column(name = "type")
    private ContestType type = ContestType.PUBLIC;

    @Enumerated(EnumType.STRING)
    @Column(name = "format")
    private ContestFormat format = ContestFormat.ACM; // ACM, OI

    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "create_time")
    private LocalDateTime createTime;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createTime == null) createTime = now;
        if (updatedAt == null) updatedAt = now;
        if (status == null) {
            if (endTime != null && now.isAfter(endTime)) status = ContestStatus.ENDED;
            else if (startTime != null && now.isBefore(startTime)) status = ContestStatus.UPCOMING;
            else status = ContestStatus.RUNNING;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
