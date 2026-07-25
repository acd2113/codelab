package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.ResourceService;
import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/resource")
public class ResourceController {

    @Autowired private ResourceService resourceService;
    @Autowired private ResourceRepository resourceRepository;
    @Autowired private ResourceCategoryRepository resourceCategoryRepository;
    @Autowired private ResourceBookmarkRepository bookmarkRepository;
    @Autowired private UserRepository userRepository;

    /** 浏览防刷：key="ip:resourceId"，60秒内同IP不重复计数 */
    private final ConcurrentHashMap<String, LocalDateTime> viewCache = new ConcurrentHashMap<>();

    /** 下载防刷：key="ip_or_userId:resourceId"，60秒内同IP/用户不重复计数 */
    private final ConcurrentHashMap<String, LocalDateTime> downloadCache = new ConcurrentHashMap<>();

    /** LOW-9: 定时清理过期条目（每10分钟，超过10000条清空重建） */
    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 600_000)
    public void evictStaleCacheEntries() {
        if (viewCache.size() > 10_000) viewCache.clear();
        if (downloadCache.size() > 10_000) downloadCache.clear();
    }

    // ==================== 文件夹 ====================

    @GetMapping("/categories")
    public List<Map<String, Object>> getCategories() {
        List<ResourceCategory> all = resourceCategoryRepository.findAllByOrderBySortOrderAsc();
        // Build node map
        java.util.Map<Integer, Map<String, Object>> nodeMap = new java.util.LinkedHashMap<>();
        for (ResourceCategory cat : all) {
            Map<String, Object> node = new HashMap<>();
            node.put("id", cat.getId()); node.put("name", cat.getName());
            node.put("parentId", cat.getParentId()); node.put("sortOrder", cat.getSortOrder());
            node.put("children", new ArrayList<Map<String, Object>>());
            nodeMap.put(cat.getId(), node);
        }
        // Attach children to parents recursively
        List<Map<String, Object>> roots = new ArrayList<>();
        for (ResourceCategory cat : all) {
            Map<String, Object> node = nodeMap.get(cat.getId());
            if (cat.getParentId() != null && cat.getParentId() > 0) {
                Map<String, Object> parent = nodeMap.get(cat.getParentId());
                if (parent != null) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                    children.add(node);
                } else {
                    roots.add(node);
                }
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    // ==================== 列表 ====================

    /** GET /resource/list — 分页资料列表 */
    @GetMapping("/list")
    public Map<String, Object> listResources(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            @RequestParam(required = false) String categoryId,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(required = false) String tag,
            HttpServletRequest request) {

        List<Integer> catIds = null;
        if (categoryId != null && !categoryId.isEmpty()) {
            catIds = new ArrayList<>();
            for (String s : categoryId.split(",")) {
                try { catIds.add(Integer.valueOf(s.trim())); } catch (NumberFormatException ignored) {}
            }
        }
        Map<String, Object> result = resourceService.listResources(page, size, catIds, sort, tag);
        @SuppressWarnings("unchecked")
        List<Resource> resources = (List<Resource>) result.get("resources");

        Integer currentUserId = tryGetUserId(request);

        List<Map<String, Object>> enriched = resources.stream().map(r -> {
            Map<String, Object> m = resourceToMap(r);
            User u = userRepository.findById(r.getUserId()).orElse(null);
            m.put("author", authorMap(u, r.getUserId()));
            if (r.getCategoryId() != null) {
                ResourceCategory cat = resourceCategoryRepository.findById(r.getCategoryId()).orElse(null);
                m.put("categoryName", cat != null ? cat.getName() : null);
            } else { m.put("categoryName", null); }
            if (currentUserId != null) {
                m.put("bookmarked", bookmarkRepository.existsByUserIdAndResourceId(currentUserId, r.getId()));
            }
            return m;
        }).collect(Collectors.toList());

        result.put("resources", enriched);
        return result;
    }

    // ==================== 详情 ====================

    /** GET /resource/{id} — 资料详情，浏览防刷 */
    @GetMapping("/{id}")
    public Map<String, Object> getResource(@PathVariable Integer id, HttpServletRequest request) {
        Resource r = resourceService.findById(id);
        if (r == null) return Map.of("error", "资料不存在");
        if (r.getStatus() == ResourceStatus.HIDDEN) return Map.of("error", "资料已隐藏");

        String ip = getClientIp(request);
        String cacheKey = ip + ":" + id;
        LocalDateTime lastView = viewCache.get(cacheKey);
        boolean shouldIncrement = (lastView == null ||
                java.time.Duration.between(lastView, LocalDateTime.now()).getSeconds() >= 60);
        if (shouldIncrement) {
            r.setViewCount((r.getViewCount() == null ? 0 : r.getViewCount()) + 1);
            resourceRepository.save(r);
            viewCache.put(cacheKey, LocalDateTime.now());
        }

        Integer currentUserId = tryGetUserId(request);
        Map<String, Object> m = resourceToMap(r);
        User u = userRepository.findById(r.getUserId()).orElse(null);
        m.put("author", authorMap(u, r.getUserId()));
        // 分类详情
        if (r.getCategoryId() != null) {
            ResourceCategory cat = resourceCategoryRepository.findById(r.getCategoryId()).orElse(null);
            Map<String, Object> catMap = new HashMap<>();
            catMap.put("id", cat != null ? cat.getId() : null);
            catMap.put("name", cat != null ? cat.getName() : null);
            catMap.put("parentId", cat != null ? cat.getParentId() : null);
            if (cat != null && cat.getParentId() != null && cat.getParentId() > 0) {
                ResourceCategory parent = resourceCategoryRepository.findById(cat.getParentId()).orElse(null);
                catMap.put("parentName", parent != null ? parent.getName() : null);
            } else {
                catMap.put("parentName", null);
            }
            m.put("category", catMap);
        } else {
            m.put("category", null);
        }
        if (currentUserId != null) {
            m.put("bookmarked", bookmarkRepository.existsByUserIdAndResourceId(currentUserId, r.getId()));
        } else {
            m.put("bookmarked", false);
        }
        return m;
    }

    // ==================== 搜索 ====================

    /** GET /resource/search — 关键词搜索 */
    @GetMapping("/search")
    public Map<String, Object> searchResources(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size) {
        Map<String, Object> result = resourceService.searchResources(keyword, page, size);
        @SuppressWarnings("unchecked")
        List<Resource> resources = (List<Resource>) result.get("resources");
        List<Map<String, Object>> enriched = resources.stream().map(r -> {
            Map<String, Object> m = resourceToMap(r);
            User u = userRepository.findById(r.getUserId()).orElse(null);
            m.put("author", authorMap(u, r.getUserId()));
            return m;
        }).collect(Collectors.toList());
        result.put("resources", enriched);
        return result;
    }

    // ==================== 标签云 ====================

    /** GET /resource/tags — 标签云 */
    @GetMapping("/tags")
    public Map<String, Object> getTagCloud() {
        return Map.of("tags", resourceService.getTagCloud());
    }

    // ==================== 排行榜 ====================

    /** GET /resource/ranking — 收藏榜 / 热门榜 */
    @GetMapping("/ranking")
    public List<Map<String, Object>> ranking(
            @RequestParam(defaultValue = "48h") String period,
            @RequestParam(defaultValue = "6") Integer limit) {
        java.time.LocalDateTime since;
        if ("10d".equals(period)) {
            since = java.time.LocalDateTime.now().minusDays(10);
        } else {
            since = java.time.LocalDateTime.now().minusHours(48);
        }
        List<Resource> resources;
        if ("10d".equals(period)) {
            resources = resourceRepository.findTopHot(PageRequest.of(0, limit)).getContent();
        } else {
            resources = resourceRepository
                    .findByStatusAndCreateTimeAfterOrderByBookmarkCountDesc(
                            ResourceStatus.PUBLISHED, since, PageRequest.of(0, limit)).getContent();
        }
        return resources.stream().map(r -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("title", r.getTitle());
            m.put("viewCount", r.getViewCount());
            m.put("bookmarkCount", r.getBookmarkCount());
            return m;
        }).collect(Collectors.toList());
    }

    // ==================== 下载 ====================

    /** POST /resource/{id}/download — 返回资源URL并+1下载计数（60秒同IP/用户防刷） */
    @PostMapping("/{id}/download")
    public Map<String, Object> download(@PathVariable Integer id, HttpServletRequest request) {
        Resource r = resourceService.findById(id);
        if (r == null) return Map.of("error", "资料不存在");
        if (r.getStatus() == ResourceStatus.HIDDEN) return Map.of("error", "资料已隐藏");

        // 防刷：60秒内同一IP或用户只计一次
        Integer userId = tryGetUserId(request);
        String key = (userId != null ? "u:" + userId : "ip:" + getClientIp(request)) + ":" + id;
        LocalDateTime lastDownload = downloadCache.get(key);
        boolean shouldIncrement = (lastDownload == null ||
                java.time.Duration.between(lastDownload, LocalDateTime.now()).getSeconds() >= 60);
        if (shouldIncrement) {
            r.setDownloadCount((r.getDownloadCount() == null ? 0 : r.getDownloadCount()) + 1);
            resourceRepository.save(r);
            downloadCache.put(key, LocalDateTime.now());
        }

        Map<String, Object> result = new HashMap<>();
        result.put("url", r.getUrl());
        result.put("title", r.getTitle());
        result.put("downloadCount", r.getDownloadCount());
        return result;
    }

    // ==================== 收藏 ====================

    /** POST /resource/{id}/bookmark — 收藏toggle */
    @Transactional
    @PostMapping("/{id}/bookmark")
    public Map<String, Object> toggleBookmark(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Resource r = resourceService.findById(id);
        if (r == null) return Map.of("error", "资料不存在");

        boolean alreadyBookmarked = bookmarkRepository.existsByUserIdAndResourceId(userId, id);
        if (alreadyBookmarked) {
            bookmarkRepository.deleteByUserIdAndResourceId(userId, id);
            resourceRepository.decrementBookmarkCount(id); // 原子递减，消除竞态
        } else {
            ResourceBookmark bookmark = new ResourceBookmark();
            bookmark.setUserId(userId); bookmark.setResourceId(id);
            try { bookmarkRepository.save(bookmark); resourceRepository.incrementBookmarkCount(id); }
            catch (DataIntegrityViolationException e) { /* 并发重复 */ }
        }
        // 重新读取最新计数
        r = resourceService.findById(id);
        return Map.of("bookmarked", !alreadyBookmarked, "bookmarkCount", r.getBookmarkCount());
    }

    /** GET /resource/bookmarks — 我的收藏 */
    @GetMapping("/bookmarks")
    public Map<String, Object> myBookmarks(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            HttpServletRequest request) {
        Integer userId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);
        var bookmarkPage = bookmarkRepository.findByUserIdOrderByCreateTimeDesc(userId, pageable);

        List<Integer> resourceIds = bookmarkPage.getContent().stream()
                .map(ResourceBookmark::getResourceId).collect(Collectors.toList());
        List<Resource> resources = resourceRepository.findAllById(resourceIds);
        Map<Integer, Resource> resourceMap = resources.stream()
                .collect(Collectors.toMap(Resource::getId, r -> r));

        List<Map<String, Object>> enriched = bookmarkPage.getContent().stream().map(bm -> {
            Resource r = resourceMap.get(bm.getResourceId());
            if (r == null) return null;
            Map<String, Object> m = resourceToMap(r);
            User u = userRepository.findById(r.getUserId()).orElse(null);
            m.put("author", authorMap(u, r.getUserId()));
            m.put("bookmarkedAt", bm.getCreateTime());
            return m;
        }).filter(Objects::nonNull).collect(Collectors.toList());

        return Map.of("resources", enriched, "total", bookmarkPage.getTotalElements(),
                "pages", bookmarkPage.getTotalPages());
    }

    // ==================== 工具方法 ====================

    private Map<String, Object> resourceToMap(Resource r) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", r.getId()); m.put("userId", r.getUserId());
        m.put("title", r.getTitle()); m.put("url", r.getUrl());
        m.put("summary", r.getSummary()); m.put("content", r.getContent()); m.put("coverImage", r.getCoverImage());
        m.put("tags", r.getTags()); m.put("categoryId", r.getCategoryId());
        m.put("resourceType", r.getResourceType() != null ? r.getResourceType().name() : null);
        m.put("source", r.getSource()); m.put("status", r.getStatus() != null ? r.getStatus().name() : null);
        m.put("viewCount", r.getViewCount()); m.put("bookmarkCount", r.getBookmarkCount());
        m.put("downloadCount", r.getDownloadCount());
        m.put("createTime", r.getCreateTime()); m.put("updateTime", r.getUpdateTime());
        return m;
    }

    private Map<String, Object> authorMap(User u, Integer userId) {
        Map<String, Object> author = new HashMap<>();
        author.put("userId", userId);
        author.put("username", u != null ? u.getAccount() : ("用户" + userId));
        author.put("avatar", u != null ? u.getAvatar() : null);
        return author;
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    private Integer tryGetUserId(HttpServletRequest request) {
        try { return (Integer) request.getAttribute("currentUserId"); }
        catch (Exception e) { return null; }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip))
            ip = request.getHeader("X-Real-IP");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip))
            ip = request.getRemoteAddr();
        return ip != null ? ip : "unknown";
    }
}
