package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ArticleLike;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * 文章点赞数据访问层
 */
@Repository
public interface ArticleLikeRepository extends JpaRepository<ArticleLike, Integer> {

    /** 检查用户是否已点赞某文章 */
    boolean existsByUserIdAndArticleId(Integer userId, Integer articleId);

    /** 取消点赞 */
    @Transactional
    void deleteByUserIdAndArticleId(Integer userId, Integer articleId);

    /** 删除某文章的所有点赞记录 */
    @Transactional
    void deleteByArticleId(Integer articleId);

    /** 统计某文章的点赞数 */
    long countByArticleId(Integer articleId);

    /** 查询用户点赞的文章列表，按时间倒序 */
    Page<ArticleLike> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);

    /** 统计某用户点赞的文章数 */
    long countByUserId(Integer userId);
}
