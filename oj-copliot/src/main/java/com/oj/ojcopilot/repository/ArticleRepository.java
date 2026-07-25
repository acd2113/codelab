package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Article;
import com.oj.ojcopilot.pojo.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 文章数据访问层
 * 支持全文搜索、热门排序、标签聚合等功能
 */
@Repository
public interface ArticleRepository extends JpaRepository<Article, Integer> {

    /** 按状态分页查询文章，按创建时间降序 */
    Page<Article> findByStatusOrderByCreateTimeDesc(ArticleStatus status, Pageable pageable);

    /** 按状态和分类分页查询文章，按创建时间降序 */
    Page<Article> findByStatusAndCategoryIdOrderByCreateTimeDesc(ArticleStatus status, Integer categoryId, Pageable pageable);

    /** 按作者ID分页查询文章，按创建时间降序 */
    Page<Article> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);

    /** 按作者ID和状态分页查询文章，按创建时间降序 */
    Page<Article> findByUserIdAndStatusOrderByCreateTimeDesc(Integer userId, ArticleStatus status, Pageable pageable);

    /** 全文搜索文章（需要 MySQL FULLTEXT INDEX） */
    @Query(value = "SELECT * FROM article WHERE MATCH(title, summary, content, tags) AGAINST(?1 IN BOOLEAN MODE) AND status = 'PUBLISHED'", nativeQuery = true)
    Page<Article> searchFulltext(@Param("keyword") String keyword, Pageable pageable);

    /** 按标签模糊匹配（需要文章标签包含指定tag） */
    Page<Article> findByStatusAndTagsContainingOrderByCreateTimeDesc(ArticleStatus status, String tag, Pageable pageable);

    /** 按分类和标签模糊匹配 */
    Page<Article> findByStatusAndCategoryIdAndTagsContainingOrderByCreateTimeDesc(ArticleStatus status, Integer categoryId, String tag, Pageable pageable);

    /** 热门文章：按点赞数+评论数+收藏数+浏览数综合排序 */
    @Query("SELECT a FROM Article a WHERE a.status = 'PUBLISHED' ORDER BY (a.likeCount + a.commentCount + a.bookmarkCount + a.viewCount / 10) DESC")
    Page<Article> findTopHot(Pageable pageable);

    /** 排行榜：按时间段+状态筛选，按阅读量降序 */
    Page<Article> findByStatusAndCreateTimeAfterOrderByViewCountDesc(ArticleStatus status, java.time.LocalDateTime createTime, Pageable pageable);

    /** 收藏榜：按时间段+状态筛选，按收藏数降序 */
    Page<Article> findByStatusAndCreateTimeAfterOrderByBookmarkCountDesc(ArticleStatus status, java.time.LocalDateTime createTime, Pageable pageable);

    /** 定时发布：查询到期且状态为SCHEDULED的文章 */
    List<Article> findByStatusAndScheduledPublishTimeBefore(ArticleStatus status, java.time.LocalDateTime time);

    /** 关注用户的文章（按作者ID列表） */
    @Query("SELECT a FROM Article a WHERE a.status = 'PUBLISHED' AND a.userId IN :userIds ORDER BY a.createTime DESC")
    Page<Article> findByUserIdsOrderByCreateTimeDesc(@Param("userIds") List<Integer> userIds, Pageable pageable);

    /** 聚合所有文章的标签并去重 */
    @Query(value = "SELECT DISTINCT SUBSTRING_INDEX(SUBSTRING_INDEX(tags, ',', numbers.n), ',', -1) AS tag " +
                   "FROM article JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 " +
                   "UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9 UNION SELECT 10 " +
                   "UNION SELECT 11 UNION SELECT 12 UNION SELECT 13 UNION SELECT 14 UNION SELECT 15 " +
                   "UNION SELECT 16 UNION SELECT 17 UNION SELECT 18 UNION SELECT 19 UNION SELECT 20) numbers " +
                   "ON CHAR_LENGTH(tags) - CHAR_LENGTH(REPLACE(tags, ',', '')) >= numbers.n - 1 " +
                   "WHERE tags IS NOT NULL AND tags != ''", nativeQuery = true)
    List<String> findAllTags();

    /** 聚合作者统计数据：文章数、总阅读量、总点赞数（仅PUBLISHED状态） */
    @Query("SELECT COUNT(a), COALESCE(SUM(a.viewCount), 0), COALESCE(SUM(a.likeCount), 0) FROM Article a WHERE a.userId = :userId AND a.status = 'PUBLISHED'")
    List<Object[]> aggregateAuthorStats(@Param("userId") Integer userId);

    /** F56: 查询多个用户的已发布文章，按时间倒序 */
    Page<Article> findByUserIdInAndStatusOrderByCreateTimeDesc(List<Integer> userIds, ArticleStatus status, Pageable pageable);

    /** 按状态分页查询文章（用于审核队列） */
    Page<Article> findByStatus(ArticleStatus status, Pageable pageable);

    /** 按系列ID查询已发布文章，按创建时间升序 */
    Page<Article> findBySeriesIdAndStatusOrderByCreateTimeAsc(Integer seriesId, ArticleStatus status, Pageable pageable);

    /** 按系列ID和状态分页查询文章（用于list的seriesId筛选） */
    Page<Article> findBySeriesIdAndStatusOrderByCreateTimeDesc(Integer seriesId, ArticleStatus status, Pageable pageable);

    /** 查询同系列中指定文章的前一篇（创建时间更早的最近一篇） */
    @Query("SELECT a FROM Article a WHERE a.seriesId = :seriesId AND a.status = 'PUBLISHED' AND a.createTime < :createTime ORDER BY a.createTime DESC")
    List<Article> findPrevInSeries(@Param("seriesId") Integer seriesId, @Param("createTime") java.time.LocalDateTime createTime, Pageable pageable);

    /** 查询同系列中指定文章的后一篇（创建时间更晚的最近一篇） */
    @Query("SELECT a FROM Article a WHERE a.seriesId = :seriesId AND a.status = 'PUBLISHED' AND a.createTime > :createTime ORDER BY a.createTime ASC")
    List<Article> findNextInSeries(@Param("seriesId") Integer seriesId, @Param("createTime") java.time.LocalDateTime createTime, Pageable pageable);

    // ===== B31: 原子计数操作（消除并发竞态）=====
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Article a SET a.likeCount = a.likeCount + 1 WHERE a.id = :id")
    int incrementLikeCount(@Param("id") Integer id);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Article a SET a.likeCount = a.likeCount - 1 WHERE a.id = :id AND a.likeCount > 0")
    int decrementLikeCount(@Param("id") Integer id);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Article a SET a.bookmarkCount = a.bookmarkCount + 1 WHERE a.id = :id")
    int incrementBookmarkCount(@Param("id") Integer id);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Article a SET a.bookmarkCount = a.bookmarkCount - 1 WHERE a.id = :id AND a.bookmarkCount > 0")
    int decrementBookmarkCount(@Param("id") Integer id);
}
