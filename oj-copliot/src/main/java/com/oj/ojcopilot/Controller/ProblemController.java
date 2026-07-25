package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.ProblemService;
import com.oj.ojcopilot.enums.JudgeMode;
import com.oj.ojcopilot.pojo.Difficulty;
import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.ProblemVersion;
import com.oj.ojcopilot.pojo.TestCase;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.repository.ProblemRepository;
import com.oj.ojcopilot.repository.SubmissionRepository;
import com.oj.ojcopilot.repository.TestCaseRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/problem")
public class ProblemController {
    @Autowired
    private ProblemService problemService;
    @Autowired
    private ProblemRepository problemRepository;
    @Autowired
    private TestCaseRepository testCaseRepository;
    @Autowired
    private SubmissionRepository submissionRepository;

    private Problem parseProblem(Map<String, Object> params, Integer userId) {
        Problem problem = new Problem();
        if (params.containsKey("id") && params.get("id") != null)
            problem.setId(Integer.valueOf(params.get("id").toString()));
        problem.setUserId(userId);
        problem.setTitle((String) params.get("title"));
        problem.setDescription((String) params.getOrDefault("description", ""));
        problem.setInputDesc((String) params.getOrDefault("inputDesc", ""));
        problem.setOutputDesc((String) params.getOrDefault("outputDesc", ""));
        if (params.get("timeLimit") != null)
            problem.setTimeLimit(Integer.valueOf(params.get("timeLimit").toString()));
        if (params.get("memoryLimit") != null)
            problem.setMemoryLimit(Integer.valueOf(params.get("memoryLimit").toString()));
        String diffStr = (String) params.getOrDefault("difficulty", "EASY");
        try {
            problem.setDifficulty(Difficulty.valueOf(diffStr.toUpperCase()));
        } catch (IllegalArgumentException e) {
            problem.setDifficulty(Difficulty.EASY);
        }
        if (params.containsKey("tags") && params.get("tags") != null)
            problem.setTags((String) params.get("tags"));
        return problem;
    }

    private void saveTestCases(Integer problemId, Object tcObj) {
        if (tcObj instanceof List) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> testCases = (List<Map<String, Object>>) tcObj;
            for (Map<String, Object> tc : testCases) {
                TestCase t = new TestCase();
                t.setProblemId(problemId);
                t.setInputData((String) tc.get("inputData"));
                t.setOutputData((String) tc.get("outputData"));
                t.setIsShow(tc.get("isShow") instanceof Boolean ? (Boolean) tc.get("isShow") : true);
                t.setSortOrder(tc.get("sortOrder") != null ? Integer.valueOf(tc.get("sortOrder").toString()) : 0);
                // SPJ 支持
                if (tc.containsKey("judgeMode") && tc.get("judgeMode") != null) {
                    try {
                        t.setJudgeMode(JudgeMode.fromDbValue(tc.get("judgeMode").toString()));
                    } catch (IllegalArgumentException e) {
                        t.setJudgeMode(JudgeMode.STANDARD);
                    }
                }
                if (tc.containsKey("spjCode") && tc.get("spjCode") != null) {
                    t.setSpjCode((String) tc.get("spjCode"));
                }
                // OI 计分
                if (tc.containsKey("score") && tc.get("score") != null) {
                    t.setScore(Integer.valueOf(tc.get("score").toString()));
                }
                // F43: 样例说明
                if (tc.containsKey("explanation") && tc.get("explanation") != null) {
                    t.setExplanation((String) tc.get("explanation"));
                }
                testCaseRepository.save(t);
            }
        }
    }

    private Map<String, Object> ok(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", 200);
        m.put("message", msg);
        return m;
    }

    @PostMapping("/create")
    public Map<String, Object> createProblem(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        // M65: 检查题目创建权限
        if (!hasProblemPermission(request)) {
            return Map.of("code", 403, "message", "无权限创建题目");
        }
        Problem problem = parseProblem(params, userId);
        String result = problemService.createProblem(problem);
        if ("题目创建成功".equals(result)) {
            saveTestCases(problem.getId(), params.get("testCases"));
            return ok(result);
        }
        Map<String, Object> err = new HashMap<>();
        err.put("code", 400);
        err.put("message", result);
        return err;
    }

    @PutMapping("/update")
    public Map<String, Object> updateProblem(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        // C20: 检查题目管理权限
        if (!hasProblemPermission(request)) {
            return Map.of("code", 403, "message", "无权限修改题目");
        }
        Problem problem = parseProblem(params, userId);
        if (problem.getId() == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("code", 400);
            err.put("message", "题目ID不能为空");
            return err;
        }
        String result = problemService.updateProblem(problem);
        if ("更新成功".equals(result)) {
            // 创建版本快照
            Problem updated = problemService.findByid(problem.getId());
            if (updated != null) {
                problemService.createVersion(updated);
            }
            testCaseRepository.deleteByProblemId(problem.getId());
            saveTestCases(problem.getId(), params.get("testCases"));
            return ok(result);
        }
        Map<String, Object> err = new HashMap<>();
        err.put("code", 400);
        err.put("message", result);
        return err;
    }

    @GetMapping("/list")
    public Object listProblems(
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "50") Integer size,
            @RequestParam(required = false) String minDifficulty,
            @RequestParam(required = false) String maxDifficulty) {
        // F42: 难度范围搜索
        List<Difficulty> diffLevels = Arrays.asList(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD);
        int minIdx = 0, maxIdx = 2;
        if (minDifficulty != null) {
            try { minIdx = diffLevels.indexOf(Difficulty.valueOf(minDifficulty.toUpperCase())); if (minIdx < 0) minIdx = 0; }
            catch (IllegalArgumentException e) { /* ignore invalid */ }
        }
        if (maxDifficulty != null) {
            try { maxIdx = diffLevels.indexOf(Difficulty.valueOf(maxDifficulty.toUpperCase())); if (maxIdx < 0) maxIdx = 2; }
            catch (IllegalArgumentException e) { /* ignore invalid */ }
        }
        if (minIdx > maxIdx) { int tmp = minIdx; minIdx = maxIdx; maxIdx = tmp; }
        List<Difficulty> allowed = diffLevels.subList(minIdx, maxIdx + 1);

        var pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by("id").descending());
        var p = problemRepository.findAll(pageable);
        // 按难度过滤
        List<Problem> filtered = p.getContent().stream()
                .filter(prob -> prob.getDifficulty() != null && allowed.contains(prob.getDifficulty()))
                .collect(Collectors.toList());
        long totalFiltered = problemRepository.findAll().stream()
                .filter(prob -> prob.getDifficulty() != null && allowed.contains(prob.getDifficulty()))
                .count();
        return Map.of("problems", filtered, "total", totalFiltered, "pages",
                Math.max(1, (int) Math.ceil((double) totalFiltered / size)));
    }

    @DeleteMapping("/delete/{id}")
    public Object deleteProblem(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        // M65: 检查题目管理权限
        if (!hasProblemPermission(request)) {
            return Map.of("code", 403, "message", "无权限删除题目");
        }
        return problemService.delete(id);
    }

    @GetMapping("/{id}")
    public Object findProblemById(@PathVariable Integer id) {
        return problemService.findByid(id);
    }

    @GetMapping("/sample/{id}")
    public Object findSampleIO(@PathVariable Integer id) {
        return testCaseRepository.findByProblemIdAndIsShowTrueOrderBySortOrder(id);
    }

    @GetMapping("/{id}/testcases")
    public Object findAllTestCases(@PathVariable Integer id, HttpServletRequest request) {
        requireLogin(request);
        // H-AUTH-4: 仅题目所有者或管理员(problemPermission>0)可查看全部测试用例
        if (!hasProblemPermission(request)) {
            Problem problem = problemRepository.findById(id).orElse(null);
            if (problem == null) return List.of();
            Integer currentUserId = (Integer) request.getAttribute("currentUserId");
            if (!currentUserId.equals(problem.getUserId())) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "无权限查看测试用例");
            }
        }
        return testCaseRepository.findByProblemIdOrderBySortOrder(id);
    }

    @GetMapping("/my")
    public Object myProblems(@RequestParam(required = false) Integer userId, HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        // 仅管理员(problemPermission>0)可查他人题目，普通用户只能查自己的
        Integer queryUserId = currentUserId;
        if (userId != null) {
            Integer perm = (Integer) request.getAttribute("currentUserPermission");
            if (perm != null && perm > 0) queryUserId = userId;
        }
        return problemService.findByUserId(queryUserId);
    }

    @GetMapping("/tags")
    public Object allTags() {
        return problemService.findAllTags();
    }

    @GetMapping("/passrate/{id}")
    public Object passrate(@PathVariable Integer id) {
        return problemService.passrate(id);
    }

    @GetMapping("/search")
    public List<Map<String, Object>> search(@RequestParam String keyword) {
        return problemService.search(keyword).stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("difficulty", p.getDifficulty());
            m.put("tags", p.getTags());
            m.put("timeLimit", p.getTimeLimit());
            m.put("memoryLimit", p.getMemoryLimit());
            m.put("passRate", problemService.passrate(p.getId()));
            return m;
        }).collect(Collectors.toList());
    }

    @GetMapping("/batch")
    public List<Map<String, Object>> batchProblems(@RequestParam String ids) {
        // 限制批量查询数量上限，防止DoS
        String[] parts = ids.split(",");
        if (parts.length > 100) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "批量查询最多支持100个ID");
        }
        List<Integer> idList = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            try {
                idList.add(Integer.valueOf(trimmed));
            } catch (NumberFormatException e) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "无效的ID格式: " + trimmed);
            }
        }
        return problemRepository.findAllById(idList).stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("difficulty", p.getDifficulty());
            m.put("tags", p.getTags());
            return m;
        }).collect(Collectors.toList());
    }

    // ==================== F44: 题目推荐 ====================

    /** GET /problem/recommend?userId=&problemId= — 返回同标签+同难度+用户未AC的题目，最多5题 */
    @GetMapping("/recommend")
    public List<Map<String, Object>> recommend(@RequestParam(required = false) Integer userId, @RequestParam(required = false) Integer problemId) {
        if (userId == null || problemId == null) return List.of();
        Problem current = problemRepository.findById(problemId).orElse(null);
        if (current == null) return List.of();

        // 获取用户已AC的题目ID集合
        Set<Integer> acProblemIds = submissionRepository.findByUserIdOrderBySubmitTimeDesc(userId).stream()
                .filter(s -> s.getStatus() == SubmissionStatus.AC)
                .map(s -> s.getProblemId())
                .filter(pid -> pid != null)
                .collect(Collectors.toSet());

        // 解析当前题目的标签
        Set<String> currentTags = new HashSet<>();
        if (current.getTags() != null && !current.getTags().isBlank()) {
            for (String t : current.getTags().split(",")) {
                String trimmed = t.trim();
                if (!trimmed.isEmpty()) currentTags.add(trimmed);
            }
        }

        Difficulty currentDiff = current.getDifficulty();

        // 遍历所有题目，找同标签+同难度+用户未AC
        List<Problem> all = problemRepository.findAll();
        List<Problem> candidates = new ArrayList<>();
        for (Problem p : all) {
            if (p.getId().equals(problemId)) continue; // 排除当前题目
            if (acProblemIds.contains(p.getId())) continue; // 排除已AC的
            if (currentDiff != null && currentDiff != p.getDifficulty()) continue; // 同难度
            // 检查是否有共同标签
            Set<String> pTags = new HashSet<>();
            if (p.getTags() != null && !p.getTags().isBlank()) {
                for (String t : p.getTags().split(",")) {
                    String trimmed = t.trim();
                    if (!trimmed.isEmpty()) pTags.add(trimmed);
                }
            }
            // 至少有一个共同标签
            boolean hasCommonTag = currentTags.isEmpty() || pTags.isEmpty() ||
                    pTags.stream().anyMatch(currentTags::contains);
            if (hasCommonTag) {
                candidates.add(p);
            }
        }

        // 打乱顺序取最多5题
        Collections.shuffle(candidates);
        return candidates.stream().limit(5).map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("difficulty", p.getDifficulty() != null ? p.getDifficulty().name() : null);
            m.put("tags", p.getTags());
            m.put("passRate", problemService.passrate(p.getId()));
            return m;
        }).collect(Collectors.toList());
    }

    // ==================== 版本管理 ====================

    /** GET /problem/{id}/versions — 获取版本列表 */
    @GetMapping("/{id}/versions")
    public List<Map<String, Object>> listVersions(@PathVariable Integer id,
                                              @RequestParam(defaultValue = "5") Integer limit,
                                              HttpServletRequest request) {
        requireLogin(request);
        // H33: 版本管理需题目权限
        if (!hasProblemPermission(request)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "无权限查看版本历史");
        }
        List<ProblemVersion> versions = problemService.getVersions(id, limit);
        return versions.stream().map(v -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", v.getId());
            m.put("version", v.getVersion());
            m.put("title", v.getTitle());
            m.put("createTime", v.getCreateTime());
            return m;
        }).collect(Collectors.toList());
    }

    /** GET /problem/{id}/versions/{versionId} — 获取指定版本内容 */
    @GetMapping("/{id}/versions/{versionId}")
    public Map<String, Object> getVersion(@PathVariable Integer id,
                                       @PathVariable Integer versionId,
                                       HttpServletRequest request) {
        requireLogin(request);
        ProblemVersion v = problemService.getVersion(versionId, id);
        if (v == null) return Map.of("error", "版本不存在");
        Map<String, Object> m = new HashMap<>();
        m.put("id", v.getId());
        m.put("version", v.getVersion());
        m.put("title", v.getTitle());
        m.put("description", v.getDescription());
        m.put("inputDesc", v.getInputDesc());
        m.put("outputDesc", v.getOutputDesc());
        m.put("timeLimit", v.getTimeLimit());
        m.put("memoryLimit", v.getMemoryLimit());
        m.put("difficulty", v.getDifficulty() != null ? v.getDifficulty().name() : null);
        m.put("tags", v.getTags());
        m.put("constraints", v.getConstraints());
        m.put("createTime", v.getCreateTime());
        return m;
    }

    /** POST /problem/{id}/versions/{versionId}/restore — 恢复指定版本 */
    @PostMapping("/{id}/versions/{versionId}/restore")
    public Map<String, Object> restoreVersion(@PathVariable Integer id,
                                           @PathVariable Integer versionId,
                                           HttpServletRequest request) {
        requireLogin(request);
        Problem restored = problemService.restoreVersion(versionId, id);
        if (restored == null) return Map.of("ok", false, "msg", "版本不存在");
        // 恢复后创建新版本记录（记录恢复操作）
        problemService.createVersion(restored);
        return Map.of("ok", true);
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    /** M65: 检查用户是否有题目管理权限 */
    private boolean hasProblemPermission(HttpServletRequest request) {
        Integer perm = (Integer) request.getAttribute("currentUserPermission");
        return perm != null && perm > 0;
    }
}
