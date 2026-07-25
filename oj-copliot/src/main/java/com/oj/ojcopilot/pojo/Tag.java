package com.oj.ojcopilot.pojo;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@Entity
@Table(name = "tag")
public class Tag {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(nullable = false, length = 30)
    private String category; // 算法/数据结构/数学/字符串/图论/竞赛/语言/其他

    @Column(length = 7, columnDefinition = "VARCHAR(7) DEFAULT '#409EFF'")
    private String color; // hex颜色，如 #3B82F6

    @Column(columnDefinition = "VARCHAR(200) DEFAULT ''")
    private String description;
}
