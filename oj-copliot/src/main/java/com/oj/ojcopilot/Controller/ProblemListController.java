package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/problemlist")
public class ProblemListController {
    @Autowired private ProblemListRepository problemListRepository;
    @Autowired private ProblemListItemRepository problemListItemRepository;
    @Autowired private ProblemRepository problemRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OperationLogService logService;

    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = new ProblemList();
        pl.setUserId(requireLogin(request));
        pl.setName((String) params.get("name"));
        pl.setDescription((String) params.getOrDefault("description", ""));
        pl.setIsPublic(Boolean.TRUE.equals(params.get("isPublic")));
        problemListRepository.save(pl);
        User u = userRepository.findById(pl.getUserId()).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), ActionType.CREATE, OperationTargetType.PROBLEMLIST, pl.getId(), "创建题单: " + pl.getName(), request);
        result.put("code", 200);
        result.put("message", "创建成功");
        result.put("id", pl.getId());
        return result;
    }

    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @RequestBody Map<String, Object> params, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = problemListRepository.findById(id).orElse(null);
        if (pl == null) { result.put("code", 400); result.put("message", "题单不存在"); return result; }
        Integer userId = requireLogin(request);
        if (!pl.getUserId().equals(userId)) { result.put("code", 403); result.put("message", "无权限"); return result; }
        if (params.containsKey("name")) pl.setName((String) params.get("name"));
        if (params.containsKey("description")) pl.setDescription((String) params.get("description"));
        if (params.containsKey("isPublic")) pl.setIsPublic(Boolean.TRUE.equals(params.get("isPublic")));
        problemListRepository.save(pl);
        result.put("code", 200);
        result.put("message", "更新成功");
        return result;
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, Object> delete(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = problemListRepository.findById(id).orElse(null);
        if (pl == null) { result.put("code", 400); result.put("message", "题单不存在"); return result; }
        if (!pl.getUserId().equals(userId)) { result.put("code", 403); result.put("message", "无权限"); return result; }
        problemListItemRepository.deleteByListId(id);
        problemListRepository.delete(pl);
        User u = userRepository.findById(userId).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), ActionType.DELETE, OperationTargetType.PROBLEMLIST, id, "删除题单: " + pl.getName(), request);
        result.put("code", 200);
        result.put("message", "删除成功");
        return result;
    }

    @GetMapping("/my")
    public List<Map<String, Object>> myLists(@RequestParam(required = false) Integer userId, HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        // 只能查看自己的题单（含私有），不能查看他人的私有题单
        Integer queryUserId = userId != null ? userId : currentUserId;
        List<ProblemList> lists = problemListRepository.findByUserIdOrderByCreateTimeDesc(queryUserId);
        // 非本人查询时过滤私有题单
        boolean isSelf = queryUserId.equals(currentUserId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProblemList pl : lists) {
            if (!isSelf && !Boolean.TRUE.equals(pl.getIsPublic())) continue; // 过滤他人的私有题单
            Map<String, Object> m = new HashMap<>();
            m.put("id", pl.getId());
            m.put("userId", pl.getUserId());
            m.put("name", pl.getName());
            m.put("description", pl.getDescription());
            m.put("isPublic", pl.getIsPublic());
            m.put("createTime", pl.getCreateTime());
            m.put("problemCount", problemListItemRepository.countByListId(pl.getId()));
            result.add(m);
        }
        return result;
    }

    @GetMapping("/{id}")
    public Map<String, Object> getDetail(@PathVariable Integer id, @RequestParam(required = false) Integer userId, HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = problemListRepository.findById(id).orElse(null);
        if (pl == null) { result.put("code", 400); result.put("message", "题单不存在"); return result; }
        Integer currentUserId = (Integer) request.getAttribute("currentUserId");
        if (pl.getIsPublic() != null && !pl.getIsPublic() && (currentUserId == null || !currentUserId.equals(pl.getUserId()))) {
            result.put("code", 403); result.put("message", "无权访问私有题单"); return result;
        }
        result.put("id", pl.getId());
        result.put("userId", pl.getUserId());
        result.put("name", pl.getName());
        result.put("description", pl.getDescription());
        result.put("isPublic", pl.getIsPublic());
        result.put("createTime", pl.getCreateTime());

        List<ProblemListItem> items = problemListItemRepository.findByListIdOrderBySortOrderAscAddedTimeDesc(id);
        List<Map<String, Object>> problems = new ArrayList<>();
        for (ProblemListItem item : items) {
            Problem p = problemRepository.findById(item.getProblemId()).orElse(null);
            if (p == null) continue;
            Map<String, Object> pm = new HashMap<>();
            pm.put("itemId", item.getId());
            pm.put("problemId", p.getId());
            pm.put("title", p.getTitle());
            pm.put("difficulty", p.getDifficulty());
            pm.put("addedTime", item.getAddedTime());
            problems.add(pm);
        }
        result.put("problems", problems);
        result.put("problemCount", problems.size());
        return result;
    }

    @PostMapping("/{id}/add")
    @Transactional
    public Map<String, Object> addProblem(@PathVariable Integer id, @RequestBody Map<String, Object> params,
                                           HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = problemListRepository.findById(id).orElse(null);
        if (pl == null) { result.put("code", 400); result.put("message", "题单不存在"); return result; }
        Integer userId = requireLogin(request);
        if (!pl.getUserId().equals(userId)) { result.put("code", 403); result.put("message", "无权限"); return result; }
        Integer problemId = Integer.valueOf(params.get("problemId").toString());
        if (problemListItemRepository.existsByListIdAndProblemId(id, problemId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "题目已在题单中");
        }
        ProblemListItem item = new ProblemListItem();
        item.setListId(id);
        item.setProblemId(problemId);
        item.setSortOrder(problemListItemRepository.countByListId(id));
        problemListItemRepository.save(item);
        result.put("code", 200);
        result.put("message", "添加成功");
        return result;
    }

    @DeleteMapping("/{id}/remove")
    @Transactional
    public Map<String, Object> removeProblem(@PathVariable Integer id, @RequestParam(required = false) Integer problemId,
                                              HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = problemListRepository.findById(id).orElse(null);
        if (pl == null) { result.put("code", 400); result.put("message", "题单不存在"); return result; }
        Integer userId = requireLogin(request);
        if (!pl.getUserId().equals(userId)) { result.put("code", 403); result.put("message", "无权限"); return result; }
        problemListItemRepository.deleteByListIdAndProblemId(id, problemId);
        result.put("code", 200);
        result.put("message", "移除成功");
        return result;
    }

    @PutMapping("/{id}/reorder")
    @Transactional
    public Map<String, Object> reorder(@PathVariable Integer id, @RequestBody Map<String, Object> params,
                                        HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        ProblemList pl = problemListRepository.findById(id).orElse(null);
        if (pl == null) { result.put("code", 400); result.put("message", "题单不存在"); return result; }
        Integer userId = requireLogin(request);
        if (!pl.getUserId().equals(userId)) { result.put("code", 403); result.put("message", "无权限"); return result; }
        @SuppressWarnings("unchecked")
        List<Integer> orderedIds = (List<Integer>) params.get("orderedIds");
        if (orderedIds == null) { result.put("code", 400); result.put("message", "参数错误"); return result; }
        for (int i = 0; i < orderedIds.size(); i++) {
            ProblemListItem item = problemListItemRepository.findById(orderedIds.get(i)).orElse(null);
            if (item != null && item.getListId().equals(id)) {
                item.setSortOrder(i);
                problemListItemRepository.save(item);
            }
        }
        result.put("code", 200);
        result.put("message", "排序已更新");
        return result;
    }

    @GetMapping("/check")
    public Map<String, Object> checkLists(@RequestParam(required = false) Integer userId, @RequestParam(required = false) Integer problemId,
                                          HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        // 仅管理员可查他人题单，普通用户只能查自己的
        Integer queryUserId = currentUserId;
        if (userId != null) {
            Integer perm = (Integer) request.getAttribute("currentUserPermission");
            if (perm != null && perm > 0) queryUserId = userId;
        }
        if (problemId == null) return Map.of("lists", List.of());
        Map<String, Object> result = new HashMap<>();
        List<ProblemList> lists = problemListRepository.findByUserIdOrderByCreateTimeDesc(queryUserId);
        List<Map<String, Object>> data = new ArrayList<>();
        for (ProblemList pl : lists) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", pl.getId());
            m.put("name", pl.getName());
            m.put("inList", problemListItemRepository.existsByListIdAndProblemId(pl.getId(), problemId));
            data.add(m);
        }
        result.put("code", 200);
        result.put("lists", data);
        return result;
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }
}
