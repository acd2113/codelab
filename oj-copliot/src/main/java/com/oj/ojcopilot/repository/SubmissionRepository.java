package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubmissionRepository extends JpaRepository<Submission, Integer> {
    List<Submission> findByUserIdOrderBySubmitTimeDesc(Integer userId);
    Optional<Submission> findTopByUserIdOrderBySubmitTimeDesc(Integer userId);
    Page<Submission> findByUserId(Integer userId, Pageable pageable);
    Page<Submission> findByUserIdAndProblemId(Integer userId, Integer problemId, Pageable pageable);
    List<Submission> findByProblemIdOrderBySubmitTimeDesc(Integer problemId);
    long countByStatus(SubmissionStatus status);
    long countByProblemId(Integer problemId);
    long countByProblemIdAndStatus(Integer problemId, SubmissionStatus status);

    @Query(value = "SELECT DATE(submit_time) as date, COUNT(*) as count FROM submission WHERE user_id = ?1 GROUP BY DATE(submit_time) ORDER BY date", nativeQuery = true)
    List<Object[]> countDailyByUserId(Integer userId);

    List<Submission> findByContestId(Integer contestId);
    List<Submission> findByStatusOrderBySubmitTimeDesc(SubmissionStatus status);
    List<Submission> findAllByOrderBySubmitTimeDesc();
    Page<Submission> findAllByOrderBySubmitTimeDesc(Pageable pageable);

    /** H-RES-3: 聚合查询 — 每题提交总数+AC数，避免N+1全表扫描 */
    @Query("SELECT s.problemId, COUNT(s), SUM(CASE WHEN s.status = com.oj.ojcopilot.pojo.SubmissionStatus.AC THEN 1 ELSE 0 END) " +
           "FROM Submission s GROUP BY s.problemId")
    List<Object[]> countByProblemAggregated();

    @Query(value = "SELECT DATE(submit_time) as date, COUNT(*) as count FROM submission GROUP BY DATE(submit_time) ORDER BY date DESC LIMIT 30", nativeQuery = true)
    List<Object[]> countDailyAll();

    long countBySubmitTimeAfter(LocalDateTime dateTime);

    /** C5: 去重用户统计 — 替代全表加载 */
    @Query("SELECT COUNT(DISTINCT s.userId) FROM Submission s WHERE s.problemId = ?1")
    long countDistinctUserByProblemId(Integer problemId);
    @Query("SELECT COUNT(DISTINCT s.userId) FROM Submission s WHERE s.problemId = ?1 AND s.status = ?2")
    long countDistinctUserByProblemIdAndStatus(Integer problemId, SubmissionStatus status);

    /** F56: 查询多个用户的AC提交，按时间倒序 */
    Page<Submission> findByUserIdInAndStatusOrderBySubmitTimeDesc(List<Integer> userIds, SubmissionStatus status, Pageable pageable);

    @Transactional
    void deleteByProblemId(Integer problemId);
    @Transactional
    void deleteByContestId(Integer contestId);

    // F47: 每题用户统计 — 最佳用时/内存/尝试次数
    @Query(value = "SELECT MIN(s.total_time) as best_time, MIN(s.used_memory) as best_memory, " +
            "COUNT(*) as attempts, COUNT(CASE WHEN s.status = 'AC' THEN 1 END) as ac_count, " +
            "MIN(s.submit_time) as first_ac_time " +
            "FROM submission s WHERE s.user_id = ?1 AND s.problem_id = ?2 AND s.status IN ('AC','WA','TLE','MLE','RE')",
            nativeQuery = true)
    Object[] findUserProblemStats(Integer userId, Integer problemId);
}
