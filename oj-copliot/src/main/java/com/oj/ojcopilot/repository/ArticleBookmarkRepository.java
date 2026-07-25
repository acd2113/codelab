package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ArticleBookmark;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/*
 文章收藏数据访问层
 */
@Repository
public interface ArticleBookmarkRepository extends JpaRepository<ArticleBookmark, Integer> {

    /* 检查用户是否已收藏某文章 */
    boolean existsByUserIdAndArticleId(Integer userId, Integer articleId);

    /* 取消收藏 */
    @Transactional
    void deleteByUserIdAndArticleId(Integer userId, Integer articleId);

    /* 删除某文章的所有收藏记录 */
    @Transactional
    void deleteByArticleId(Integer articleId);

    /* 统计某文章的收藏数 */
    long countByArticleId(Integer articleId);

    /* 分页获取用户的收藏列表，按收藏时间降序 */
    Page<ArticleBookmark> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);
}
