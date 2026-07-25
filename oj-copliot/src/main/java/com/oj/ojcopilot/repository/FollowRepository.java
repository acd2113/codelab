package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Follow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface FollowRepository extends JpaRepository<Follow, Integer> {
    Page<Follow> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);
    Page<Follow> findByFollowedUserIdOrderByCreateTimeDesc(Integer followedUserId, Pageable pageable);
    boolean existsByUserIdAndFollowedUserId(Integer userId, Integer followedUserId);
    Page<Follow> findByFollowedUserId(Integer followedUserId, Pageable pageable);
    long countByUserId(Integer userId);
    long countByFollowedUserId(Integer followedUserId);
    @Transactional
    void deleteByUserIdAndFollowedUserId(Integer userId, Integer followedUserId);
}
