package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Resource;
import com.oj.ojcopilot.pojo.ResourceStatus;
import com.oj.ojcopilot.repository.ResourceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ResourceService_imp implements ResourceService {

    @Autowired
    private ResourceRepository resourceRepository;
    @Autowired
    private com.oj.ojcopilot.repository.ResourceCategoryRepository categoryRepository;

    // 收集所有子孙分类ID（含循环检测）
    private List<Integer> collectDescendantIds(Integer categoryId) {
        List<Integer> ids = new ArrayList<>();
        Set<Integer> visited = new java.util.HashSet<>();
        collectDescendantIds(categoryId, ids, visited);
        return ids;
    }
    private void collectDescendantIds(Integer categoryId, List<Integer> ids, Set<Integer> visited) {
        if (categoryId == null || !visited.add(categoryId)) return;
        ids.add(categoryId);
        List<com.oj.ojcopilot.pojo.ResourceCategory> children = categoryRepository.findByParentIdOrderBySortOrderAsc(categoryId);
        for (var child : children) collectDescendantIds(child.getId(), ids, visited);
    }

    @Override
    @Transactional
    public Resource createResource(Resource resource) {
        if (resource.getStatus() == null) resource.setStatus(ResourceStatus.PUBLISHED);
        if (resource.getViewCount() == null) resource.setViewCount(0);
        if (resource.getBookmarkCount() == null) resource.setBookmarkCount(0);
        if (resource.getDownloadCount() == null) resource.setDownloadCount(0);
        // M27: 路径遍历防护
        if (resource.getUrl() != null && resource.getUrl().contains("..")) {
            throw new IllegalArgumentException("资源 URL 包含非法路径");
        }
        return resourceRepository.save(resource);
    }

    @Override
    @Transactional
    public Resource updateResource(Integer id, Resource updated) {
        Resource existing = resourceRepository.findById(id).orElse(null);
        if (existing == null) return null;
        if (updated.getTitle() != null) existing.setTitle(updated.getTitle());
        if (updated.getUrl() != null) {
            if (updated.getUrl().contains("..")) {
                throw new IllegalArgumentException("资源 URL 包含非法路径");
            }
            existing.setUrl(updated.getUrl());
        }
        if (updated.getSummary() != null) existing.setSummary(updated.getSummary());
        if (updated.getContent() != null) existing.setContent(updated.getContent());
        if (updated.getCoverImage() != null) existing.setCoverImage(updated.getCoverImage());
        if (updated.getTags() != null) existing.setTags(updated.getTags());
        if (updated.getCategoryId() != null) existing.setCategoryId(updated.getCategoryId());
        if (updated.getResourceType() != null) existing.setResourceType(updated.getResourceType());
        if (updated.getSource() != null) existing.setSource(updated.getSource());
        if (updated.getStatus() != null) existing.setStatus(updated.getStatus());
        return resourceRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteResource(Integer id) {
        resourceRepository.deleteById(id);
    }

    @Override
    public Resource findById(Integer id) {
        return resourceRepository.findById(id).orElse(null);
    }

    @Override
    public Map<String, Object> listResources(Integer page, Integer size, List<Integer> categoryIds, String sort, String tag) {
        var pageable = PageRequest.of(page - 1, size);
        List<Integer> catIds = null;
        if (categoryIds != null && !categoryIds.isEmpty()) {
            catIds = new ArrayList<>();
            for (Integer cid : categoryIds) catIds.addAll(collectDescendantIds(cid));
        }
        var resultPage = fetchPage(catIds, sort, tag, pageable);
        Map<String, Object> result = new HashMap<>();
        result.put("resources", resultPage.getContent());
        result.put("total", resultPage.getTotalElements());
        result.put("pages", resultPage.getTotalPages());
        return result;
    }

    private org.springframework.data.domain.Page<Resource> fetchPage(List<Integer> catIds, String sort, String tag, PageRequest pageable) {
        if (tag != null && !tag.isEmpty() && catIds != null)
            return resourceRepository.findByStatusAndCategoryIdInAndTagsContainingOrderByCreateTimeDesc(ResourceStatus.PUBLISHED, catIds, tag, pageable);
        if (tag != null && !tag.isEmpty())
            return resourceRepository.findByStatusAndTagsContainingOrderByCreateTimeDesc(ResourceStatus.PUBLISHED, tag, pageable);
        if (catIds != null)
            return resourceRepository.findByStatusAndCategoryIdInOrderByCreateTimeDesc(ResourceStatus.PUBLISHED, catIds, pageable);
        if ("hot".equals(sort))
            return resourceRepository.findTopHot(pageable);
        return resourceRepository.findByStatusOrderByCreateTimeDesc(ResourceStatus.PUBLISHED, pageable);
    }

    @Override
    public Map<String, Object> searchResources(String keyword, Integer page, Integer size) {
        var pageable = PageRequest.of(page - 1, size);
        var resultPage = resourceRepository.searchByKeyword(keyword, pageable);
        Map<String, Object> result = new HashMap<>();
        result.put("resources", resultPage.getContent());
        result.put("total", resultPage.getTotalElements());
        result.put("pages", resultPage.getTotalPages());
        return result;
    }

    @Override
    public List<String> getTagCloud() {
        return resourceRepository.findAllTags();
    }
}
