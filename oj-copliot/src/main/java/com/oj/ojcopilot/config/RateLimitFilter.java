package com.oj.ojcopilot.config;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 应用层全局限流过滤器。
 * 优先使用 Redis 实现分布式限流，Redis 不可用时自动降级到内存令牌桶（Bucket4j）。
 * <ul>
 *   <li>默认：60 次/分钟（按 IP）</li>
 *   <li>认证端点（登录/注册/验证码/重置密码）：10 次/分钟</li>
 *   <li>超限返回 429 Too Many Requests，JSON 格式与项目错误响应一致</li>
 * </ul>
 */
public class RateLimitFilter implements Filter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    /** 默认限额：300 次/分钟（SPA页面批量API调用） */
    private static final long DEFAULT_LIMIT = 300;
    /** 认证端点限额：60 次/分钟（防暴力破解） */
    private static final long AUTH_LIMIT = 60;
    /** Redis key 前缀 */
    private static final String REDIS_KEY_PREFIX = "rate_limit:";
    /** 已检查标记（防止同时注册在 servlet 和 security 链中时重复计数） */
    private static final String CHECKED_ATTR = RateLimitFilter.class.getName() + ".CHECKED";

    /** 认证相关路径（限制更严格） */
    private static final Set<String> AUTH_PATHS = Set.of(
            "/user/login", "/user/register",
            "/user/send-code", "/user/send-reset-code",
            "/user/send-sms", "/user/reset-password",
            "/admin/login"
    );

    /** M29: 是否对 localhost 跳过限流（生产环境应设为 false） */
    @Value("${app.rate-limit.skip-localhost:true}")
    private boolean skipLocalhost;

    /** 内存令牌桶缓存（Redis 不可用时的降级方案） */
    private final ConcurrentHashMap<String, Bucket> inMemoryBuckets = new ConcurrentHashMap<>();

    /** Redis 模板（required=false，未配置 Redis 时自动回退到内存模式） */
    @Autowired(required = false)
    private StringRedisTemplate stringRedisTemplate;

    /** Redis 可用标记（一次失败后不再重试，等待定时重置） */
    private volatile boolean redisAvailable = true;

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        // 防止同时注册在 servlet 链和 security 链中时重复计数
        if (req.getAttribute(CHECKED_ATTR) != null) {
            chain.doFilter(req, res);
            return;
        }
        req.setAttribute(CHECKED_ATTR, Boolean.TRUE);

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String ip = getClientIP(request);
        // 本地开发环境不限流（仅当 skipLocalhost=true 时生效，生产环境应设为 false）
        if (skipLocalhost && ("127.0.0.1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "localhost".equals(ip))) {
            chain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        boolean isAuth = isAuthEndpoint(path);
        long limit = isAuth ? AUTH_LIMIT : DEFAULT_LIMIT;

        if (!tryConsume(ip, limit)) {
            if (isAuth) {
                log.warn("认证端点限流触发: IP={}, path={}", ip, path);
            }
            reject(response);
            return;
        }

        chain.doFilter(request, response);
    }

    /**
     * 尝试消费一次请求配额。
     * 优先 Redis 分布式计数，失败时降级到内存令牌桶。
     */
    private boolean tryConsume(String ip, long limit) {
        // 1. Redis 分布式限流
        if (stringRedisTemplate != null && redisAvailable) {
            try {
                String key = REDIS_KEY_PREFIX + ip;
                // M4: 原子操作 — setIfAbsent 自带 TTL，避免 INCR + EXPIRE 竞态
                Boolean created = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", Duration.ofMinutes(1));
                long count;
                if (Boolean.TRUE.equals(created)) {
                    count = 1L;
                } else {
                    Long c = stringRedisTemplate.opsForValue().increment(key);
                    count = c != null ? c : 0L;
                }
                if (count > limit) {
                    return false;
                }
                return true;
            } catch (Exception e) {
                redisAvailable = false;
                log.warn("Redis 不可用，降级到内存限流: {}", e.getMessage());
            }
        }

        // 2. 内存令牌桶限流（Bucket4j）
        String bucketKey = limit + ":" + ip;
        Bucket bucket = inMemoryBuckets.computeIfAbsent(bucketKey, k ->
                Bucket.builder()
                        .addLimit(Bandwidth.builder()
                                .capacity(limit)
                                .refillIntervally(limit, Duration.ofMinutes(1))
                                .build())
                        .build());
        return bucket.tryConsume(1);
    }

    /** 判断是否为认证相关端点（限制更严格） */
    private boolean isAuthEndpoint(String path) {
        for (String authPath : AUTH_PATHS) {
            if (path.equals(authPath)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 获取客户端真实 IP。
     * 优先从反向代理头读取，兼容 nginx / CDN 部署。
     */
    private String getClientIP(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            return ip.split(",")[0].trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
            return ip.trim();
        }
        return request.getRemoteAddr();
    }

    /** 返回 429 Too Many Requests */
    private void reject(HttpServletResponse response) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":429,\"message\":\"请求过于频繁，请稍后再试\"}");
    }

    /** 定期清理过期条目 + 尝试恢复 Redis */
    @Scheduled(fixedRate = 600_000) // 每 10 分钟
    public void evictStaleEntries() {
        // 内存桶数量超过阈值时全量清理，避免无限增长
        // 条目会按需重建，不影响功能
        if (inMemoryBuckets.size() > 10_000) {
            int size = inMemoryBuckets.size();
            inMemoryBuckets.clear();
            log.info("内存限流桶已清理 (条目数: {})", size);
        }

        // 尝试恢复 Redis
        if (!redisAvailable && stringRedisTemplate != null) {
            try {
                stringRedisTemplate.opsForValue().get("rate_limit:health_check");
                redisAvailable = true;
                log.info("Redis 已恢复，切换回分布式限流模式");
            } catch (Exception ignored) {
                // Redis 仍不可用，继续保持内存模式
            }
        }
    }
}
