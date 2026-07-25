package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.OperationLog;
import com.oj.ojcopilot.repository.OperationLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class OperationLogService_imp implements OperationLogService {

    @Autowired private OperationLogRepository logRepository;

    /**
     * 从 HttpServletRequest 中提取真实客户端 IP。
     * 优先级：X-Forwarded-For 第一个IP > X-Real-IP > Proxy-Client-IP > RemoteAddr
     * XFF 格式为 "client, proxy1, proxy2"，取最左边的真实客户端 IP。
     */
    private String getClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        try {
            // 1. X-Forwarded-For — 取第一个非空 IP（最左边是原始客户端）
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                String[] ips = xff.split(",");
                for (String ip : ips) {
                    ip = ip.trim();
                    if (!ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                        return ip;
                    }
                }
            }
            // 2. X-Real-IP — nginx 转发的单 IP
            String xri = request.getHeader("X-Real-IP");
            if (xri != null && !xri.isBlank() && !"unknown".equalsIgnoreCase(xri)) {
                return xri.trim();
            }
            // 3. Proxy-Client-IP — 部分代理使用
            String pci = request.getHeader("Proxy-Client-IP");
            if (pci != null && !pci.isBlank() && !"unknown".equalsIgnoreCase(pci)) {
                return pci.trim();
            }
            // 4. 直连 IP（无代理时）
            return request.getRemoteAddr();
        } catch (Exception e) {
            return "unknown";
        }
    }

    @Override
    public void log(String adminAccount, ActionType action, OperationTargetType targetType,
                    Integer targetId, String detail, HttpServletRequest request) {
        // 在进入保存前同步提取 IP，避免 request 被容器回收
        String ip = getClientIp(request);
        saveLog(adminAccount, null, action, targetType, targetId, detail, ip);
    }

    @Override
    public void logUser(String userAccount, ActionType action, OperationTargetType targetType,
                        Integer targetId, String detail, HttpServletRequest request) {
        String ip = getClientIp(request);
        saveLog(null, userAccount, action, targetType, targetId, detail, ip);
    }

    private void saveLog(String adminAccount, String userAccount, ActionType action,
                               OperationTargetType targetType, Integer targetId, String detail, String ip) {
        OperationLog log = new OperationLog();
        log.setAdminAccount(adminAccount);
        log.setUserAccount(userAccount);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        log.setIpAddress(ip);
        logRepository.save(log);
    }

    @Override
    public Page<Map<String, Object>> findAll(int page, int size, String adminAccount,
                                              OperationTargetType targetType, String userAccount) {
        PageRequest pr = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createTime"));
        boolean hasAdmin = adminAccount != null && !adminAccount.isBlank();
        boolean hasUser = userAccount != null && !userAccount.isBlank();
        boolean hasType = targetType != null;

        Page<OperationLog> logs;
        if (hasAdmin && hasType)
            logs = logRepository.findByAdminAccountContainingIgnoreCaseAndTargetTypeOrderByCreateTimeDesc(adminAccount, targetType, pr);
        else if (hasAdmin)
            logs = logRepository.findByAdminAccountContainingIgnoreCaseOrderByCreateTimeDesc(adminAccount, pr);
        else if (hasUser && hasType)
            logs = logRepository.findByUserAccountContainingIgnoreCaseAndTargetTypeOrderByCreateTimeDesc(userAccount, targetType, pr);
        else if (hasUser)
            logs = logRepository.findByUserAccountContainingIgnoreCaseOrderByCreateTimeDesc(userAccount, pr);
        else if (hasType)
            logs = logRepository.findByTargetTypeOrderByCreateTimeDesc(targetType, pr);
        else
            logs = logRepository.findAllByOrderByCreateTimeDesc(pr);

        return logs.map(log -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", log.getId());
            m.put("adminAccount", log.getAdminAccount());
            m.put("userAccount", log.getUserAccount());
            m.put("operator", log.getAdminAccount() != null ? log.getAdminAccount() : log.getUserAccount());
            m.put("operatorType", log.getAdminAccount() != null ? "ADMIN" : "USER");
            m.put("action", log.getAction());
            m.put("targetType", log.getTargetType());
            m.put("targetId", log.getTargetId());
            m.put("detail", log.getDetail());
            m.put("ipAddress", log.getIpAddress());
            m.put("createTime", log.getCreateTime() != null ? log.getCreateTime().toString() : null);
            return m;
        });
    }
}
