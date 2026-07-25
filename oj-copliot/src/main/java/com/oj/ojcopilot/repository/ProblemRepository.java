package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Problem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ProblemRepository extends JpaRepository<Problem, Integer> {
    Problem findByTitle(String title);
    List<Problem> findByUserIdOrderByCreateTimeDesc(Integer userId);

    List<Problem> findByTitleContainingIgnoreCase(String keyword);
    List<Problem> findByUserId(Integer userId);

    @Query("SELECT p.id FROM Problem p")
    List<Integer> findAllIds();

    long countByCreateTimeAfter(LocalDateTime dateTime);

    @Query(value = "SELECT * FROM problem WHERE MATCH(title, description, input_desc, output_desc, tags) AGAINST(?1 IN BOOLEAN MODE)", nativeQuery = true)
    List<Problem> searchFulltext(String keyword);

    /** F42: 难度范围查询 */
    @Query("SELECT p FROM Problem p WHERE p.difficulty IS NOT NULL")
    List<Problem> findByDifficultyNotNull();

    /** C5: 提取所有非空 tags — 替代全表加载 */
    @Query(value = "SELECT DISTINCT TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(p.tags, ',', n.n), ',', -1)) AS tag " +
            "FROM problem p " +
            "JOIN (SELECT 1 AS n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5) n " +
            "ON CHAR_LENGTH(p.tags) - CHAR_LENGTH(REPLACE(p.tags, ',', '')) >= n.n - 1 " +
            "WHERE p.tags IS NOT NULL AND p.tags != ''", nativeQuery = true)
    List<String> findDistinctTags();
}
