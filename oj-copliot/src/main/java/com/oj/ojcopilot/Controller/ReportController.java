package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.Report;
import com.oj.ojcopilot.pojo.ReportStatus;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.ReportRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/reports")
public class ReportController {
    @Autowired private ReportRepository reportRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OperationLogService logService;

    @PostMapping("/report")
    public Map<String, Object> submitReport(@RequestBody Report report, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        // LOW-8: 60秒内同一用户对同一目标不可重复举报
        String dupKey = "report:" + userId + ":" + report.getTargetType() + ":" + report.getTargetId();
        var existing = reportRepository.findTopByReporterUserIdAndTargetTypeAndTargetIdOrderByCreateTimeDesc(
                userId, report.getTargetType(), report.getTargetId());
        if (existing != null && java.time.Duration.between(existing.getCreateTime(), java.time.LocalDateTime.now()).getSeconds() < 60) {
            return Map.of("ok", false, "msg", "请勿在短时间内重复举报同一内容");
        }
        report.setReporterUserId(userId);
        report.setStatus(ReportStatus.PENDING);
        try {
            reportRepository.save(report);
            User u = userRepository.findById(report.getReporterUserId()).orElse(null);
            if (u != null) logService.logUser(u.getAccount(), ActionType.CREATE, OperationTargetType.REPORT, report.getId(), "举报类型: " + report.getTargetType() + ", 目标ID: " + report.getTargetId(), request);
            return Map.of("ok", true, "message", "举报已提交");
        } catch (DataIntegrityViolationException e) {
            return Map.of("ok", false, "msg", "您已举报过该内容，请勿重复举报");
        }
    }

    @GetMapping("/my")
    public Map<String, Object> myReports(HttpServletRequest request,
                                          @RequestParam(defaultValue = "1") Integer page,
                                          @RequestParam(defaultValue = "20") Integer size) {
        Integer userId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createTime"));
        var p = reportRepository.findByReporterUserIdOrderByCreateTimeDesc(userId, pageable);
        Map<String, Object> result = new HashMap<>();
        result.put("reports", p.getContent());
        result.put("total", p.getTotalElements());
        result.put("pages", p.getTotalPages());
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
