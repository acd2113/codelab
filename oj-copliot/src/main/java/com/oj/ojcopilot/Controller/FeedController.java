package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/feed")
public class FeedController {

    @Autowired private FollowRepository followRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private ArticleRepository articleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BlockRepository blockRepository;

    /** GET /feed — 关注用户动态聚合，分页20条，按时间倒序 */
    @GetMapping("")
    public Map<String, Object> getFeed(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            HttpServletRequest request) {

        Integer userId = requireLogin(request);

        // 获取关注用户ID列表
        List<Integer> followingIds = followRepository.findByUserIdOrderByCreateTimeDesc(
                userId, org.springframework.data.domain.Pageable.unpaged())
                .stream().map(Follow::getFollowedUserId)
                .collect(Collectors.toList());

        // 获取被我屏蔽的用户ID列表（排除屏蔽用户的动态）
        List<Integer> blockedUserIds = blockRepository.findBlockedUserIdsByUserId(userId);

        // 过滤掉屏蔽的用户
        List<Integer> visibleUserIds = followingIds.stream()
                .filter(id -> !blockedUserIds.contains(id))
                .collect(Collectors.toList());

        if (visibleUserIds.isEmpty()) {
            return Map.of("items", List.of(), "total", 0L, "pages", 0);
        }

        List<Map<String, Object>> allItems = new ArrayList<>();

        // 1. 关注用户的帖子（最近100条）
        var postPage = postRepository.findByUserIdInOrderByCreateTimeDesc(
                visibleUserIds, PageRequest.of(0, 100));
        for (Post p : postPage) {
            Map<String, Object> item = new HashMap<>();
            item.put("type", "POST");
            item.put("id", p.getId());
            item.put("userId", p.getUserId());
            item.put("title", p.getTitle());
            item.put("content", p.getContent() != null && p.getContent().length() > 200
                    ? p.getContent().substring(0, 197) + "..." : p.getContent());
            item.put("createTime", p.getCreateTime());
            enrichUser(item, p.getUserId());
            allItems.add(item);
        }

        // 2. 关注用户的 AC 提交（最近100条，只取AC的）
        var subPage = submissionRepository.findByUserIdInAndStatusOrderBySubmitTimeDesc(
                visibleUserIds, SubmissionStatus.AC, PageRequest.of(0, 100));
        for (Submission s : subPage.getContent()) {
            Map<String, Object> item = new HashMap<>();
            item.put("type", "SUBMISSION");
            item.put("id", s.getId());
            item.put("userId", s.getUserId());
            item.put("problemId", s.getProblemId());
            item.put("status", "AC");
            item.put("createTime", s.getSubmitTime());
            enrichUser(item, s.getUserId());
            allItems.add(item);
        }

        // 3. 关注用户的文章（最近100条，仅已发布）
        var articlePage = articleRepository.findByUserIdInAndStatusOrderByCreateTimeDesc(
                visibleUserIds, ArticleStatus.PUBLISHED, PageRequest.of(0, 100));
        for (Article a : articlePage.getContent()) {
            Map<String, Object> item = new HashMap<>();
            item.put("type", "ARTICLE");
            item.put("id", a.getId());
            item.put("userId", a.getUserId());
            item.put("title", a.getTitle());
            item.put("summary", a.getSummary());
            item.put("createTime", a.getCreateTime());
            enrichUser(item, a.getUserId());
            allItems.add(item);
        }

        // 按时间倒序排序
        allItems.sort((a, b) -> {
            LocalDateTime ta = (LocalDateTime) a.get("createTime");
            LocalDateTime tb = (LocalDateTime) b.get("createTime");
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return tb.compareTo(ta);
        });

        // 手动分页
        long total = allItems.size();
        int from = (page - 1) * size;
        int to = Math.min(from + size, allItems.size());
        List<Map<String, Object>> pagedItems = (from < allItems.size())
                ? allItems.subList(from, to)
                : List.of();
        int pages = (int) Math.ceil((double) total / size);

        Map<String, Object> result = new HashMap<>();
        result.put("items", pagedItems);
        result.put("total", total);
        result.put("pages", pages);
        return result;
    }

    /** 填充用户信息到 item Map */
    private void enrichUser(Map<String, Object> item, Integer uid) {
        User u = userRepository.findById(uid).orElse(null);
        item.put("username", u != null ? u.getAccount() : ("用户" + uid));
        item.put("avatar", u != null ? u.getAvatar() : null);
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }
}
