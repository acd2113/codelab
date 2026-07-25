package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@Entity
@Table(name = "contest_registration", uniqueConstraints = {@UniqueConstraint(columnNames = {"user_id", "contest_id"})})
public class ContestRegistration {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "user_id", nullable = false)
    private Integer userId;
    @Column(name = "contest_id", nullable = false)
    private Integer contestId;
    @Column(name = "register_time")
    private LocalDateTime registerTime;
    @PrePersist public void prePersist() { if (registerTime == null) registerTime = LocalDateTime.now(); }
}
