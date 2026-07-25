package com.oj.ojcopilot.config;

import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.http.Cookie;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Value("${app.cors.allowed.origins:http://localhost:*}")
    private String allowedOrigins;

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public WebSocketConfig(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 客户端订阅前缀：/topic（广播）、/queue（点对点）
        registry.enableSimpleBroker("/topic", "/queue");
        // 服务端接收前缀：/app
        registry.setApplicationDestinationPrefixes("/app");
        // 用户点对点前缀
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 原生 WebSocket 端点（前端直连，无需 SockJS polyfill）
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(allowedOrigins.split(","))
                .addInterceptors(new JwtHandshakeInterceptor());
        // SockJS 端点（兼容旧浏览器）
        registry.addEndpoint("/ws-sockjs")
                .setAllowedOriginPatterns(allowedOrigins.split(","))
                .addInterceptors(new JwtHandshakeInterceptor())
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new JwtChannelInterceptor(jwtUtil, userRepository));
    }

    /**
     * WebSocket 握手拦截器 — 从 httpOnly cookie 中提取 JWT 并存入 session attributes
     * 因为 JS 无法读取 httpOnly cookie，无法在 STOMP CONNECT header 中发送 token，
     * 所以需要在 HTTP 升级握手阶段（此时 cookie 会自动发送）提取 token
     */
    /** M-AUTH-5: IP级别WebSocket连接数限制（防止单IP耗尽连接） */
    private static final int MAX_WS_PER_IP = 10;
    private final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger> wsIpCounts =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 定期清理零计数条目（防止慢泄漏） */
    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 600_000)
    public void cleanupWsIpCounts() {
        wsIpCounts.entrySet().removeIf(e -> e.getValue().get() <= 0);
    }

    private class JwtHandshakeInterceptor implements HandshakeInterceptor {
        @Override
        public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                        WebSocketHandler wsHandler, Map<String, Object> attributes) {
            // M-AUTH-5: 限制单IP WebSocket连接数
            String ip = request.getRemoteAddress() != null ? request.getRemoteAddress().getHostString() : "unknown";
            int count = wsIpCounts.computeIfAbsent(ip, k -> new java.util.concurrent.atomic.AtomicInteger(0)).incrementAndGet();
            if (count > MAX_WS_PER_IP) {
                wsIpCounts.get(ip).decrementAndGet();
                return false; // 拒绝握手
            }
            if (request instanceof ServletServerHttpRequest servletRequest) {
                Cookie[] cookies = servletRequest.getServletRequest().getCookies();
                if (cookies != null) {
                    for (Cookie cookie : cookies) {
                        if ("oj_token".equals(cookie.getName())) {
                            try {
                                String token = cookie.getValue();
                                if (jwtUtil.isBlacklisted(token)) break;
                                String username = jwtUtil.extractUsername(token);
                                User user = userRepository.findByAccount(username);
                                if (user != null && !Boolean.TRUE.equals(user.getBanned()) && !Boolean.FALSE.equals(user.getEnabled())) {
                                    // M-AUTH-4: 校验tokenVersion，强制登出后旧WebSocket连接被拒绝
                                    int tokenVersion = jwtUtil.extractTokenVersion(token);
                                    int userVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0;
                                    if (tokenVersion == userVersion) {
                                        attributes.put("authenticatedUser", user);
                                    }
                                }
                            } catch (Exception e) {
                                // JWT 过期或无效 — 静默跳过，不阻塞握手
                            }
                            break;
                        }
                    }
                }
            }
            return true;
        }

        @Override
        public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                    WebSocketHandler wsHandler, Exception exception) {
            // M-AUTH-5: 握手失败时释放IP配额
            if (exception != null) {
                String ip = request.getRemoteAddress() != null ? request.getRemoteAddress().getHostString() : "unknown";
                java.util.concurrent.atomic.AtomicInteger c = wsIpCounts.get(ip);
                if (c != null) c.decrementAndGet();
            }
        }
    }
}
