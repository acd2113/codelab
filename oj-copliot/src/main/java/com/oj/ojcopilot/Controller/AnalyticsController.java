package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * F89: 页面分析控制器 — 记录页面访问
 */
@RestController
@RequestMapping("/analytics")
public class AnalyticsController {

    @Autowired
    private OperationLogService logService;

    /**
     * POST /api/analytics/pageview — 记录页面访问
     * Body: { "path": "/problems", "title": "题目列表" }
     */
    @PostMapping("/pageview")
    public Map<String, Object> trackPageview(@RequestBody Map<String, String> body,
                                              HttpServletRequest request) {
        String path = body.getOrDefault("path", request.getHeader("Referer"));
        String title = body.getOrDefault("title", "");
        String userAccount = (String) request.getAttribute("currentUsername");
        logService.logUser(userAccount != null ? userAccount : "anonymous",
                ActionType.PAGE_VIEW, OperationTargetType.PAGE, null,
                (path != null ? path : "/") + "|" + title, request);
        return ApiResponse.success();
    }
}
