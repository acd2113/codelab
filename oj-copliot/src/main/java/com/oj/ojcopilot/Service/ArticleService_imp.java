package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Article;
import com.oj.ojcopilot.pojo.ArticleStatus;
import com.oj.ojcopilot.pojo.ArticleVersion;
import com.oj.ojcopilot.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ArticleService_imp implements ArticleService {

    @Autowired private ArticleRepository articleRepository;
    @Autowired private ArticleCommentRepository articleCommentRepository;
    @Autowired private ArticleLikeRepository articleLikeRepository;
    @Autowired private ArticleBookmarkRepository articleBookmarkRepository;
    @Autowired private ArticleVersionRepository articleVersionRepository;

    @Override
    @Transactional
    public Article createArticle(Article article) {
        if (article.getStatus() == null) article.setStatus(ArticleStatus.PENDING_REVIEW);
        article.setSummary(autoSummary(article.getSummary(), article.getContent()));
        return articleRepository.save(article);
    }

    @Override
    @Transactional
    public Article updateArticle(Integer id, Article updated, Integer userId) {
        Article a = articleRepository.findById(id).orElse(null);
        if (a == null || !a.getUserId().equals(userId)) return null;
        if (updated.getTitle() != null) a.setTitle(updated.getTitle());
        if (updated.getContent() != null) a.setContent(updated.getContent());
        if (updated.getSummary() != null) a.setSummary(updated.getSummary());
        if (updated.getCoverImage() != null) a.setCoverImage(updated.getCoverImage());
        if (updated.getTags() != null) a.setTags(updated.getTags());
        if (updated.getCategoryId() != null) a.setCategoryId(updated.getCategoryId());
        if (updated.getSeriesId() != null) a.setSeriesId(updated.getSeriesId());
        if (updated.getStatus() != null) a.setStatus(updated.getStatus());
        // 内容变更时重新生成摘要
        if (updated.getContent() != null && (updated.getSummary() == null || updated.getSummary().isBlank())) {
            a.setSummary(autoSummary(null, updated.getContent()));
        }
        if (updated.getScheduledPublishTime() != null) a.setScheduledPublishTime(updated.getScheduledPublishTime());
        return articleRepository.save(a);
    }

    /** 自动生成摘要：留空时从正文提取前200字，去除Markdown语法 */
    private String autoSummary(String summary, String content) {
        if (summary != null && !summary.isBlank()) return summary;
        if (content == null || content.isBlank()) return "";
        String text = content
            .replaceAll("(?s)```.*?```", " ")   // 代码块
            .replaceAll("#+\\s", "")             // 标题
            .replaceAll("[*_~>`\\[\\]()!|]", "")  // 行内标记
            .replaceAll("\\s+", " ")              // 合并空白
            .trim();
        return text.length() > 200 ? text.substring(0, 197) + "..." : text;
    }

    @Override
    @Transactional
    public boolean deleteArticle(Integer id, Integer userId) {
        Article a = articleRepository.findById(id).orElse(null);
        if (a == null || !a.getUserId().equals(userId)) return false;
        articleCommentRepository.deleteByArticleId(id);
        articleLikeRepository.deleteByArticleId(id);
        articleBookmarkRepository.deleteByArticleId(id);
        articleRepository.delete(a);
        return true;
    }

    @Override
    public Article findById(Integer id) {
        return articleRepository.findById(id).orElse(null);
    }

    @Override
    public Map<String, Object> listArticles(Integer page, Integer size, Integer categoryId, String sort, String tag, Integer userId, Integer seriesId) {
        Pageable pageable = PageRequest.of(page - 1, size);

        // 指定系列时直接过滤
        if (seriesId != null) {
            var p = articleRepository.findBySeriesIdAndStatusOrderByCreateTimeDesc(seriesId, ArticleStatus.PUBLISHED, pageable);
            Map<String, Object> result = new HashMap<>();
            result.put("articles", p.getContent());
            result.put("total", p.getTotalElements());
            result.put("pages", p.getTotalPages());
            return result;
        }

        // 指定作者时直接过滤
        if (userId != null) {
            var p = articleRepository.findByUserIdAndStatusOrderByCreateTimeDesc(userId, ArticleStatus.PUBLISHED, pageable);
            Map<String, Object> result = new HashMap<>();
            result.put("articles", p.getContent());
            result.put("total", p.getTotalElements());
            result.put("pages", p.getTotalPages());
            return result;
        }
        var articlePage = (categoryId != null && tag != null && !tag.isEmpty())
            ? ("hot".equals(sort)
                ? articleRepository.findTopHot(pageable)
                : articleRepository.findByStatusAndCategoryIdAndTagsContainingOrderByCreateTimeDesc(ArticleStatus.PUBLISHED, categoryId, tag, pageable))
            : (tag != null && !tag.isEmpty())
            ? ("hot".equals(sort)
                ? articleRepository.findTopHot(pageable)
                : articleRepository.findByStatusAndTagsContainingOrderByCreateTimeDesc(ArticleStatus.PUBLISHED, tag, pageable))
            : (categoryId != null)
            ? ("hot".equals(sort)
                ? articleRepository.findTopHot(pageable)
                : articleRepository.findByStatusAndCategoryIdOrderByCreateTimeDesc(ArticleStatus.PUBLISHED, categoryId, pageable))
            : ("hot".equals(sort)
                ? articleRepository.findTopHot(pageable)
                : articleRepository.findByStatusOrderByCreateTimeDesc(ArticleStatus.PUBLISHED, pageable));

        Map<String, Object> result = new HashMap<>();
        result.put("articles", articlePage.getContent());
        result.put("total", articlePage.getTotalElements());
        result.put("pages", articlePage.getTotalPages());
        return result;
    }

    @Override
    public Map<String, Object> searchArticles(String keyword, Integer page, Integer size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        var articlePage = articleRepository.searchFulltext(keyword, pageable);
        Map<String, Object> result = new HashMap<>();
        result.put("articles", articlePage.getContent());
        result.put("total", articlePage.getTotalElements());
        result.put("pages", articlePage.getTotalPages());
        return result;
    }

    @Override
    public List<String> getTagCloud() {
        return articleRepository.findAllTags();
    }

    @Override
    public Article autosaveArticle(Integer articleId, Article draft, Integer userId) {
        if (articleId != null) {
            Article existing = articleRepository.findById(articleId).orElse(null);
            // 【B26】如果文章存在但不属于当前用户，拒绝操作
            if (existing != null && !existing.getUserId().equals(userId)) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "无权编辑此文章");
            }
            if (existing != null) {
                if (draft.getTitle() != null) existing.setTitle(draft.getTitle());
                if (draft.getContent() != null) existing.setContent(draft.getContent());
                if (draft.getSummary() != null) existing.setSummary(draft.getSummary());
                if (draft.getCoverImage() != null) existing.setCoverImage(draft.getCoverImage());
                if (draft.getTags() != null) existing.setTags(draft.getTags());
                if (draft.getCategoryId() != null) existing.setCategoryId(draft.getCategoryId());
                if (draft.getSeriesId() != null) existing.setSeriesId(draft.getSeriesId());
                if (draft.getStatus() != null) existing.setStatus(draft.getStatus());
                existing.setSummary(autoSummary(draft.getSummary(), existing.getContent()));
                return articleRepository.save(existing);
            }
        }
        if (draft.getStatus() == null) draft.setStatus(ArticleStatus.DRAFT);
        draft.setSummary(autoSummary(draft.getSummary(), draft.getContent()));
        draft.setUserId(userId);
        return articleRepository.save(draft);
    }

    @Override
    @Transactional
    public ArticleVersion createVersion(Article article) {
        ArticleVersion v = new ArticleVersion();
        v.setArticleId(article.getId());
        v.setTitle(article.getTitle());
        v.setContent(article.getContent());
        v.setSummary(article.getSummary());
        var pageable = PageRequest.of(0, 1);
        var versions = articleVersionRepository.findByArticleIdOrderByVersionDesc(article.getId(), pageable);
        int nextVersion = versions.isEmpty() ? 1 : versions.getContent().get(0).getVersion() + 1;
        v.setVersion(nextVersion);
        ArticleVersion saved = articleVersionRepository.save(v);
        var allVersions = articleVersionRepository.findByArticleIdOrderByVersionDesc(
            article.getId(), PageRequest.of(0, 5));
        if (allVersions.getNumberOfElements() >= 5) {
            List<Integer> keepIds = allVersions.getContent().stream()
                .map(ArticleVersion::getId).collect(Collectors.toList());
            articleVersionRepository.deleteOldVersions(article.getId(), keepIds);
        }
        return saved;
    }

    @Override
    public List<ArticleVersion> getVersions(Integer articleId, Integer userId, int limit) {
        Article a = articleRepository.findById(articleId).orElse(null);
        if (a == null || !a.getUserId().equals(userId)) return List.of();
        return articleVersionRepository.findByArticleIdOrderByVersionDesc(
            articleId, PageRequest.of(0, limit)).getContent();
    }

    @Override
    public ArticleVersion getVersion(Integer versionId, Integer articleId, Integer userId) {
        Article a = articleRepository.findById(articleId).orElse(null);
        if (a == null || !a.getUserId().equals(userId)) return null;
        return articleVersionRepository.findById(versionId).orElse(null);
    }

    @Override
    public Article restoreVersion(Integer versionId, Integer articleId, Integer userId) {
        ArticleVersion v = getVersion(versionId, articleId, userId);
        if (v == null) return null;
        Article a = articleRepository.findById(articleId).orElse(null);
        if (a == null) return null;
        a.setTitle(v.getTitle());
        a.setContent(v.getContent());
        a.setSummary(v.getSummary());
        return articleRepository.save(a);
    }
}
