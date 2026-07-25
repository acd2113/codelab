package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.Bookmark;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.BookmarkRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/bookmark")
public class BookmarkController {
    @Autowired private BookmarkRepository bookmarkRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OperationLogService logService;

    @PostMapping("/toggle")
    @Transactional
    public Map<String, Object> toggle(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Integer problemId = Integer.valueOf(params.get("problemId").toString());
        Map<String, Object> result = new HashMap<>();

        boolean wasBookmarked = bookmarkRepository.existsByUserIdAndProblemId(userId, problemId);
        if (wasBookmarked) {
            bookmarkRepository.deleteByUserIdAndProblemId(userId, problemId);
            result.put("bookmarked", false);
        } else {
            Bookmark b = new Bookmark();
            b.setUserId(userId);
            b.setProblemId(problemId);
            try {
                bookmarkRepository.save(b);
                result.put("bookmarked", true);
            } catch (DataIntegrityViolationException e) {
                // 并发请求已创建，返回已收藏状态
                result.put("bookmarked", true);
            }
        }
        User u = userRepository.findById(userId).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), wasBookmarked ? ActionType.UNBOOKMARK : ActionType.BOOKMARK, OperationTargetType.BOOKMARK, problemId, (wasBookmarked ? "取消收藏" : "收藏") + "题目 #" + problemId, request);
        result.put("code", 200);
        return result;
    }

    @GetMapping("/check")
    public Map<String, Object> check(@RequestParam(required = false) Integer userId, @RequestParam(required = false) Integer problemId,
                                     HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        if (problemId == null) return Map.of("bookmarked", false);
        Map<String, Object> result = new HashMap<>();
        result.put("bookmarked", bookmarkRepository.existsByUserIdAndProblemId(currentUserId, problemId));
        result.put("code", 200);
        return result;
    }

    @GetMapping("/my")
    public Map<String, Object> myBookmarks(HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("bookmarks", bookmarkRepository.findByUserIdOrderByCreateTimeDesc(userId));
        return result;
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }
}
