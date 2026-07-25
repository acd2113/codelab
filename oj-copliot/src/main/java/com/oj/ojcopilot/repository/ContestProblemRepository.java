package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ContestProblem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Repository
public interface ContestProblemRepository extends JpaRepository<ContestProblem, Integer> {
    List<ContestProblem> findByContestIdOrderBySortOrder(Integer contestId);
    @Transactional
    void deleteByContestIdAndProblemId(Integer contestId, Integer problemId);

    @Transactional
    void deleteByProblemId(Integer problemId);
    @Transactional
    void deleteByContestId(Integer contestId);
}
