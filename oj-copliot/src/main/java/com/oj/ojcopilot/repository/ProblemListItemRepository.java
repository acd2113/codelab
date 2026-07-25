package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ProblemListItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Repository
public interface ProblemListItemRepository extends JpaRepository<ProblemListItem, Integer> {
    List<ProblemListItem> findByListIdOrderBySortOrderAscAddedTimeDesc(Integer listId);
    boolean existsByListIdAndProblemId(Integer listId, Integer problemId);
    @Transactional
    void deleteByListIdAndProblemId(Integer listId, Integer problemId);
    int countByListId(Integer listId);
    @Transactional
    void deleteByListId(Integer listId);
}
