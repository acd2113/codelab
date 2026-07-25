package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ProblemVersion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

public interface ProblemVersionRepository extends JpaRepository<ProblemVersion, Integer> {

    /** 按题目ID查询版本列表，最新在前 */
    Page<ProblemVersion> findByProblemIdOrderByVersionDesc(Integer problemId, Pageable pageable);

    /** 删除指定题目除保留版本外的旧版本 */
    @Modifying
    @Transactional
    @Query("DELETE FROM ProblemVersion v WHERE v.problemId = ?1 AND v.id NOT IN ?2")
    void deleteOldVersions(Integer problemId, List<Integer> keptVersionIds);
}
