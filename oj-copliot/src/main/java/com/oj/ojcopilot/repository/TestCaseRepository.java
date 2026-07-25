package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.TestCase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface TestCaseRepository extends JpaRepository<TestCase, Integer> {
    List<TestCase> findByProblemIdOrderBySortOrder(Integer problemId);
    List<TestCase> findByProblemIdAndIsShowTrueOrderBySortOrder(Integer problemId);

    @Transactional
    void deleteByProblemId(Integer problemId);
}
