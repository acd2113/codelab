package com.oj.ojcopilot.config;

import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;

@Component
@Order(2)
public class OnlineFilter implements Filter {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final Logger logger = LoggerFactory.getLogger(OnlineFilter.class);
    private static final long DEBOUNCE_MS = 60_000; // 60秒防抖
    /** M3: 缓存最大条目数 */
    private static final int CACHE_MAX_SIZE = 10_000;
    private final ConcurrentHashMap<Integer, Long> lastActiveCache = new ConcurrentHashMap<>();
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;

    public OnlineFilter(UserRepository userRepository, JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        String auth = request.getHeader("Authorization");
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
            try {
                String username = jwtUtil.extractUsername(token);
                User user = userRepository.findByAccount(username);
                if (user != null && !Boolean.TRUE.equals(user.getBanned()) && !Boolean.FALSE.equals(user.getEnabled())) {
                    long now = System.currentTimeMillis();
                    Long lastUpdate = lastActiveCache.get(user.getId());
                    if (lastUpdate == null || now - lastUpdate >= DEBOUNCE_MS) {
                        // M3: 缓存上限保护
                        if (lastActiveCache.size() >= CACHE_MAX_SIZE) {
                            lastActiveCache.clear();
                        }
                        lastActiveCache.put(user.getId(), now);
                        user.setLastActive(LocalDateTime.now(ZONE));
                        userRepository.save(user);
                    }
                }
            } catch (Exception e) {
                logger.warn("OnlineFilter: 更新在线状态失败: {}", e.getMessage());
            }
        }
        chain.doFilter(req, res);
    }

    @Scheduled(fixedRate = 600_000)
    public void evictStaleEntries() {
        long now = System.currentTimeMillis();
        lastActiveCache.entrySet().removeIf(e -> now - e.getValue() > 3_600_000);
    }
}
