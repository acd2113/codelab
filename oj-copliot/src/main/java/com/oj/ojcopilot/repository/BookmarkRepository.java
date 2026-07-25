package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Bookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookmarkRepository extends JpaRepository<Bookmark, Integer> {
    boolean existsByUserIdAndProblemId(Integer userId, Integer problemId);

    Optional<Bookmark> findByUserIdAndProblemId(Integer userId, Integer problemId);

    List<Bookmark> findByUserIdOrderByCreateTimeDesc(Integer userId);

    @Transactional
    void deleteByUserIdAndProblemId(Integer userId, Integer problemId);

    @Transactional
    void deleteByProblemId(Integer problemId);
}
