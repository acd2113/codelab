package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.Service.SubmissionService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.config.RabbitMQConfig;
import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.ContestRepository;
import com.oj.ojcopilot.repository.SubmissionRepository;
import com.oj.ojcopilot.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

@RestController
@RequestMapping("/submission")
public class SubmitController {
    private static final int MAX_CODE_LENGTH = 65536;
    @Autowired private SubmissionService submissionService;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private com.oj.ojcopilot.Service.JudgeService judgeService;
    @Autowired private OperationLogService logService;
    @Autowired private ContestRepository contestRepository;

    @Autowired private UserRepository userRepository;

    private Integer requireLogin(HttpServletRequest request) {
        Integer uid = (Integer) request.getAttribute("currentUserId");
        if (uid == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return uid;
    }

    @PostMapping("/submit")
    @org.springframework.transaction.annotation.Transactional
    public Integer submit(@RequestBody Submission submission, HttpServletRequest request) {
        submission.setUserId(requireLogin(request));
        // 5秒冷却时间：防止重复提交
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        var lastSub = submissionRepository.findTopByUserIdOrderBySubmitTimeDesc(submission.getUserId());
        if (lastSub.isPresent() && java.time.Duration.between(lastSub.get().getSubmitTime(), now).getSeconds() < 5) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "提交过于频繁，请稍后再试");
        }
        // 比赛提交时间窗口校验（练习模式跳过）
        if (submission.getContestId() != null && !submission.isPractice()) {
            var contest = contestRepository.findById(submission.getContestId()).orElse(null);
            if (contest == null) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "竞赛不存在");
            }
            if (now.isBefore(contest.getStartTime())) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "竞赛尚未开始");
            }
            if (now.isAfter(contest.getEndTime())) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "竞赛已结束，无法提交");
            }
        }
        if (submission.getCode() != null && submission.getCode().length() > MAX_CODE_LENGTH)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "代码长度超过限制(最大64KB)");
        submission.setStatus(SubmissionStatus.PENDING);
        submissionRepository.save(submission);
        // ⚠️ 必须在事务提交后再发消息，否则消费者可能找不到记录
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
            new org.springframework.transaction.support.TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    if (submission.getContestId() != null) {
                        rabbitTemplate.convertAndSend(RabbitMQConfig.JUDGE_PRIORITY_QUEUE, String.valueOf(submission.getId()));
                    } else {
                        rabbitTemplate.convertAndSend(RabbitMQConfig.JUDGE_QUEUE, String.valueOf(submission.getId()));
                    }
                }
            }
        );
        String username = (String) request.getAttribute("currentUsername");
        if (username == null && submission.getUserId() != null) {
            var u = userRepository.findById(submission.getUserId()).orElse(null);
            if (u != null) username = u.getAccount();
        }
        if (username != null) logService.logUser(username, ActionType.CREATE, OperationTargetType.SUBMISSION, submission.getId(), "提交代码，题目ID: " + submission.getProblemId(), request);
        return submission.getId();
    }

    @GetMapping("/result/{id}")
    public Submission result(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Submission submission = submissionService.findByid(id);
        if (submission == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "提交记录不存在");
        }
        // F86: 隐私设置 — 如果提交者关闭了代码可见性，且查看者不是本人，则隐藏代码
        if (!userId.equals(submission.getUserId())) {
            User owner = userRepository.findById(submission.getUserId()).orElse(null);
            if (owner != null && Boolean.FALSE.equals(owner.getShowSubmissionCode())) {
                submission.setCode(null);
            }
        }
        return submission;
    }

    @GetMapping("/my-submissions")
    public List<Submission> mySubmissions(HttpServletRequest request) {
        Integer userId = requireLogin(request);
        return submissionService.findmyAll(userId);
    }

    @GetMapping("/my-submissions-paged")
    public Map<String, Object> mySubmissionsPaged(HttpServletRequest request,
                                                   @RequestParam(defaultValue = "1") Integer page,
                                                   @RequestParam(defaultValue = "20") Integer size) {
        Integer userId = requireLogin(request);
        Map<String, Object> result = new java.util.HashMap<>();
        var pageable = org.springframework.data.domain.PageRequest.of(page - 1, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "submitTime"));
        var p = submissionRepository.findByUserId(userId, pageable);
        result.put("submissions", p.getContent());
        result.put("total", p.getTotalElements());
        result.put("pages", p.getTotalPages());
        return result;
    }

    @GetMapping("/contest/{contestId}")
    public List<Submission> contestSubmissions(@PathVariable Integer contestId, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        return submissionRepository.findByContestId(contestId).stream()
                .filter(s -> userId.equals(s.getUserId())).toList();
    }

    @PostMapping("/run")
    public Map<String, Object> run(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        requireLogin(request);
        String language = (String) body.get("language");
        String code = (String) body.get("code");
        if (code != null && code.length() > MAX_CODE_LENGTH)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "代码长度超过限制(最大64KB)");
        String input = (String) body.getOrDefault("input", "");
        return judgeService.runCode(language, code, input);
    }

    @GetMapping("/history")
    public List<Map<String, Object>> history(HttpServletRequest request) {
        Integer userId = requireLogin(request);
        List<Object[]> rows = submissionRepository.countDailyByUserId(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("date", row[0].toString());
            entry.put("count", ((Number) row[1]).intValue());
            result.add(entry);
        }
        return result;
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadCode(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Submission submission = submissionRepository.findById(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "提交记录不存在"));
        if (!userId.equals(submission.getUserId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.FORBIDDEN, "无权下载此代码");
        }
        String ext = switch (submission.getLanguage()) {
            case JAVA -> ".java";
            case CPP -> ".cpp";
            case C -> ".c";
            case PYTHON -> ".py";
            case GO -> ".go";
        };
        String filename = "submission-" + id + ext;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build());
        headers.setContentType(MediaType.TEXT_PLAIN);
        return new ResponseEntity<>(submission.getCode().getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }

    /** F46: 获取当前用户对某题目的最近提交（用于对比选择，限制50条） */
    @GetMapping("/my-for-problem")
    public List<Map<String, Object>> mySubmissionsForProblem(@RequestParam(required = false) Integer problemId, HttpServletRequest request) {
        if (problemId == null) return List.of();
        Integer userId = requireLogin(request);
        // M-LEAK-3: 限制返回数量，不再加载全量提交
        var pageable = org.springframework.data.domain.PageRequest.of(0, 50,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "submitTime"));
        List<Submission> subs = submissionRepository.findByUserIdAndProblemId(userId, problemId, pageable).getContent();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Submission s : subs) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", s.getId());
            item.put("status", s.getStatus().name());
            item.put("language", s.getLanguage().name());
            item.put("submitTime", s.getSubmitTime() != null ? s.getSubmitTime().toString() : null);
            item.put("code", s.getCode());
            result.add(item);
        }
        return result;
    }

    /** F47: 每题用户统计 — 最佳用时/内存/尝试次数/首次AC */
    @GetMapping("/my-stats/{problemId}")
    public Map<String, Object> myProblemStats(@PathVariable Integer problemId, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Object[] row = submissionRepository.findUserProblemStats(userId, problemId);
        Map<String, Object> result = new HashMap<>();
        if (row != null) {
            try { result.put("bestTime", row[0] != null ? Integer.valueOf(row[0].toString()) : null); } catch (Exception e) { result.put("bestTime", null); }
            try { result.put("bestMemory", row[1] != null ? Integer.valueOf(row[1].toString()) : null); } catch (Exception e) { result.put("bestMemory", null); }
            try { result.put("attempts", row[2] != null ? Integer.valueOf(row[2].toString()) : 0); } catch (Exception e) { result.put("attempts", 0); }
            try { result.put("acCount", row[3] != null ? Integer.valueOf(row[3].toString()) : 0); } catch (Exception e) { result.put("acCount", 0); }
            try { result.put("firstAcTime", (row.length > 4 && row[4] != null) ? row[4].toString() : null); } catch (Exception e) { result.put("firstAcTime", null); }
        } else {
            result.put("attempts", 0);
            result.put("acCount", 0);
        }
        return result;
    }

    /** F46: 提交对比 — 返回两个提交的代码用于diff */
    @GetMapping("/compare")
    public Map<String, Object> compare(@RequestParam Integer id1, @RequestParam Integer id2, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Submission s1 = submissionRepository.findById(id1)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "提交1不存在"));
        Submission s2 = submissionRepository.findById(id2)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, "提交2不存在"));
        // C18: 只能对比自己的提交
        if (!userId.equals(s1.getUserId()) || !userId.equals(s2.getUserId())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "只能对比自己的提交");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("submission1", buildCompareInfo(s1));
        result.put("submission2", buildCompareInfo(s2));
        return result;
    }

    private Map<String, Object> buildCompareInfo(Submission s) {
        Map<String, Object> info = new HashMap<>();
        info.put("id", s.getId());
        info.put("code", s.getCode());
        info.put("language", s.getLanguage().name());
        info.put("status", s.getStatus().name());
        info.put("submitTime", s.getSubmitTime() != null ? s.getSubmitTime().toString() : null);
        return info;
    }
}
