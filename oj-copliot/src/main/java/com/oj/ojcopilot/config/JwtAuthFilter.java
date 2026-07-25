package com.oj.ojcopilot.config;

import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.io.IOException;
import java.util.Collections;

public class JwtAuthFilter implements Filter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public JwtAuthFilter(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String auth = request.getHeader("Authorization");
        // 优先从 Authorization header 读取（WebSocket STOMP 等场景），回退到 httpOnly cookie
        String token = null;
        if (auth != null && auth.startsWith("Bearer ")) {
            token = auth.substring(7);
        } else {
            Cookie[] cookies = request.getCookies();
            if (cookies != null) {
                for (Cookie cookie : cookies) {
                    if ("oj_token".equals(cookie.getName())) {
                        token = cookie.getValue();
                        break;
                    }
                }
            }
        }

        if (token != null) {
            // 判断 token 类型：JWT 含 2 个点（header.payload.signature），API Key 为无点 UUID
            boolean isJwt = token.chars().filter(c -> c == '.').count() == 2;

            if (isJwt) {
            try {
                if (jwtUtil.isBlacklisted(token)) { chain.doFilter(request, response); return; }
                String username = jwtUtil.extractUsername(token);
                User user = userRepository.findByAccount(username);
                if (user != null && !Boolean.TRUE.equals(user.getBanned()) && !Boolean.FALSE.equals(user.getEnabled())) {
                    // 校验tokenVersion：用户强制登出所有设备后，旧token的version不匹配则失效
                    int tokenVersion = jwtUtil.extractTokenVersion(token);
                    int userVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0;
                    if (tokenVersion != userVersion) {
                        chain.doFilter(request, response);
                        return;
                    }
                    request.setAttribute("currentUserId", user.getId());
                    request.setAttribute("currentUsername", user.getAccount());
                    request.setAttribute("currentUserPermission", user.getProblemPermission());
                    // 设置 Spring Security Context
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    user, null, Collections.emptyList());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (Exception e) {
                // Token invalid — clear any stale context and proceed
                logger.warn("JWT authentication failed: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
            } else {
                // API Key 鉴权：将 token 用 SHA-256 哈希后查表（避免明文存储）
                try {
                    String hashedKey = JwtUtil.sha256(token);
                    User user = userRepository.findByApiKey(hashedKey);
                    if (user != null && !Boolean.TRUE.equals(user.getBanned()) && !Boolean.FALSE.equals(user.getEnabled())) {
                        request.setAttribute("currentUserId", user.getId());
                        request.setAttribute("currentUsername", user.getAccount());
                        request.setAttribute("currentUserPermission", user.getProblemPermission());
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        user, null, Collections.emptyList());
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                } catch (Exception e) {
                    logger.warn("API key authentication failed: {}", e.getMessage());
                }
            }
        }
        chain.doFilter(request, response);
    }
}
