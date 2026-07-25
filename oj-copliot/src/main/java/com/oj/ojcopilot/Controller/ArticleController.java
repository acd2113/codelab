package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.ArticleService;
import com.oj.ojcopilot.Service.ContentFilterService;
import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.pojo.SysConfig;
import com.oj.ojcopilot.repository.SysConfigRepository;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

// PDF生成
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Chunk;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.draw.LineSeparator;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/article")
public class ArticleController {

    @Autowired private ArticleService articleService;
    @Autowired private ArticleRepository articleRepository;
    @Autowired private ArticleCategoryRepository articleCategoryRepository;
    @Autowired private ArticleCommentRepository articleCommentRepository;
    @Autowired private com.oj.ojcopilot.repository.ArticleCommentLikeRepository articleCommentLikeRepository;
    @Autowired private ArticleLikeRepository articleLikeRepository;
    @Autowired private ArticleBookmarkRepository articleBookmarkRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private com.oj.ojcopilot.repository.FollowRepository followRepository;
    @Autowired private ContentFilterService contentFilterService;
    @Autowired private SysConfigRepository sysConfigRepository;
    @Autowired private OperationLogService logService;
    @Autowired private com.oj.ojcopilot.repository.ArticleVersionRepository articleVersionRepository;

    private static final Logger logger = LoggerFactory.getLogger(ArticleController.class);

    /** 浏览防刷：key="ip:articleId"，60秒内同IP不重复计数 */
    private final ConcurrentHashMap<String, LocalDateTime> viewCache = new ConcurrentHashMap<>();

    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 600_000)
    public void evictStaleViewCache() { if (viewCache.size() > 10_000) viewCache.clear(); }

    // ==================== 分类 ====================

    /** GET /article/categories — 返回两级分类树 [{id, name, children:[...]}] */
    @GetMapping("/categories")
    public List<Map<String, Object>> getCategories() {
        List<ArticleCategory> all = articleCategoryRepository.findAllByOrderBySortOrderAsc();
        // 一级分类
        List<Map<String, Object>> roots = new ArrayList<>();
        for (ArticleCategory cat : all) {
            if (cat.getParentId() == null || cat.getParentId() == 0) {
                Map<String, Object> node = new HashMap<>();
                node.put("id", cat.getId());
                node.put("name", cat.getName());
                node.put("sortOrder", cat.getSortOrder());
                node.put("children", new ArrayList<Map<String, Object>>());
                roots.add(node);
            }
        }
        // 二级分类归入对应 parent
        for (ArticleCategory cat : all) {
            if (cat.getParentId() != null && cat.getParentId() > 0) {
                for (Map<String, Object> root : roots) {
                    if (root.get("id").equals(cat.getParentId())) {
                        Map<String, Object> child = new HashMap<>();
                        child.put("id", cat.getId());
                        child.put("name", cat.getName());
                        child.put("sortOrder", cat.getSortOrder());
                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> children = (List<Map<String, Object>>) root.get("children");
                        children.add(child);
                        break;
                    }
                }
            }
        }
        return roots;
    }

    // ==================== 文章列表 ====================

    /** GET /article/list — 分页文章列表，enrich author + category。可选 userId 筛选作者 */
    @GetMapping("/list")
    public Map<String, Object> listArticles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) Integer seriesId,
            HttpServletRequest request) {

        Map<String, Object> result = articleService.listArticles(page, size, categoryId, sort, tag, userId, seriesId);
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) result.get("articles");

        // 尝试获取当前用户ID（可选登录）
        Integer currentUserId = tryGetUserId(request);

        List<Map<String, Object>> enriched = articles.stream().map(a -> {
            Map<String, Object> m = articleToMap(a);
            // author
            User u = userRepository.findById(a.getUserId()).orElse(null);
            m.put("author", authorMap(u, a.getUserId()));
            // category name
            if (a.getCategoryId() != null) {
                ArticleCategory cat = a.getCategoryId() != null ? articleCategoryRepository.findById(a.getCategoryId()).orElse(null) : null;
                m.put("categoryName", cat != null ? cat.getName() : null);
            } else {
                m.put("categoryName", null);
            }
            // liked / bookmarked
            if (currentUserId != null) {
                m.put("liked", articleLikeRepository.existsByUserIdAndArticleId(currentUserId, a.getId()));
                m.put("bookmarked", articleBookmarkRepository.existsByUserIdAndArticleId(currentUserId, a.getId()));
            }
            return m;
        }).collect(Collectors.toList());

        result.put("articles", enriched);
        return result;
    }

    // ==================== 排行榜（必须在 /{id} 之前） ====================

    /** GET /article/ranking — 48h收藏榜 / 10天热门榜 */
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
        List<Article> articles;
        if ("10d".equals(period)) {
            // 10天热门榜：综合热度排序
            articles = articleRepository.findTopHot(
                    org.springframework.data.domain.PageRequest.of(0, limit)).getContent();
        } else {
            // 48小时收藏榜：按收藏数降序
            articles = articleRepository
                    .findByStatusAndCreateTimeAfterOrderByBookmarkCountDesc(
                            ArticleStatus.PUBLISHED, since,
                            org.springframework.data.domain.PageRequest.of(0, limit)).getContent();
        }
        return articles.stream().map(a -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId());
            m.put("title", a.getTitle());
            m.put("viewCount", a.getViewCount());
            m.put("likeCount", a.getLikeCount());
            m.put("bookmarkCount", a.getBookmarkCount());
            return m;
        }).collect(Collectors.toList());
    }

    // ==================== 作者统计 ====================

    /** GET /article/author-stats — 作者文章数/总阅读/总点赞（聚合查询，不走全量加载） */
    @GetMapping("/author-stats")
    public Map<String, Object> authorStats(@RequestParam Integer userId) {
        List<Object[]> row = articleRepository.aggregateAuthorStats(userId);
        Map<String, Object> result = new HashMap<>();
        if (row != null && !row.isEmpty()) {
            Object[] stats = row.get(0);
            result.put("articleCount", ((Number) stats[0]).intValue());
            result.put("totalViews", ((Number) stats[1]).intValue());
            result.put("totalLikes", ((Number) stats[2]).intValue());
        } else {
            result.put("articleCount", 0);
            result.put("totalViews", 0);
            result.put("totalLikes", 0);
        }
        return result;
    }

    // ==================== 文章详情 ====================

    /** GET /article/{id} — 文章详情，浏览防刷，enrich author/category/liked/bookmarked */
    @GetMapping("/{id}")
    public Map<String, Object> getArticle(@PathVariable Integer id, HttpServletRequest request) {
        Article a = articleService.findById(id);
        if (a == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("error", "文章不存在");
            return err;
        }

        // 浏览数防刷：同IP 60s内不重复计数
        String ip = getClientIp(request);
        String cacheKey = ip + ":" + id;
        LocalDateTime lastView = viewCache.get(cacheKey);
        boolean shouldIncrement = (lastView == null ||
                java.time.Duration.between(lastView, LocalDateTime.now()).getSeconds() >= 60);
        if (shouldIncrement) {
            a.setViewCount((a.getViewCount() == null ? 0 : a.getViewCount()) + 1);
            articleRepository.save(a);
            viewCache.put(cacheKey, LocalDateTime.now());
        }

        Integer currentUserId = tryGetUserId(request);

        Map<String, Object> m = articleToMap(a);
        // author detail
        User u = userRepository.findById(a.getUserId()).orElse(null);
        m.put("author", authorMap(u, a.getUserId()));
        // category detail
        if (a.getCategoryId() != null) {
            ArticleCategory cat = a.getCategoryId() != null ? articleCategoryRepository.findById(a.getCategoryId()).orElse(null) : null;
            Map<String, Object> catMap = new HashMap<>();
            catMap.put("id", cat != null ? cat.getId() : null);
            catMap.put("name", cat != null ? cat.getName() : null);
            catMap.put("parentId", cat != null ? cat.getParentId() : null);
            if (cat != null && cat.getParentId() != null && cat.getParentId() > 0) {
                ArticleCategory parent = articleCategoryRepository.findById(cat.getParentId()).orElse(null);
                catMap.put("parentName", parent != null ? parent.getName() : null);
            } else {
                catMap.put("parentName", null);
            }
            m.put("category", catMap);
        } else {
            m.put("category", null);
        }
        // liked / bookmarked
        if (currentUserId != null) {
            m.put("liked", articleLikeRepository.existsByUserIdAndArticleId(currentUserId, a.getId()));
            m.put("bookmarked", articleBookmarkRepository.existsByUserIdAndArticleId(currentUserId, a.getId()));
        } else {
            m.put("liked", false);
            m.put("bookmarked", false);
        }

        // 系列导航：上一篇/下一篇（仅在seriesId非空时加载）
        if (a.getSeriesId() != null) {
            var prevPage = articleRepository.findPrevInSeries(a.getSeriesId(), a.getCreateTime(),
                    PageRequest.of(0, 1));
            if (!prevPage.isEmpty()) {
                Article prev = prevPage.get(0);
                Map<String, Object> prevMap = new HashMap<>();
                prevMap.put("id", prev.getId());
                prevMap.put("title", prev.getTitle());
                m.put("prevInSeries", prevMap);
            }
            var nextPage = articleRepository.findNextInSeries(a.getSeriesId(), a.getCreateTime(),
                    PageRequest.of(0, 1));
            if (!nextPage.isEmpty()) {
                Article next = nextPage.get(0);
                Map<String, Object> nextMap = new HashMap<>();
                nextMap.put("id", next.getId());
                nextMap.put("title", next.getTitle());
                m.put("nextInSeries", nextMap);
            }
        }

        return m;
    }

    // ==================== 创建文章 ====================

    /** POST /article — 创建文章 */
    @PostMapping("")
    public Map<String, Object> createArticle(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Integer userId = requireLogin(request);

        String title = body.get("title") != null ? body.get("title").toString().trim() : "";
        String content = body.get("content") != null ? body.get("content").toString().trim() : "";
        if (title.isEmpty()) return Map.of("ok", false, "msg", "标题不能为空");
        if (content.isEmpty()) return Map.of("ok", false, "msg", "内容不能为空");
        String banned = contentFilterService.findBannedWord(title, content);
        if (banned != null) return Map.of("ok", false, "msg", "内容包含敏感词：" + banned);

        Article article = new Article();
        article.setUserId(userId);
        article.setTitle(title);
        article.setContent(content);
        String rawSummary = body.get("summary") != null ? body.get("summary").toString() : "";
        String summary = stripHtml(rawSummary);
        if (summary.isEmpty()) summary = extractPlainText(content, 200);
        if (!summary.isEmpty()) article.setSummary(summary);
        if (body.get("coverImage") != null) article.setCoverImage(body.get("coverImage").toString());
        if (body.get("tags") != null) article.setTags(body.get("tags").toString());
        if (body.get("scheduledPublishTime") != null) {
            try {
                article.setScheduledPublishTime(LocalDateTime.parse(body.get("scheduledPublishTime").toString()));
                if (article.getStatus() != ArticleStatus.DRAFT) {
                    article.setStatus(ArticleStatus.SCHEDULED);
                }
            } catch (Exception ignored) {}
        }
        if (body.get("categoryId") != null) article.setCategoryId(Integer.valueOf(body.get("categoryId").toString()));
        if (body.get("seriesId") != null) article.setSeriesId(Integer.valueOf(body.get("seriesId").toString()));
        if (body.get("status") != null) {
            try {
                article.setStatus(ArticleStatus.valueOf(body.get("status").toString().toUpperCase()));
            } catch (IllegalArgumentException ignored) {}
        }

        // 文章审核：检查系统设置 articleReviewRequired
        boolean articleReviewRequired = sysConfigRepository.findByConfigKey("articleReviewRequired")
                .map(SysConfig::getConfigValue).map("true"::equals).orElse(false);
        User currentUser = userRepository.findById(userId).orElse(null);
        boolean isAdmin = currentUser != null && currentUser.getProblemPermission() != null && currentUser.getProblemPermission() >= 1;
        if (article.getStatus() == null || article.getStatus() == ArticleStatus.PUBLISHED) {
            if (isAdmin || !articleReviewRequired) {
                article.setStatus(ArticleStatus.PUBLISHED);
            } else {
                article.setStatus(ArticleStatus.PENDING_REVIEW);
            }
        }

        article = articleService.createArticle(article);

        User u = userRepository.findById(userId).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), ActionType.CREATE, OperationTargetType.POST, article.getId(),
                "发布文章: " + article.getTitle(), request);

        // 发布或定时发布时创建版本快照
        if (article.getStatus() == ArticleStatus.PUBLISHED || article.getStatus() == ArticleStatus.SCHEDULED) {
            articleService.createVersion(article);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("ok", true);
        result.put("id", article.getId());
        return result;
    }

    // ==================== 编辑文章 ====================

    /** PUT /article/{id} — 编辑文章（仅作者） */
    @PutMapping("/{id}")
    public Map<String, Object> updateArticle(@PathVariable Integer id, @RequestBody Map<String, Object> body,
                                             HttpServletRequest request) {
        Integer userId = requireLogin(request);

        Article a = articleService.findById(id);
        if (a == null) return Map.of("ok", false, "msg", "文章不存在");
        if (!a.getUserId().equals(userId))
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "无权编辑此文章");

        String title = body.get("title") != null ? body.get("title").toString() : "";
        String content = body.get("content") != null ? body.get("content").toString() : "";
        String banned = contentFilterService.findBannedWord(title, content);
        if (banned != null) return Map.of("ok", false, "msg", "内容包含敏感词：" + banned);

        Article updated = new Article();
        updated.setTitle(!title.isEmpty() ? title : null);
        updated.setContent(!content.isEmpty() ? content : null);
        String rawSummary = body.get("summary") != null ? body.get("summary").toString() : "";
        String cleanSummary = stripHtml(rawSummary);
        if (cleanSummary.isEmpty()) cleanSummary = extractPlainText(content, 200);
        updated.setSummary(!cleanSummary.isEmpty() ? cleanSummary : null);
        updated.setCoverImage(body.get("coverImage") != null ? body.get("coverImage").toString() : null);
        updated.setTags(body.get("tags") != null ? body.get("tags").toString() : null);
        if (body.get("scheduledPublishTime") != null)
            updated.setScheduledPublishTime(LocalDateTime.parse(body.get("scheduledPublishTime").toString()));
        if (body.get("seriesId") != null)
            updated.setSeriesId(Integer.valueOf(body.get("seriesId").toString()));
        if (body.get("categoryId") != null)
            updated.setCategoryId(Integer.valueOf(body.get("categoryId").toString()));
        if (body.get("status") != null) {
            try {
                updated.setStatus(ArticleStatus.valueOf(body.get("status").toString().toUpperCase()));
            } catch (IllegalArgumentException ignored) {}
        }

        // 定时发布逻辑：仅当scheduledPublishTime不为null时才设为SCHEDULED
        // 若用户显式传了PUBLISHED且无scheduledPublishTime → 立即发布
        // 若status已PUBLISHED且scheduledPublishTime != null → 用户要定时发布，覆盖为SCHEDULED
        if (body.get("scheduledPublishTime") != null) {
            try {
                LocalDateTime scheduledTime = LocalDateTime.parse(body.get("scheduledPublishTime").toString());
                if (scheduledTime.isAfter(LocalDateTime.now())) {
                    updated.setScheduledPublishTime(scheduledTime);
                    updated.setStatus(ArticleStatus.SCHEDULED);
                }
                // 如果定时时间已过，忽略定时，按用户传入的status处理
            } catch (Exception ignored) {
                // 解析失败，忽略定时发布
            }
        }

        // 审核流程：检查系统设置和用户权限
        if (shouldEnforceReview(userId, updated.getStatus())) {
            updated.setStatus(ArticleStatus.PENDING_REVIEW);
        }

        articleService.updateArticle(id, updated, userId);

        // 发布或定时发布时创建版本快照
        Article after = articleService.findById(id);
        if (after != null && (after.getStatus() == ArticleStatus.PUBLISHED || after.getStatus() == ArticleStatus.SCHEDULED)) {
            articleService.createVersion(after);
        }

        return Map.of("ok", true);
    }

    // ==================== 删除文章 ====================

    /** DELETE /article/{id} — 删除文章（仅作者） */
    @Transactional
    @DeleteMapping("/{id}")
    public Map<String, Object> deleteArticle(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);

        Article a = articleService.findById(id);
        if (a == null) return Map.of("ok", false, "msg", "文章不存在");
        if (!a.getUserId().equals(userId)) return Map.of("ok", false, "msg", "无权删除此文章");

        String title = a.getTitle();
        articleCommentRepository.deleteByArticleId(id);
        articleLikeRepository.deleteByArticleId(id);
        articleBookmarkRepository.deleteByArticleId(id);
        articleRepository.delete(a);

        User u = userRepository.findById(userId).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), ActionType.DELETE, OperationTargetType.POST, id,
                "删除文章: " + title, request);

        return Map.of("ok", true);
    }

    // ==================== 搜索 ====================

    /** GET /article/search — 全文搜索 */
    @GetMapping("/search")
    public Map<String, Object> searchArticles(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size) {

        Map<String, Object> result = articleService.searchArticles(keyword, page, size);
        @SuppressWarnings("unchecked")
        List<Article> articles = (List<Article>) result.get("articles");

        List<Map<String, Object>> enriched = articles.stream().map(a -> {
            Map<String, Object> m = articleToMap(a);
            User u = userRepository.findById(a.getUserId()).orElse(null);
            m.put("author", authorMap(u, a.getUserId()));
            if (a.getCategoryId() != null) {
                ArticleCategory cat = a.getCategoryId() != null ? articleCategoryRepository.findById(a.getCategoryId()).orElse(null) : null;
                m.put("categoryName", cat != null ? cat.getName() : null);
            } else {
                m.put("categoryName", null);
            }
            return m;
        }).collect(Collectors.toList());

        result.put("articles", enriched);
        return result;
    }

    // ==================== 标签云 ====================

    /** GET /article/tags — 标签云 */
    @GetMapping("/tags")
    public Map<String, Object> getTagCloud() {
        return Map.of("tags", articleService.getTagCloud());
    }

    // ==================== 我的文章 ====================

    /** GET /article/my — 我的文章（含草稿筛选） */
    @GetMapping("/my")
    public Map<String, Object> myArticles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            @RequestParam(required = false) String status,
            HttpServletRequest request) {

        Integer userId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);

        var articlePage = (status != null && !status.isEmpty())
                ? articleRepository.findByUserIdAndStatusOrderByCreateTimeDesc(userId,
                        ArticleStatus.valueOf(status.toUpperCase()), pageable)
                : articleRepository.findByUserIdOrderByCreateTimeDesc(userId, pageable);

        List<Map<String, Object>> enriched = articlePage.getContent().stream().map(a -> {
            Map<String, Object> m = articleToMap(a);
            if (a.getCategoryId() != null) {
                ArticleCategory cat = a.getCategoryId() != null ? articleCategoryRepository.findById(a.getCategoryId()).orElse(null) : null;
                m.put("categoryName", cat != null ? cat.getName() : null);
            } else {
                m.put("categoryName", null);
            }
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("articles", enriched);
        result.put("total", articlePage.getTotalElements());
        result.put("pages", articlePage.getTotalPages());
        return result;
    }

    // ==================== 我的收藏 ====================

    /** GET /article/bookmarks — 我的收藏 */
    @GetMapping("/bookmarks")
    public Map<String, Object> myBookmarks(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            HttpServletRequest request) {

        Integer userId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);
        var bookmarkPage = articleBookmarkRepository.findByUserIdOrderByCreateTimeDesc(userId, pageable);

        // 批量取文章ID
        List<Integer> articleIds = bookmarkPage.getContent().stream()
                .map(ArticleBookmark::getArticleId).collect(Collectors.toList());
        List<Article> articles = articleRepository.findAllById(articleIds);

        // 构建id->article映射
        Map<Integer, Article> articleMap = articles.stream()
                .collect(Collectors.toMap(Article::getId, a -> a));

        List<Map<String, Object>> enriched = bookmarkPage.getContent().stream().map(bm -> {
            Article a = articleMap.get(bm.getArticleId());
            if (a == null) return null;
            Map<String, Object> m = articleToMap(a);
            User u = userRepository.findById(a.getUserId()).orElse(null);
            m.put("author", authorMap(u, a.getUserId()));
            if (a.getCategoryId() != null) {
                ArticleCategory cat = a.getCategoryId() != null ? articleCategoryRepository.findById(a.getCategoryId()).orElse(null) : null;
                m.put("categoryName", cat != null ? cat.getName() : null);
            } else {
                m.put("categoryName", null);
            }
            m.put("bookmarkedAt", bm.getCreateTime());
            return m;
        }).filter(Objects::nonNull).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("articles", enriched);
        result.put("total", bookmarkPage.getTotalElements());
        result.put("pages", bookmarkPage.getTotalPages());
        return result;
    }

    // ==================== 关注用户的文章 ====================

    /** GET /article/following — 我关注的人的文章 */
    @GetMapping("/following")
    public Map<String, Object> followingArticles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            HttpServletRequest request) {
        Integer userId = requireLogin(request);
        // 获取关注用户ID列表
        List<Integer> followingIds = followRepository.findByUserIdOrderByCreateTimeDesc(userId, org.springframework.data.domain.Pageable.unpaged())
                .stream().map(com.oj.ojcopilot.pojo.Follow::getFollowedUserId)
                .collect(Collectors.toList());
        if (followingIds.isEmpty()) {
            return Map.of("articles", List.of(), "total", 0L, "pages", 0);
        }
        var pageable = PageRequest.of(page - 1, size);
        var p = articleRepository.findByUserIdsOrderByCreateTimeDesc(followingIds, pageable);
        return Map.of("articles", enrichArticles(p.getContent()), "total", p.getTotalElements(), "pages", p.getTotalPages());
    }

    // ==================== 我赞过的文章 ====================

    /** GET /article/liked — 我点赞过的文章 */
    @GetMapping("/liked")
    public Map<String, Object> likedArticles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            HttpServletRequest request) {
        Integer userId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);
        var likes = articleLikeRepository.findByUserIdOrderByCreateTimeDesc(userId, pageable);
        List<Integer> articleIds = likes.stream()
                .map(com.oj.ojcopilot.pojo.ArticleLike::getArticleId)
                .collect(Collectors.toList());
        if (articleIds.isEmpty()) {
            return Map.of("articles", List.of(), "total", 0L, "pages", 0);
        }
        long total = articleLikeRepository.countByUserId(userId);
        List<Article> articles = articleRepository.findAllById(articleIds);
        return Map.of("articles", enrichArticles(articles), "total", total, "pages", (int) Math.ceil((double) total / size));
    }

    // ==================== 我评论过的文章 ====================

    /** GET /article/commented — 我评论过的文章 */
    @GetMapping("/commented")
    public Map<String, Object> commentedArticles(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            HttpServletRequest request) {
        Integer userId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);
        var commentPage = articleCommentRepository.findByUserIdOrderByCreateTimeDesc(userId, pageable);
        // 去重取 articleId，保持最近评论顺序
        java.util.LinkedHashSet<Integer> idSet = new java.util.LinkedHashSet<>();
        commentPage.getContent().forEach(c -> idSet.add(c.getArticleId()));
        List<Integer> articleIds = new ArrayList<>(idSet);
        if (articleIds.isEmpty()) {
            return Map.of("articles", List.of(), "total", 0L, "pages", 0);
        }
        long total = articleCommentRepository.countDistinctArticleIdsByUserId(userId);
        List<Article> articles = articleRepository.findAllById(articleIds);
        return Map.of("articles", enrichArticles(articles), "total", total, "pages", (int) Math.ceil((double) total / size));
    }

    /** 将 Article 列表 enrich 为前端需要的 Map 列表（作者名、分类名） */
    private List<Map<String, Object>> enrichArticles(List<Article> articles) {
        return articles.stream().map(a -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId()); m.put("title", a.getTitle()); m.put("summary", a.getSummary());
            m.put("coverImage", a.getCoverImage()); m.put("tags", a.getTags());
            m.put("viewCount", a.getViewCount()); m.put("likeCount", a.getLikeCount());
            m.put("commentCount", a.getCommentCount()); m.put("seriesId", a.getSeriesId());
            m.put("createTime", a.getCreateTime());
            User u = userRepository.findById(a.getUserId()).orElse(null);
            if (u != null) {
                Map<String, Object> am = new HashMap<>();
                am.put("userId", u.getId());
                am.put("username", u.getAccount());
                am.put("avatar", u.getAvatar());
                m.put("author", am);
            } else {
                m.put("author", new HashMap<>());
            }
            ArticleCategory cat = a.getCategoryId() != null ? articleCategoryRepository.findById(a.getCategoryId()).orElse(null) : null;
            m.put("category", cat != null ? cat.getName() : "");
            return m;
        }).collect(Collectors.toList());
    }

    // ==================== 自动保存 ====================

    /** POST /article/autosave — 自动保存草稿（轻量，不创建版本）
     *  可传 id 更新已有草稿，不传 id 创建新草稿 */
    @PostMapping("/autosave")
    public Map<String, Object> autosave(@RequestBody Map<String, Object> body,
                                       HttpServletRequest request) {
        Integer userId = requireLogin(request);

        // 【B26】如果body中包含id，先验证该文章是否属于当前用户
        if (body.get("id") != null) {
            Integer articleId = Integer.valueOf(body.get("id").toString());
            Article existing = articleService.findById(articleId);
            if (existing == null) {
                return Map.of("ok", false, "msg", "文章不存在");
            }
            if (!existing.getUserId().equals(userId)) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "无权编辑此文章");
            }
        }

        String draftTitle = body.get("title") != null ? body.get("title").toString() : "";
        String draftContent = body.get("content") != null ? body.get("content").toString() : "";
        String banned = contentFilterService.findBannedWord(draftTitle, draftContent);
        if (banned != null) return Map.of("ok", false, "msg", "内容包含敏感词：" + banned);

        Article draft = new Article();
        if (body.get("id") != null) draft.setId(Integer.valueOf(body.get("id").toString()));
        if (body.get("title") != null) draft.setTitle(draftTitle);
        if (body.get("content") != null) draft.setContent(draftContent);
        String rawSummary = body.get("summary") != null ? body.get("summary").toString() : "";
        String cleanSummary = stripHtml(rawSummary);
        if (cleanSummary.isEmpty() && draftContent != null && !draftContent.isEmpty())
            cleanSummary = extractPlainText(draftContent, 200);
        if (!cleanSummary.isEmpty()) draft.setSummary(cleanSummary);
        if (body.get("coverImage") != null) draft.setCoverImage(body.get("coverImage").toString());
        if (body.get("tags") != null) draft.setTags(body.get("tags").toString());
        if (body.get("categoryId") != null) draft.setCategoryId(Integer.valueOf(body.get("categoryId").toString()));
        if (body.get("seriesId") != null) draft.setSeriesId(Integer.valueOf(body.get("seriesId").toString()));
        if (body.get("status") != null) {
            try { draft.setStatus(ArticleStatus.valueOf(body.get("status").toString().toUpperCase())); }
            catch (IllegalArgumentException ignored) {}
        }
        if (body.get("scheduledPublishTime") != null) {
            try { draft.setScheduledPublishTime(LocalDateTime.parse(body.get("scheduledPublishTime").toString())); }
            catch (Exception ignored) {}
        }

        // 审核检查：非管理员发布需审核
        if (shouldEnforceReview(userId, draft.getStatus())) {
            draft.setStatus(ArticleStatus.PENDING_REVIEW);
        }

        Article saved = articleService.autosaveArticle(draft.getId(), draft, userId);
        Map<String, Object> result = new HashMap<>();
        result.put("ok", true);
        result.put("id", saved.getId());
        result.put("updateTime", saved.getUpdateTime());
        return result;
    }

    // ==================== 版本管理 ====================

    /** GET /article/{id}/versions — 获取版本列表 */
    @GetMapping("/{id}/versions")
    public List<Map<String, Object>> listVersions(@PathVariable Integer id,
                                                  @RequestParam(defaultValue = "5") Integer limit,
                                                  HttpServletRequest request) {
        Integer userId = requireLogin(request);
        List<ArticleVersion> versions = articleService.getVersions(id, userId, limit);
        return versions.stream().map(v -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", v.getId());
            m.put("version", v.getVersion());
            m.put("title", v.getTitle());
            m.put("createTime", v.getCreateTime());
            return m;
        }).collect(Collectors.toList());
    }

    /** GET /article/{id}/versions/{versionId} — 获取指定版本内容 */
    @GetMapping("/{id}/versions/{versionId}")
    public Map<String, Object> getVersion(@PathVariable Integer id,
                                           @PathVariable Integer versionId,
                                           HttpServletRequest request) {
        Integer userId = requireLogin(request);
        ArticleVersion v = articleService.getVersion(versionId, id, userId);
        if (v == null) return Map.of("error", "版本不存在");
        Map<String, Object> m = new HashMap<>();
        m.put("id", v.getId());
        m.put("version", v.getVersion());
        m.put("title", v.getTitle());
        m.put("content", v.getContent());
        m.put("summary", v.getSummary());
        m.put("createTime", v.getCreateTime());
        return m;
    }

    /** POST /article/{id}/versions/{versionId}/restore — 恢复指定版本 */
    @PostMapping("/{id}/versions/{versionId}/restore")
    public Map<String, Object> restoreVersion(@PathVariable Integer id,
                                               @PathVariable Integer versionId,
                                               HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Article restored = articleService.restoreVersion(versionId, id, userId);
        if (restored == null) return Map.of("ok", false, "msg", "版本不存在或无权限");
        return Map.of("ok", true);
    }

    // ==================== 评论 ====================

    /** GET /article/{id}/comments — 评论列表（分页） */
    @GetMapping("/{id}/comments")
    public Map<String, Object> listComments(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {

        // 父评论分页，子评论全量
        var parentPageable = PageRequest.of(page - 1, size);
        var parentPage = articleCommentRepository.findByArticleIdAndParentIdOrderByCreateTimeDesc(id, 0, parentPageable);
        List<ArticleComment> allChildren = articleCommentRepository.findByArticleIdAndParentIdNot(id, 0);

        List<ArticleComment> all = new java.util.ArrayList<>(parentPage.getContent());
        all.addAll(allChildren);

        Integer currentUserId = tryGetUserId(request);

        List<Map<String, Object>> enriched = all.stream().map(c -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId());
            m.put("articleId", c.getArticleId());
            m.put("userId", c.getUserId());
            m.put("content", c.getContent());
            m.put("parentId", c.getParentId());
            m.put("replyToUserId", c.getReplyToUserId());
            m.put("replyToUsername", c.getReplyToUsername());
            m.put("likeCount", c.getLikeCount());
            m.put("createTime", c.getCreateTime());
            // 评论者信息
            User u = userRepository.findById(c.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户" + c.getUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("comments", enriched);
        result.put("total", parentPage.getTotalElements());
        result.put("pages", parentPage.getTotalPages());
        result.put("totalAll", articleCommentRepository.countByArticleId(id));
        return result;
    }

    /** POST /article/{id}/comment — 发表评论 */
    @PostMapping("/{id}/comment")
    public Map<String, Object> createComment(@PathVariable Integer id,
                                             @RequestBody Map<String, Object> body,
                                             HttpServletRequest request) {
        Integer userId = requireLogin(request);

        Article a = articleService.findById(id);
        if (a == null) return Map.of("ok", false, "msg", "文章不存在");

        String content = body.get("content") != null ? body.get("content").toString().trim() : "";
        if (content.isEmpty()) return Map.of("ok", false, "msg", "评论内容不能为空");
        String banned = contentFilterService.findBannedWord(content);
        if (banned != null) return Map.of("ok", false, "msg", "内容包含敏感词：" + banned);

        ArticleComment comment = new ArticleComment();
        comment.setArticleId(id);
        comment.setUserId(userId);
        comment.setContent(content);
        if (body.get("parentId") != null)
            comment.setParentId(Integer.valueOf(body.get("parentId").toString()));
        if (body.get("replyToUserId") != null) {
            comment.setReplyToUserId(Integer.valueOf(body.get("replyToUserId").toString()));
            // LOW-16: 从DB派生username，不信任客户端（防伪造）
            User replyUser = userRepository.findById(comment.getReplyToUserId()).orElse(null);
            comment.setReplyToUsername(replyUser != null ? replyUser.getAccount() : null);
        }

        articleCommentRepository.save(comment);

        // 更新文章评论数
        a.setCommentCount((int) articleCommentRepository.countByArticleId(id));
        articleRepository.save(a);

        User u = userRepository.findById(userId).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), ActionType.CREATE, OperationTargetType.COMMENT, comment.getId(),
                "评论文章: " + a.getTitle(), request);

        Map<String, Object> result = new HashMap<>();
        result.put("ok", true);
        result.put("id", comment.getId());
        result.put("username", u != null ? u.getAccount() : ("用户" + userId));
        result.put("avatar", u != null ? u.getAvatar() : null);
        result.put("createTime", comment.getCreateTime());
        return result;
    }

    /** POST /article/{articleId}/comments/{commentId}/like — 评论点赞toggle */
    @PostMapping("/{articleId}/comments/{commentId}/like")
    @Transactional
    public Map<String, Object> toggleCommentLike(@PathVariable Integer articleId,
                                                  @PathVariable Integer commentId,
                                                  HttpServletRequest request) {
        Integer userId = requireLogin(request);
        ArticleComment comment = articleCommentRepository.findById(commentId).orElse(null);
        if (comment == null) return Map.of("error", "评论不存在");

        boolean alreadyLiked = articleCommentLikeRepository.existsByUserIdAndCommentId(userId, commentId);
        if (alreadyLiked) {
            articleCommentLikeRepository.deleteByUserIdAndCommentId(userId, commentId);
            comment.setLikeCount(Math.max(0, (comment.getLikeCount() == null ? 0 : comment.getLikeCount()) - 1));
        } else {
            try {
                ArticleCommentLike like = new ArticleCommentLike();
                like.setUserId(userId); like.setCommentId(commentId);
                articleCommentLikeRepository.save(like);
                comment.setLikeCount((comment.getLikeCount() == null ? 0 : comment.getLikeCount()) + 1);
            } catch (Exception e) { /* 并发重复 */ }
        }
        articleCommentRepository.save(comment);
        return Map.of("liked", !alreadyLiked, "likeCount", comment.getLikeCount());
    }

    private Map<String, Object> commentToMap(ArticleComment c) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", c.getId()); m.put("articleId", c.getArticleId());
        m.put("userId", c.getUserId()); m.put("content", c.getContent());
        m.put("parentId", c.getParentId()); m.put("replyToUserId", c.getReplyToUserId());
        m.put("replyToUsername", c.getReplyToUsername()); m.put("likeCount", c.getLikeCount());
        m.put("createTime", c.getCreateTime());
        User u = userRepository.findById(c.getUserId()).orElse(null);
        m.put("username", u != null ? u.getAccount() : ("用户" + c.getUserId()));
        m.put("avatar", u != null ? u.getAvatar() : null);
        return m;
    }

    // ==================== 点赞 ====================

    /** POST /article/{id}/like — 点赞toggle */
    @Transactional
    @PostMapping("/{id}/like")
    public Map<String, Object> toggleLike(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);

        Article a = articleService.findById(id);
        if (a == null) return Map.of("error", "文章不存在");

        boolean alreadyLiked = articleLikeRepository.existsByUserIdAndArticleId(userId, id);
        if (alreadyLiked) {
            articleLikeRepository.deleteByUserIdAndArticleId(userId, id);
            articleRepository.decrementLikeCount(id);
        } else {
            ArticleLike like = new ArticleLike();
            like.setUserId(userId);
            like.setArticleId(id);
            try {
                articleLikeRepository.save(like);
                articleRepository.incrementLikeCount(id);
            } catch (DataIntegrityViolationException e) {
                // 并发重复，不修改计数
            }
        }
        // 重新获取最新的计数（数据库原子更新后的值）
        a = articleRepository.findById(id).orElseThrow();

        Map<String, Object> result = new HashMap<>();
        result.put("liked", !alreadyLiked);
        result.put("likeCount", a.getLikeCount());
        return result;
    }

    // ==================== 收藏 ====================

    /** POST /article/{id}/bookmark — 收藏toggle */
    @Transactional
    @PostMapping("/{id}/bookmark")
    public Map<String, Object> toggleBookmark(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);

        Article a = articleService.findById(id);
        if (a == null) return Map.of("error", "文章不存在");

        boolean alreadyBookmarked = articleBookmarkRepository.existsByUserIdAndArticleId(userId, id);
        if (alreadyBookmarked) {
            articleBookmarkRepository.deleteByUserIdAndArticleId(userId, id);
            articleRepository.decrementBookmarkCount(id);
        } else {
            ArticleBookmark bookmark = new ArticleBookmark();
            bookmark.setUserId(userId);
            bookmark.setArticleId(id);
            try {
                articleBookmarkRepository.save(bookmark);
                articleRepository.incrementBookmarkCount(id);
            } catch (DataIntegrityViolationException e) {
                // 并发重复，不修改计数
            }
        }
        // 重新获取最新的计数（数据库原子更新后的值）
        a = articleRepository.findById(id).orElseThrow();

        Map<String, Object> result = new HashMap<>();
        result.put("bookmarked", !alreadyBookmarked);
        result.put("bookmarkCount", a.getBookmarkCount());
        return result;
    }

    // ==================== PDF导出 ====================

    /** GET /article/{id}/pdf — 导出文章为PDF（仅已发布文章公开可导出） */
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> exportPdf(@PathVariable Integer id, HttpServletRequest request) {
        Article a = articleService.findById(id);
        if (a == null) {
            return ResponseEntity.notFound().build();
        }
        // M-LEAK-2: DRAFT/HIDDEN 文章仅作者和管理员可导出
        if (a.getStatus() == com.oj.ojcopilot.pojo.ArticleStatus.DRAFT
                || a.getStatus() == com.oj.ojcopilot.pojo.ArticleStatus.HIDDEN) {
            Integer currentUserId = tryGetUserId(request);
            boolean isAdmin = request.getAttribute("admin_account") != null;
            if (currentUserId == null || (!currentUserId.equals(a.getUserId()) && !isAdmin)) {
                return ResponseEntity.status(403).build();
            }
        }

        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 50, 50, 50, 50);
            PdfWriter.getInstance(document, baos);
            document.open();

            // 注册中文字体
            BaseFont baseFont;
            try {
                baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
            } catch (Exception e) {
                // 降级：使用Helvetica（不含中文但至少不会报错）
                baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            }
            Font titleFont = new Font(baseFont, 20, Font.BOLD);
            Font authorFont = new Font(baseFont, 11, Font.ITALIC);
            Font bodyFont = new Font(baseFont, 12, Font.NORMAL);
            Font metaFont = new Font(baseFont, 9, Font.ITALIC, Color.GRAY);

            // 标题
            Paragraph titlePara = new Paragraph(a.getTitle(), titleFont);
            titlePara.setAlignment(Element.ALIGN_CENTER);
            titlePara.setSpacingAfter(10);
            document.add(titlePara);

            // 作者信息
            User author = userRepository.findById(a.getUserId()).orElse(null);
            String authorName = author != null ? author.getAccount() : ("用户" + a.getUserId());
            Paragraph authorPara = new Paragraph("作者: " + authorName, authorFont);
            authorPara.setAlignment(Element.ALIGN_CENTER);
            authorPara.setSpacingAfter(5);
            document.add(authorPara);

            // 发布时间
            Paragraph datePara = new Paragraph("发布于: " + (a.getCreateTime() != null ? a.getCreateTime().toString() : "未知"),
                    metaFont);
            datePara.setAlignment(Element.ALIGN_CENTER);
            datePara.setSpacingAfter(20);
            document.add(datePara);

            // 分隔线
            document.add(new Paragraph(new Chunk(new com.lowagie.text.pdf.draw.LineSeparator())));

            // 正文：将Markdown内容转为纯文本段落
            String content = a.getContent() != null ? a.getContent() : "";
            // 按段落分割
            String[] paragraphs = content.split("\n\n");
            for (String para : paragraphs) {
                if (para.trim().isEmpty()) continue;
                // 去除常见Markdown标记
                String plainText = stripMarkdown(para.trim());
                if (!plainText.trim().isEmpty()) {
                    Paragraph p = new Paragraph(plainText, bodyFont);
                    p.setSpacingAfter(8);
                    p.setFirstLineIndent(24); // 首行缩进
                    document.add(p);
                }
            }

            document.close();

            byte[] pdfBytes = baos.toByteArray();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment",
                    "article-" + id + ".pdf");

            return ResponseEntity.ok().headers(headers).body(pdfBytes);
        } catch (Exception e) {
            logger.error("PDF导出失败: articleId={}", id, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /** 去除Markdown标记，返回纯文本 */
    private String stripMarkdown(String text) {
        if (text == null) return "";
        // 去除标题 # / ## / ### 等
        text = text.replaceAll("^#{1,6}\\s+", "");
        // 去除粗体/斜体 **text** / *text*
        text = text.replaceAll("\\*\\*(.+?)\\*\\*", "$1");
        text = text.replaceAll("\\*(.+?)\\*", "$1");
        // 去除代码块标记 ```
        text = text.replaceAll("```[\\s\\S]*?```", "[代码块]");
        text = text.replaceAll("`(.+?)`", "$1");
        // 去除链接 [text](url)
        text = text.replaceAll("\\[(.+?)\\]\\(.+?\\)", "$1");
        // 去除图片 ![alt](url)
        text = text.replaceAll("!\\[.*?\\]\\(.+?\\)", "[图片]");
        // 去除列表标记 - / * / 1.
        text = text.replaceAll("^[\\s]*[-*+]\\s+", "");
        text = text.replaceAll("^[\\s]*\\d+\\.\\s+", "");
        // 去除引用标记 >
        text = text.replaceAll("^>\\s*", "");
        // 去除水平线 --- / ***
        text = text.replaceAll("^[-*_]{3,}\\s*$", "");
        // 去除多余空白
        text = text.replaceAll("\\s+", " ").trim();
        return text;
    }

    // ==================== 工具方法 ====================

    /** 将 Article 实体转为 Map */
    private Map<String, Object> articleToMap(Article a) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", a.getId());
        m.put("userId", a.getUserId());
        m.put("title", a.getTitle());
        m.put("summary", a.getSummary());
        m.put("content", a.getContent());
        m.put("coverImage", a.getCoverImage());
        m.put("tags", a.getTags());
        m.put("categoryId", a.getCategoryId());
        m.put("status", a.getStatus() != null ? a.getStatus().name() : null);
        m.put("scheduledPublishTime", a.getScheduledPublishTime());
        m.put("viewCount", a.getViewCount());
        m.put("likeCount", a.getLikeCount());
        m.put("commentCount", a.getCommentCount());
        m.put("bookmarkCount", a.getBookmarkCount());
        m.put("seriesId", a.getSeriesId());
        m.put("createTime", a.getCreateTime());
        m.put("updateTime", a.getUpdateTime());
        return m;
    }

    /** 构建作者信息 Map */
    private Map<String, Object> authorMap(User u, Integer userId) {
        Map<String, Object> author = new HashMap<>();
        author.put("userId", userId);
        author.put("username", u != null ? u.getAccount() : ("用户" + userId));
        author.put("avatar", u != null ? u.getAvatar() : null);
        return author;
    }

    /** 从 HTML 内容提取纯文本摘要 */
    private String extractPlainText(String html, int maxLen) {
        String plain = stripHtml(html);
        if (plain.length() > maxLen) plain = plain.substring(0, maxLen) + "...";
        return plain;
    }

    /** 检查是否需要强制审核 */
    private boolean shouldEnforceReview(Integer userId, ArticleStatus status) {
        if (status == null || status != ArticleStatus.PUBLISHED || status == ArticleStatus.PENDING_REVIEW) return false;
        boolean articleReviewRequired = sysConfigRepository.findByConfigKey("articleReviewRequired")
                .map(SysConfig::getConfigValue).map("true"::equals).orElse(false);
        if (!articleReviewRequired) return false;
        User u = userRepository.findById(userId).orElse(null);
        boolean isAdmin = u != null && u.getProblemPermission() != null && u.getProblemPermission() >= 1;
        return !isAdmin;
    }

    /** 去掉 HTML 标签，提取纯文本 */
    private String stripHtml(String html) {
        if (html == null || html.isEmpty()) return "";
        // 先去掉完整标签 <...>
        String result = html.replaceAll("<[^>]+>", "");
        // 去掉以 < 开头到结尾的畸形残片
        result = result.replaceAll("<[^>]*$", "");
        // 残留 < 说明全文都是 HTML 垃圾
        if (result.contains("<")) return "";
        return result.trim();
    }

    /** 登录校验：从 request Attribute 取当前用户ID */
    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    /** 尝试获取当前用户ID，未登录返回 null（不抛异常） */
    private Integer tryGetUserId(HttpServletRequest request) {
        try {
            return (Integer) request.getAttribute("currentUserId");
        } catch (Exception e) {
            return null;
        }
    }

    /** 获取客户端IP */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip != null ? ip : "unknown";
    }
}
