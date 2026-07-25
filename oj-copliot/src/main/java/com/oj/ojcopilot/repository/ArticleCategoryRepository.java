package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ArticleCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 文章分类数据访问层
 */
@Repository
public interface ArticleCategoryRepository extends JpaRepository<ArticleCategory, Integer> {

    /** 按排序序号升序获取所有分类 */
    List<ArticleCategory> findAllByOrderBySortOrderAsc();

    /** 按父分类ID获取子分类，按排序序号升序 */
    List<ArticleCategory> findByParentIdOrderBySortOrderAsc(Integer parentId);

    /** 统计某父分类下的子分类数量 */
    long countByParentId(Integer parentId);
}
