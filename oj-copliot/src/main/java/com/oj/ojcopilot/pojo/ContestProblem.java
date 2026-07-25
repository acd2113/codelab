package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@Entity
@Table(name = "contest_problem", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"contest_id", "problem_id"})
})
public class ContestProblem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "contest_id", nullable = false)
    private Integer contestId;

    @Column(name = "problem_id", nullable = false)
    private Integer problemId;

    @Column(nullable = false)
    private String alias; // A, B, C...

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;
}
