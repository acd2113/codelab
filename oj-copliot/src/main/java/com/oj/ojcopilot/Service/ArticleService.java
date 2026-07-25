package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Article;
import com.oj.ojcopilot.pojo.ArticleVersion;
import java.util.List;
import java.util.Map;

public interface ArticleService {
    Article createArticle(Article article);
    Article updateArticle(Integer id, Article updated, Integer userId);
    boolean deleteArticle(Integer id, Integer userId);
    Article findById(Integer id);
    Map<String, Object> listArticles(Integer page, Integer size, Integer categoryId, String sort, String tag, Integer userId, Integer seriesId);
    Map<String, Object> searchArticles(String keyword, Integer page, Integer size);
    List<String> getTagCloud();

    Article autosaveArticle(Integer articleId, Article draft, Integer userId);
    ArticleVersion createVersion(Article article);
    List<ArticleVersion> getVersions(Integer articleId, Integer userId, int limit);
    ArticleVersion getVersion(Integer versionId, Integer articleId, Integer userId);
    Article restoreVersion(Integer versionId, Integer articleId, Integer userId);
}
