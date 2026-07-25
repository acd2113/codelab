package com.oj.ojcopilot.pojo;

import com.oj.ojcopilot.enums.Language;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Data
@NoArgsConstructor
@Entity
@Table(name = "submission")
public class Submission {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "problem_id", nullable = false)
    private Integer problemId;

    @Column(name = "contest_id")
    private Integer contestId;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Convert(converter = com.oj.ojcopilot.enums.LanguageConverter.class)
    @Column(nullable = false)
    private Language language;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubmissionStatus status;

    @Column(name = "judged_cases")
    private Integer judgedCases;

    @Column(name = "total_cases")
    private Integer totalCases;

    @Column(name = "test_case_result", columnDefinition = "LONGTEXT")
    private String testCaseResult;

    @Column(name = "total_time")
    private Integer totalTime;

    @Column(name = "used_memory")
    private Integer usedMemory;

    @Column(name = "error_info", columnDefinition = "LONGTEXT")
    private String errorInfo;

    @Column(name = "submit_time")
    private LocalDateTime submitTime;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String code;

    @Column(nullable = false)
    private boolean practice = false; // 练习模式提交（不参与排名）

    /** OI 模式总分（ACM 模式为 0），由判题时根据通过测试点累加 */
    @Column(name = "score")
    private Integer score = 0;

    @PrePersist
    public void prePersist() {
        if (submitTime == null) submitTime = LocalDateTime.now();
    }
}
