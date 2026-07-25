package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Integer> {
    Page<Comment> findByPostIdOrderByCreateTimeAsc(Integer postId, Pageable pageable);
    Page<Comment> findByPostIdAndParentId(Integer postId, Integer parentId, Pageable pageable);
    List<Comment> findByPostIdAndParentIdNot(Integer postId, Integer parentId);
    List<Comment> findByParentIdOrderByCreateTimeAsc(Integer parentId);
    int countByPostId(Integer postId);
    List<Comment> findByContentContaining(String keyword);
    Page<Comment> findAllByOrderByCreateTimeDesc(Pageable pageable);
    Page<Comment> findByContentContaining(String keyword, Pageable pageable);
    @Modifying
    @Transactional
    void deleteByPostId(Integer postId);

    /** 原子递增点赞数（消除 read-modify-write 竞态） */
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Comment c SET c.likeCount = c.likeCount + 1 WHERE c.id = :id")
    int incrementLikeCount(@Param("id") Integer id);

    /** 原子递减点赞数（消除 read-modify-write 竞态） */
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Comment c SET c.likeCount = c.likeCount - 1 WHERE c.id = :id AND c.likeCount > 0")
    int decrementLikeCount(@Param("id") Integer id);
}
