package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ArticleVersion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

public interface ArticleVersionRepository extends JpaRepository<ArticleVersion, Integer> {

    /** 按文章ID查询版本列表，最新在前 */
    Page<ArticleVersion> findByArticleIdOrderByVersionDesc(Integer articleId, Pageable pageable);

    /** 删除指定文章除保留版本外的旧版本 */
    @Modifying
    @Transactional
    @Query("DELETE FROM ArticleVersion v WHERE v.articleId = ?1 AND v.id NOT IN ?2")
    void deleteOldVersions(Integer articleId, List<Integer> keptVersionIds);
}
