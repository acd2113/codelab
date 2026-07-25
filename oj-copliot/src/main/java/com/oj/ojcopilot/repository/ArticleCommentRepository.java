package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ArticleComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文章评论数据访问层
 */
@Repository
public interface ArticleCommentRepository extends JpaRepository<ArticleComment, Integer> {

    /** 按文章ID获取评论，按创建时间升序（旧评论在前） */
    List<ArticleComment> findByArticleIdOrderByCreateTimeAsc(Integer articleId);

    Page<ArticleComment> findByArticleIdOrderByCreateTimeAsc(Integer articleId, Pageable pageable);
    Page<ArticleComment> findByArticleIdOrderByCreateTimeDesc(Integer articleId, Pageable pageable);
    Page<ArticleComment> findByArticleIdAndParentIdOrderByCreateTimeDesc(Integer articleId, Integer parentId, Pageable pageable);
    List<ArticleComment> findByArticleIdAndParentIdNot(Integer articleId, Integer parentId);
    List<ArticleComment> findByContentContaining(String keyword);
    Page<ArticleComment> findAllByOrderByCreateTimeDesc(Pageable pageable);
    Page<ArticleComment> findByContentContaining(String keyword, Pageable pageable);

    /** 统计某文章的评论数 */
    long countByArticleId(Integer articleId);

    /** 删除某文章的所有评论 */
    @Transactional
    void deleteByArticleId(Integer articleId);

    /** 查询用户最近的评论，按时间倒序 */
    org.springframework.data.domain.Page<ArticleComment> findByUserIdOrderByCreateTimeDesc(Integer userId, org.springframework.data.domain.Pageable pageable);

    /** 统计某用户的评论涉及的唯一文章数 */
    @org.springframework.data.jpa.repository.Query("SELECT COUNT(DISTINCT c.articleId) FROM ArticleComment c WHERE c.userId = ?1")
    long countDistinctArticleIdsByUserId(Integer userId);
}
