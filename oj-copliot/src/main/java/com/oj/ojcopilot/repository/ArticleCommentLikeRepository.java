package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ArticleCommentLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface ArticleCommentLikeRepository extends JpaRepository<ArticleCommentLike, Integer> {
    boolean existsByUserIdAndCommentId(Integer userId, Integer commentId);

    @Transactional
    void deleteByUserIdAndCommentId(Integer userId, Integer commentId);
}
