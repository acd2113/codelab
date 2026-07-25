package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ResourceBookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

public interface ResourceBookmarkRepository extends JpaRepository<ResourceBookmark, Integer> {
    boolean existsByUserIdAndResourceId(Integer userId, Integer resourceId);
    @Transactional
    void deleteByUserIdAndResourceId(Integer userId, Integer resourceId);
    Page<ResourceBookmark> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);
    long countByResourceId(Integer resourceId);
    @Transactional
    void deleteByResourceId(Integer resourceId);
}
