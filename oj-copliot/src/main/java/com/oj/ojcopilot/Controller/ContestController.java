package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.pojo.ContestStatus;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.repository.*;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/contest")
public class ContestController {
    @Autowired private ContestRepository contestRepository;
    @Autowired private ContestProblemRepository cpRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private ContestRegistrationRepository regRepository;
    @Autowired private ProblemRepository problemRepository;
    @Autowired private ContestAnnouncementRepository announcementRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OperationLogService logService;
    @Autowired private JwtUtil jwtUtil;

    @GetMapping("/list")
    public List<Contest> list(@RequestParam(defaultValue = "0") Integer page, @RequestParam(defaultValue = "200") Integer size) {
        List<Contest> contests = contestRepository.findAllByOrderByStartTimeDesc(PageRequest.of(page, size)).getContent();
        LocalDateTime now = LocalDateTime.now();
        for (Contest c : contests) {
            if (now.isBefore(c.getStartTime())) c.setStatus(ContestStatus.UPCOMING);
            else if (now.isAfter(c.getEndTime())) c.setStatus(ContestStatus.ENDED);
            else c.setStatus(ContestStatus.RUNNING);
        }
        return contests;
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Integer id) {
        Contest contest = contestRepository.findById(id).orElse(null);
        if (contest == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "竞赛不存在");
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(contest.getStartTime())) contest.setStatus(ContestStatus.UPCOMING);
        else if (now.isAfter(contest.getEndTime())) contest.setStatus(ContestStatus.ENDED);
        else contest.setStatus(ContestStatus.RUNNING);
        List<ContestProblem> cps = cpRepository.findByContestIdOrderBySortOrder(id);
        List<Map<String, Object>> problems = new ArrayList<>();
        for (ContestProblem cp : cps) {
            Problem p = problemRepository.findById(cp.getProblemId()).orElse(null);
            if (p == null) continue;
            Map<String, Object> item = new HashMap<>();
            item.put("alias", cp.getAlias());
            item.put("problemId", p.getId());
            item.put("title", p.getTitle());
            item.put("difficulty", p.getDifficulty());
            problems.add(item);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("contest", contest);
        result.put("problems", problems);
        return result;
    }

    @PostMapping("/{id}/register")
    public Map<String, Object> register(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> r = new HashMap<>();
        Contest c = contestRepository.findById(id).orElse(null);
        if (c == null) { r.put("ok", false); r.put("msg", "竞赛不存在"); return r; }
        // LOW-13: 计算实时状态（DB中保存的状态可能在比赛开始后已过时）
        LocalDateTime now = LocalDateTime.now();
        if (c.getStartTime() != null && now.isBefore(c.getStartTime())) c.setStatus(ContestStatus.UPCOMING);
        else if (c.getEndTime() != null && now.isAfter(c.getEndTime())) c.setStatus(ContestStatus.ENDED);
        else c.setStatus(ContestStatus.RUNNING);
        if (c.getStatus() == ContestStatus.ENDED) { r.put("ok", false); r.put("msg", "竞赛已结束"); return r; }
        if (c.getStatus() != ContestStatus.RUNNING && c.getStatus() != ContestStatus.UPCOMING) { r.put("ok", false); r.put("msg", "竞赛状态异常"); return r; }
        if (regRepository.existsByUserIdAndContestId(userId, id)) {
            r.put("ok", false); r.put("msg", "已报名"); return r;
        }
        ContestRegistration cr = new ContestRegistration(); cr.setUserId(userId); cr.setContestId(id);
        regRepository.save(cr);
        User u = userRepository.findById(userId).orElse(null);
        if (u != null) logService.logUser(u.getAccount(), ActionType.REGISTER, OperationTargetType.CONTEST, id, "报名竞赛: " + c.getTitle(), request);
        r.put("ok", true); r.put("msg", "报名成功");
        return r;
    }

    @DeleteMapping("/{id}/register")
    public Map<String, Object> cancelRegister(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> r = new HashMap<>();
        ContestRegistration cr = regRepository.findByUserIdAndContestId(userId, id).orElse(null);
        if (cr == null) { r.put("ok", false); r.put("msg", "未报名"); return r; }
        regRepository.delete(cr);
        r.put("ok", true); r.put("msg", "已取消报名");
        return r;
    }

    @GetMapping("/{id}/registered")
    public Map<String, Object> checkRegistered(@PathVariable Integer id, @RequestParam(required = false) Integer userId,
                                               HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        Map<String, Object> r = new HashMap<>();
        r.put("registered", regRepository.existsByUserIdAndContestId(currentUserId, id));
        r.put("count", regRepository.countByContestId(id));
        return r;
    }

    @PostMapping("/create")
    @CacheEvict(value = "contestList", allEntries = true)
    public Contest create(@RequestBody Contest contest, HttpServletRequest request) {
        requireLogin(request);
        // M66: 仅管理员可创建比赛
        String adminAccount = (String) request.getAttribute("admin_account");
        if (adminAccount == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "仅管理员可创建比赛");
        }
        if (contest.getDuration() == null) contest.setDuration(120);
        if (contest.getStartTime() == null) contest.setStartTime(LocalDateTime.now());
        contest.setEndTime(contest.getStartTime().plusMinutes(contest.getDuration()));
        return contestRepository.save(contest);
    }

    @PutMapping("/{id}")
    @CacheEvict(value = "contestList", allEntries = true)
    public Contest update(@PathVariable Integer id, @RequestBody Contest updated, HttpServletRequest request) {
        requireLogin(request);
        // C19: 仅管理员可修改比赛
        if (request.getAttribute("admin_account") == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "仅管理员可修改比赛");
        }
        Contest c = contestRepository.findById(id).orElse(null);
        if (c != null) {
            if (updated.getTitle() != null) c.setTitle(updated.getTitle());
            if (updated.getDescription() != null) c.setDescription(updated.getDescription());
            if (updated.getStartTime() != null) c.setStartTime(updated.getStartTime());
            if (updated.getDuration() != null) c.setDuration(updated.getDuration());
            if (updated.getFormat() != null) c.setFormat(updated.getFormat());
            if (updated.getStartTime() != null || updated.getDuration() != null) {
                c.setEndTime(c.getStartTime().plusMinutes(c.getDuration()));
            }
            contestRepository.save(c);
        }
        return c;
    }

    @PostMapping("/{id}/problems")
    public String addProblems(@PathVariable Integer id, @RequestBody List<Map<String, Object>> items, HttpServletRequest request) {
        requireLogin(request);
        // C23: 仅管理员可添加比赛题目
        if (request.getAttribute("admin_account") == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "仅管理员可管理比赛题目");
        }
        for (Map<String, Object> item : items) {
            ContestProblem cp = new ContestProblem();
            cp.setContestId(id);
            cp.setProblemId(Integer.valueOf(item.get("problemId").toString()));
            cp.setAlias(item.get("alias").toString());
            cp.setSortOrder(Integer.valueOf(item.get("sortOrder").toString()));
            cpRepository.save(cp);
        }
        return "OK";
    }

    @DeleteMapping("/{id}")
    @CacheEvict(value = "contestList", allEntries = true)
    @org.springframework.transaction.annotation.Transactional
    public String delete(@PathVariable Integer id, HttpServletRequest request) {
        requireLogin(request);
        // C24: 仅管理员可删除比赛
        if (request.getAttribute("admin_account") == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "仅管理员可删除比赛");
        }
        // M-BIZ-3: 级联删除关联数据
        announcementRepository.deleteByContestId(id);
        cpRepository.deleteByContestId(id);
        regRepository.deleteByContestId(id);
        contestRepository.deleteById(id);
        return "已删除";
    }

    // --- Announcements ---

    @GetMapping("/{id}/announcements")
    public List<ContestAnnouncement> announcements(@PathVariable Integer id) {
        return announcementRepository.findByContestIdOrderByCreateTimeDesc(id);
    }

    // --- Submission Stats (per-problem counts for contest) ---

    @GetMapping("/{id}/submission-stats")
    public Map<Integer, Map<String, Object>> submissionStats(@PathVariable Integer id) {
        List<Submission> subs = submissionRepository.findByContestId(id);
        Map<Integer, List<Submission>> grouped = subs.stream()
            .collect(Collectors.groupingBy(Submission::getProblemId));
        Map<Integer, Map<String, Object>> stats = new HashMap<>();
        for (Map.Entry<Integer, List<Submission>> e : grouped.entrySet()) {
            int pid = e.getKey();
            List<Submission> list = e.getValue();
            long total = list.size();
            long ac = list.stream().filter(s -> s.getStatus() == SubmissionStatus.AC).count();
            Map<String, Object> m = new HashMap<>();
            m.put("total", total);
            m.put("ac", ac);
            stats.put(pid, m);
        }
        return stats;
    }

    @GetMapping("/{id}/ranking")
    @org.springframework.cache.annotation.Cacheable(value = "contestRanking", key = "#id")
    public Map<String, Object> ranking(@PathVariable Integer id) {
        Contest contest = contestRepository.findById(id).orElse(null);
        if (contest == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "竞赛不存在");

        List<Submission> subs = submissionRepository.findByContestId(id).stream()
            .filter(s -> !s.isPractice()) // 过滤练习模式提交
            .collect(Collectors.toList());
        Map<Integer, List<Submission>> userSubs = subs.stream()
            .collect(Collectors.groupingBy(Submission::getUserId));

        // Per-problem stats for header
        Map<Integer, Map<String, Object>> problemStats = new HashMap<>();
        for (Submission s : subs) {
            if (s.getSubmitTime() != null && !s.getSubmitTime().isAfter(contest.getEndTime())) {
                int pid = s.getProblemId();
                Map<String, Object> ps = problemStats.computeIfAbsent(pid, k -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("ac", 0); m.put("total", 0);
                    m.put("attemptedUsers", new HashSet<Integer>());
                    m.put("acUsers", new HashSet<Integer>());
                    m.put("firstSolve", Integer.MAX_VALUE);
                    m.put("lastSolve", 0);
                    return m;
                });
                ps.put("total", (int)ps.get("total") + 1);
                if (s.getStatus() != SubmissionStatus.PENDING && s.getStatus() != SubmissionStatus.CE) {
                    ((HashSet<Integer>)ps.get("attemptedUsers")).add(s.getUserId());
                }
                if (s.getStatus() == SubmissionStatus.AC) {
                    ((HashSet<Integer>)ps.get("acUsers")).add(s.getUserId());
                    long min = s.getSubmitTime().isAfter(contest.getStartTime())
                        ? ChronoUnit.MINUTES.between(contest.getStartTime(), s.getSubmitTime()) : 0;
                    if ((int)min < (int)ps.get("firstSolve")) ps.put("firstSolve", (int)min);
                    if ((int)min > (int)ps.get("lastSolve")) ps.put("lastSolve", (int)min);
                }
            }
        }
        // Clean up stats
        for (Map<String, Object> ps : problemStats.values()) {
            ps.put("ac", ((HashSet<Integer>)ps.remove("acUsers")).size());
            ps.put("attempted", ((HashSet<Integer>)ps.remove("attemptedUsers")).size());
            if ((int)ps.get("firstSolve") == Integer.MAX_VALUE) ps.put("firstSolve", null);
            if ((int)ps.get("lastSolve") == 0) ps.put("lastSolve", null);
        }

        List<Map<String, Object>> ranking = new ArrayList<>();
        boolean isOI = contest.getFormat() == ContestFormat.OI;

        for (Map.Entry<Integer, List<Submission>> entry : userSubs.entrySet()) {
            int userId = entry.getKey();
            List<Submission> us = entry.getValue();

            // Per-problem details: attempts (before first AC) + AC time
            Map<Integer, Integer> attempts = new HashMap<>();
            Map<Integer, String> acTime = new HashMap<>();
            Map<Integer, Submission> firstAC = new HashMap<>();
            Map<Integer, Integer> failsForPenalty = new HashMap<>();
            // OI 模式：每题取最高分
            Map<Integer, Integer> problemScores = new HashMap<>();

            for (Submission s : us) {
                if (s.getSubmitTime() == null) continue;
                if (s.getSubmitTime().isAfter(contest.getEndTime())) continue;
                int pid = s.getProblemId();

                // OI 模式：记录每题最高分
                if (isOI) {
                    int currentBest = problemScores.getOrDefault(pid, 0);
                    int thisScore = (s.getScore() != null) ? s.getScore() : 0;
                    if (thisScore > currentBest) {
                        problemScores.put(pid, thisScore);
                    }
                }

                if (s.getStatus() == SubmissionStatus.AC) {
                    if (!firstAC.containsKey(pid)) {
                        firstAC.put(pid, s);
                        long minutes = s.getSubmitTime().isAfter(contest.getStartTime())
                            ? ChronoUnit.MINUTES.between(contest.getStartTime(), s.getSubmitTime())
                            : 0;
                        acTime.put(pid, formatMinutes(minutes));
                    }
                }
                if (!firstAC.containsKey(pid)) {
                    if (s.getStatus() != SubmissionStatus.PENDING && s.getStatus() != SubmissionStatus.CE) {
                        attempts.put(pid, attempts.getOrDefault(pid, 0) + 1);
                        failsForPenalty.put(pid, failsForPenalty.getOrDefault(pid, 0) + 1);
                    }
                }
            }

            int solved = firstAC.size();
            long penalty = 0;
            int totalScore = 0;
            if (isOI) {
                // OI 模式：累计每题最高分
                totalScore = problemScores.values().stream().mapToInt(Integer::intValue).sum();
            } else {
                // ACM 模式：计算罚时
                for (Map.Entry<Integer, Submission> ac : firstAC.entrySet()) {
                    int pid = ac.getKey();
                    long minutes = ac.getValue().getSubmitTime().isAfter(contest.getStartTime())
                        ? ChronoUnit.MINUTES.between(contest.getStartTime(), ac.getValue().getSubmitTime())
                        : 0;
                    int wrongs = failsForPenalty.getOrDefault(pid, 0);
                    penalty += minutes + wrongs * 20L;
                }
                // 用 solved 作为 totalScore（用于统一排序）
                totalScore = solved;
            }

            // Build per-problem details map
            Map<Integer, Map<String, Object>> details = new HashMap<>();
            for (int pid : attempts.keySet()) {
                Map<String, Object> d = new HashMap<>();
                d.put("attempts", attempts.getOrDefault(pid, 0));
                d.put("ac", false);
                if (isOI) d.put("score", problemScores.getOrDefault(pid, 0));
                details.put(pid, d);
            }
            for (Map.Entry<Integer, Submission> ac : firstAC.entrySet()) {
                int pid = ac.getKey();
                Map<String, Object> d = details.getOrDefault(pid, new HashMap<>());
                int totalAttempts = attempts.getOrDefault(pid, 0) + 1;
                d.put("attempts", totalAttempts);
                d.put("ac", true);
                d.put("acTime", acTime.get(pid));
                if (isOI) d.put("score", problemScores.getOrDefault(pid, 0));
                // 判断是否为首个AC
                Submission acSub = ac.getValue();
                long acMinutes = acSub.getSubmitTime().isAfter(contest.getStartTime())
                    ? ChronoUnit.MINUTES.between(contest.getStartTime(), acSub.getSubmitTime()) : 0;
                Map<String, Object> ps = problemStats.get(pid);
                if (ps != null && ps.get("firstSolve") instanceof Integer) {
                    d.put("firstSolve", acMinutes == (int)ps.get("firstSolve"));
                }
                details.put(pid, d);
            }
            // OI 模式：补充有得分但无 AC 的题目详情
            if (isOI) {
                for (Map.Entry<Integer, Integer> pse : problemScores.entrySet()) {
                    int pid = pse.getKey();
                    if (!details.containsKey(pid)) {
                        Map<String, Object> d = new HashMap<>();
                        d.put("attempts", attempts.getOrDefault(pid, 0));
                        d.put("ac", false);
                        d.put("score", pse.getValue());
                        details.put(pid, d);
                    }
                }
            }

            // Get username and team
            User user = userRepository.findById(userId).orElse(null);
            String username = user != null ? user.getAccount() : ("用户" + userId);
            String team = user != null && user.getTeamGroup() != null ? user.getTeamGroup() : "";

            Map<String, Object> row = new HashMap<>();
            row.put("userId", userId);
            row.put("username", username);
            row.put("team", team);
            row.put("solved", solved);
            row.put("penalty", penalty);
            row.put("score", totalScore);
            row.put("details", details);
            ranking.add(row);
        }
        // 补充注册但零提交的用户
        java.util.Set<Integer> rankedUserIds = userSubs.keySet();
        for (ContestRegistration reg : regRepository.findByContestId(id)) {
            if (!rankedUserIds.contains(reg.getUserId())) {
                User user = userRepository.findById(reg.getUserId()).orElse(null);
                String username = user != null ? user.getAccount() : ("用户" + reg.getUserId());
                String team = user != null && user.getTeamGroup() != null ? user.getTeamGroup() : "";
                Map<String, Object> row = new HashMap<>();
                row.put("userId", reg.getUserId());
                row.put("username", username);
                row.put("team", team);
                row.put("solved", 0);
                row.put("penalty", 0L);
                row.put("score", 0);
                row.put("details", new HashMap<>());
                ranking.add(row);
            }
        }

        // 排序：OI 按 score 降序 + 罚时升序；ACM 按 solved 降序 + 罚时升序
        ranking.sort((a, b) -> {
            int sc = Integer.compare((int) b.get("score"), (int) a.get("score"));
            if (sc != 0) return sc;
            return Long.compare((long) a.get("penalty"), (long) b.get("penalty"));
        });
        int rank = 1, prevScore = -1;
        long prevPenalty = -1;
        for (int i = 0; i < ranking.size(); i++) {
            Map<String, Object> r = ranking.get(i);
            int score = (int) r.get("score");
            long p = (long) r.get("penalty");
            if (score != prevScore || p != prevPenalty) rank = i + 1;
            r.put("rank", rank);
            r.put("penaltyDisplay", formatMinutes(p));
            prevScore = score; prevPenalty = p;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("ranking", ranking);
        result.put("stats", problemStats);
        result.put("format", isOI ? "OI" : "ACM");
        return result;
    }

    private String formatMinutes(long minutes) {
        long h = minutes / 60;
        long m = minutes % 60;
        return h > 0 ? h + ":" + String.format("%02d", m) : String.valueOf(m);
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }
}
