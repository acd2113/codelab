package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import org.springframework.data.domain.Page;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

public interface OperationLogService {
    void log(String adminAccount, ActionType action, OperationTargetType targetType, Integer targetId, String detail, HttpServletRequest request);
    void logUser(String userAccount, ActionType action, OperationTargetType targetType, Integer targetId, String detail, HttpServletRequest request);
    Page<Map<String, Object>> findAll(int page, int size, String adminAccount, OperationTargetType targetType, String userAccount);
}
