package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ResourceCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ResourceCategoryRepository extends JpaRepository<ResourceCategory, Integer> {
    List<ResourceCategory> findAllByOrderBySortOrderAsc();
    List<ResourceCategory> findByParentIdOrderBySortOrderAsc(Integer parentId);
    long countByParentId(Integer parentId);
}
