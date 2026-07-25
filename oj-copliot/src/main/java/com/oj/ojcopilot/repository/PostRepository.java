package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Post;
import com.oj.ojcopilot.pojo.PostType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Integer> {
    List<Post> findAllByOrderByCreateTimeDesc();
    /** H-RES-5: 分页版本，替代全表加载 */
    Page<Post> findAllByOrderByCreateTimeDesc(Pageable pageable);
    List<Post> findByTypeOrderByCreateTimeDesc(PostType type);
    List<Post> findByProblemIdOrderByCreateTimeDesc(Integer problemId);
    List<Post> findByContestIdOrderByCreateTimeDesc(Integer contestId);
    @Query("SELECT p FROM Post p WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%')) ORDER BY p.createTime DESC")
    List<Post> searchByKeyword(@Param("keyword") String keyword);
    /** H-RES-5: 分页版本 */
    @Query("SELECT p FROM Post p WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(p.content) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<Post> searchByKeyword(@Param("keyword") String keyword, Pageable pageable);

    @Query("SELECT DISTINCT p FROM Post p " +
           "LEFT JOIN Problem pr ON p.problemId = pr.id " +
           "LEFT JOIN Contest c ON p.contestId = c.id " +
           "WHERE (:authorId IS NULL OR p.userId = :authorId) AND " +
           "(:type IS NULL OR p.type = :type) AND " +
           "(:problemId IS NULL OR p.problemId = :problemId) AND " +
           "(:contestId IS NULL OR p.contestId = :contestId) AND " +
           "(:keyword IS NULL OR " +
           "   p.title LIKE %:keyword% OR p.content LIKE %:keyword% OR " +
           "   pr.title LIKE %:keyword% OR c.title LIKE %:keyword%)")
    Page<Post> searchPosts(@Param("type") PostType type,
                           @Param("keyword") String keyword,
                           @Param("authorId") Integer authorId,
                           @Param("problemId") Integer problemId,
                           @Param("contestId") Integer contestId,
                           Pageable pageable);

    long countByCreateTimeAfter(LocalDateTime dateTime);

    /** F56: 查询多个用户的帖子，按时间倒序 */
    @Query("SELECT p FROM Post p WHERE p.userId IN :userIds ORDER BY p.createTime DESC")
    Page<Post> findByUserIdInOrderByCreateTimeDesc(@Param("userIds") List<Integer> userIds, Pageable pageable);

    /** F57: 查询指定组的帖子，按时间倒序 */
    @Query("SELECT p FROM Post p WHERE p.groupId = :groupId ORDER BY p.createTime DESC")
    Page<Post> findByGroupIdOrderByCreateTimeDesc(@Param("groupId") Integer groupId, Pageable pageable);

    /** F57: 搜索帖子时排除组内帖子（仅公开帖子） */
    @Query("SELECT DISTINCT p FROM Post p " +
           "LEFT JOIN Problem pr ON p.problemId = pr.id " +
           "LEFT JOIN Contest c ON p.contestId = c.id " +
           "WHERE p.groupId IS NULL AND " +
           "(:authorId IS NULL OR p.userId = :authorId) AND " +
           "(:type IS NULL OR p.type = :type) AND " +
           "(:problemId IS NULL OR p.problemId = :problemId) AND " +
           "(:contestId IS NULL OR p.contestId = :contestId) AND " +
           "(:keyword IS NULL OR " +
           "   p.title LIKE %:keyword% OR p.content LIKE %:keyword% OR " +
           "   pr.title LIKE %:keyword% OR c.title LIKE %:keyword%)")
    Page<Post> searchPublicPosts(@Param("type") PostType type,
                                  @Param("keyword") String keyword,
                                  @Param("authorId") Integer authorId,
                                  @Param("problemId") Integer problemId,
                                  @Param("contestId") Integer contestId,
                                  Pageable pageable);

    // ===== B31: 原子计数操作（消除并发竞态）=====
    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Post p SET p.likeCount = p.likeCount + 1 WHERE p.id = :id")
    int incrementLikeCount(@Param("id") Integer id);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("UPDATE Post p SET p.likeCount = p.likeCount - 1 WHERE p.id = :id AND p.likeCount > 0")
    int decrementLikeCount(@Param("id") Integer id);
}
