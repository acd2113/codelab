package com.oj.ojcopilot.config;

import com.oj.ojcopilot.repository.SysConfigRepository;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 维护模式过滤器
 * 当维护模式开启时，除 /admin/* 和 /actuator/* 外的所有请求返回 503。
 * 管理员可通过 Admin Settings 页面开关维护模式（运行时即时生效）。
 */
@Component
@Order(4)
public class MaintenanceFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(MaintenanceFilter.class);

    /** 运行时维护模式开关（可由 AdminController 动态切换） */
    public static final AtomicBoolean MAINTENANCE_MODE = new AtomicBoolean(false);

    @Value("${app.maintenance-mode:false}")
    private boolean configMaintenanceMode;

    @Autowired
    private SysConfigRepository sysConfigRepository;

    @PostConstruct
    public void init() {
        // 优先从数据库读取（admin 设置持久化的值），其次从 application.yml
        try {
            var config = sysConfigRepository.findByConfigKey("maintenanceMode");
            if (config.isPresent()) {
                MAINTENANCE_MODE.set("true".equals(config.get().getConfigValue()));
                logger.info("维护模式状态从数据库加载: {}", MAINTENANCE_MODE.get());
                return;
            }
        } catch (Exception e) {
            logger.warn("从数据库读取维护模式状态失败: {}", e.getMessage());
        }
        MAINTENANCE_MODE.set(configMaintenanceMode);
        logger.info("维护模式状态从配置文件加载: {}", MAINTENANCE_MODE.get());
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        if (!MAINTENANCE_MODE.get()) {
            chain.doFilter(req, res);
            return;
        }

        String path = request.getRequestURI();

        // 维护模式放行：仅管理后台API
        if (path.startsWith("/admin")) {
            chain.doFilter(req, res);
            return;
        }

        // 其他所有请求返回 503
        logger.info("维护模式已开启，拒绝请求: {} {}", request.getMethod(), path);
        response.setStatus(503);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":503,\"message\":\"系统维护中，请稍后再试\"}");
    }
}
