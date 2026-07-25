package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Block;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface BlockRepository extends JpaRepository<Block, Integer> {
    Page<Block> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);

    boolean existsByUserIdAndBlockedUserId(Integer userId, Integer blockedUserId);

    @Transactional
    void deleteByUserIdAndBlockedUserId(Integer userId, Integer blockedUserId);

    long countByUserId(Integer userId);

    /** 查询被我屏蔽的所有用户ID */
    @Query("SELECT b.blockedUserId FROM Block b WHERE b.userId = :userId")
    List<Integer> findBlockedUserIdsByUserId(@Param("userId") Integer userId);

    /** 查询屏蔽了我的所有用户ID */
    @Query("SELECT b.userId FROM Block b WHERE b.blockedUserId = :userId")
    List<Integer> findBlockerUserIdsByBlockedUserId(@Param("userId") Integer userId);
}
