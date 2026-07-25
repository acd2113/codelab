package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ProblemList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ProblemListRepository extends JpaRepository<ProblemList, Integer> {
    List<ProblemList> findByUserIdOrderByCreateTimeDesc(Integer userId);
}
