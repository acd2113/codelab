package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Resource;
import com.oj.ojcopilot.pojo.ResourceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

public interface ResourceRepository extends JpaRepository<Resource, Integer> {

    Page<Resource> findByStatusOrderByCreateTimeDesc(ResourceStatus status, Pageable pageable);
    Page<Resource> findByStatusAndCategoryIdOrderByCreateTimeDesc(ResourceStatus status, Integer categoryId, Pageable pageable);
    Page<Resource> findByStatusAndCategoryIdInOrderByCreateTimeDesc(ResourceStatus status, List<Integer> categoryIds, Pageable pageable);
    Page<Resource> findByStatusAndCategoryIdInAndTagsContainingOrderByCreateTimeDesc(ResourceStatus status, List<Integer> categoryIds, String tag, Pageable pageable);
    Page<Resource> findByUserIdOrderByCreateTimeDesc(Integer userId, Pageable pageable);
    Page<Resource> findByStatusAndTagsContainingOrderByCreateTimeDesc(ResourceStatus status, String tag, Pageable pageable);
    Page<Resource> findByStatusAndCategoryIdAndTagsContainingOrderByCreateTimeDesc(ResourceStatus status, Integer categoryId, String tag, Pageable pageable);

    @Query("SELECT r FROM Resource r WHERE r.status = 'PUBLISHED' AND " +
           "(LOWER(r.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(r.summary) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(r.content) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(r.tags) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY r.createTime DESC")
    Page<Resource> searchByKeyword(@Param("keyword") String keyword, Pageable pageable);

    Page<Resource> findByStatusAndCreateTimeAfterOrderByBookmarkCountDesc(
            ResourceStatus status, java.time.LocalDateTime since, Pageable pageable);

    @Query("SELECT r FROM Resource r WHERE r.status = 'PUBLISHED' " +
           "ORDER BY (r.bookmarkCount + r.viewCount / 10) DESC")
    Page<Resource> findTopHot(Pageable pageable);

    @Query(value = "SELECT DISTINCT TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(tags, ',', n), ',', -1)) AS tag " +
           "FROM resource JOIN (SELECT 1 n UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5 " +
           "UNION SELECT 6 UNION SELECT 7 UNION SELECT 8 UNION SELECT 9 UNION SELECT 10 " +
           "UNION SELECT 11 UNION SELECT 12 UNION SELECT 13 UNION SELECT 14 UNION SELECT 15 " +
           "UNION SELECT 16 UNION SELECT 17 UNION SELECT 18 UNION SELECT 19 UNION SELECT 20) nums " +
           "ON CHAR_LENGTH(tags) - CHAR_LENGTH(REPLACE(tags, ',', '')) >= n - 1 " +
           "WHERE status = 'PUBLISHED' AND tags IS NOT NULL AND tags != ''", nativeQuery = true)
    List<String> findAllTags();

    /** 原子递增收藏数 */
    @Modifying @Transactional
    @Query("UPDATE Resource r SET r.bookmarkCount = r.bookmarkCount + 1 WHERE r.id = :id")
    void incrementBookmarkCount(@Param("id") Integer id);

    /** 原子递减收藏数 */
    @Modifying @Transactional
    @Query("UPDATE Resource r SET r.bookmarkCount = r.bookmarkCount - 1 WHERE r.id = :id AND r.bookmarkCount > 0")
    void decrementBookmarkCount(@Param("id") Integer id);
}
