package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@Entity
@Table(name = "problem_list_item", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"list_id", "problem_id"})
})
public class ProblemListItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "list_id", nullable = false)
    private Integer listId;

    @Column(name = "problem_id", nullable = false)
    private Integer problemId;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "added_time", nullable = false)
    private LocalDateTime addedTime;

    @PrePersist
    public void prePersist() {
        if (addedTime == null) addedTime = LocalDateTime.now();
    }
}
