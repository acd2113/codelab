package com.oj.ojcopilot.pojo;

import com.oj.ojcopilot.enums.JudgeMode;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@Entity
@Table(name = "test_case")
public class TestCase {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "problem_id", nullable = false)
    private Integer problemId;

    @Column(name = "input_data", columnDefinition = "LONGTEXT", nullable = false)
    private String inputData;

    @Column(name = "output_data", columnDefinition = "LONGTEXT", nullable = false)
    private String outputData;

    @Column(name = "is_show", nullable = false)
    private Boolean isShow = true;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    /** 判题模式：STANDARD（精确比对，默认）或 SPJ（自定义判题） */
    @Enumerated(EnumType.STRING)
    @Column(name = "judge_mode", length = 20, nullable = false)
    private JudgeMode judgeMode = JudgeMode.STANDARD;

    /** SPJ 判题程序源码（C++/Python），仅 judgeMode=SPJ 时使用 */
    @Column(name = "spj_code", columnDefinition = "TEXT")
    private String spjCode;

    /** OI 模式单测试点分值，0 或 null 表示 ACM 模式（只看对错），>0 时按通过测试点累计总分 */
    @Column(name = "score")
    private Integer score = 0;

    /** 样例说明文字，用于在前端展示样例时提供额外解释 */
    @Column(name = "explanation", length = 1000)
    private String explanation;
}
