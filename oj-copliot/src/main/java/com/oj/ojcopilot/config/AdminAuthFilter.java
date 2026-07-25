package com.oj.ojcopilot.config;

import com.oj.ojcopilot.pojo.Admin;
import com.oj.ojcopilot.repository.AdminRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Order(3)
public class AdminAuthFilter implements Filter {

    private final AdminRepository adminRepository;
    private final JwtUtil jwtUtil;

    public AdminAuthFilter(AdminRepository adminRepository, JwtUtil jwtUtil) {
        this.adminRepository = adminRepository;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        String path = request.getRequestURI();

        // 保护 /admin/** 和 /feedback/admin/** 路径
        if (path.startsWith("/admin") || path.startsWith("/feedback/admin")) {
            // 放行登录
            if (path.equals("/admin/login")) {
                chain.doFilter(req, res);
                return;
            }

            // 从 Authorization header 提取 JWT token，或从 httpOnly cookie 读取
            String auth = request.getHeader("Authorization");
            String token = null;
            if (auth != null && auth.startsWith("Bearer ")) {
                token = auth.substring(7);
            }
            if (token == null) {
                jakarta.servlet.http.Cookie[] cookies = request.getCookies();
                if (cookies != null) {
                    for (var c : cookies) {
                        if ("admin_token".equals(c.getName())) { token = c.getValue(); break; }
                    }
                }
            }

            if (token == null) {
                send403(res, "请先登录管理后台");
                return;
            }

            // 解析 JWT 获取 admin account
            String adminAccount;
            try {
                // M1: 校验黑名单 + tokenVersion
                if (jwtUtil.isBlacklisted(token)) {
                    send403(res, "Token 已失效，请重新登录");
                    return;
                }
                adminAccount = jwtUtil.extractUsername(token);
            } catch (Exception e) {
                send403(res, "登录已过期，请重新登录");
                return;
            }

            // 验证管理员在数据库中确实存在
            Admin admin = adminRepository.findByAccount(adminAccount);
            if (admin == null) {
                send403(res, "管理员账号已被删除");
                return;
            }

            // C-AUTH-3: 校验 tokenVersion（管理员强制登出所有设备后旧token失效）
            int tokenVersion = jwtUtil.extractTokenVersion(token);
            int adminVersion = admin.getTokenVersion() != null ? admin.getTokenVersion() : 0;
            if (tokenVersion != adminVersion) {
                send403(res, "Token 已失效，请重新登录");
                return;
            }

            // 注入 request 属性供 Controller 使用
            request.setAttribute("admin_account", adminAccount);
        }
        chain.doFilter(req, res);
    }

    private void send403(ServletResponse res, String message) throws IOException {
        HttpServletResponse response = (HttpServletResponse) res;
        response.setStatus(403);
        response.setContentType("application/json;charset=UTF-8");
        // LOW-5: 所有message来自硬编码字符串，安全。若未来接受动态参数，需用ObjectMapper
        response.getWriter().write("{\"code\":403,\"message\":\"" + message + "\"}");
    }
}
