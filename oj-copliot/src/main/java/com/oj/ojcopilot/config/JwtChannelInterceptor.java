package com.oj.ojcopilot.config;

import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;

import java.security.Principal;

/**
 * WebSocket STOMP 认证拦截器
 * 验证 CONNECT 帧中的 JWT token，拒绝未认证连接
 */
public class JwtChannelInterceptor implements ChannelInterceptor {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public JwtChannelInterceptor(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            // 优先从握手阶段的 session attributes 获取已认证用户（httpOnly cookie 路径）
            Object authenticatedUser = accessor.getSessionAttributes() != null
                    ? accessor.getSessionAttributes().get("authenticatedUser") : null;
            if (authenticatedUser instanceof User user) {
                accessor.setUser(new StompPrincipal(user));
                return message;
            }

            // 回退到 CONNECT 帧的 Authorization header（兼容旧客户端）
            String auth = accessor.getFirstNativeHeader("Authorization");
            if (auth != null && auth.startsWith("Bearer ")) {
                try {
                    String token = auth.substring(7);

                    // H4: 校验黑名单 + tokenVersion
                    if (jwtUtil.isBlacklisted(token)) {
                        throw new IllegalArgumentException("Token has been invalidated");
                    }
                    String username = jwtUtil.extractUsername(token);
                    User user = userRepository.findByAccount(username);
                    if (user != null && !Boolean.TRUE.equals(user.getBanned()) && !Boolean.FALSE.equals(user.getEnabled())) {
                        int tokenVersion = jwtUtil.extractTokenVersion(token);
                        int userVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0;
                        if (tokenVersion != userVersion) {
                            throw new IllegalArgumentException("Token version mismatch — please re-login");
                        }
                        // 设置认证用户为 STOMP session 的 Principal
                        accessor.setUser(new StompPrincipal(user));
                        return message;
                    }
                } catch (IllegalArgumentException e) {
                    throw e;
                } catch (Exception e) {
                    // Token invalid — reject connection
                }
            }
            // 无有效 token — 拒绝连接（Spring STOMP 将转换为 ERROR 帧）
            throw new IllegalArgumentException("WebSocket authentication required — provide valid JWT token");
        }
        return message;
    }

    /** STOMP Principal 适配器 */
    private record StompPrincipal(User user) implements Principal {
        @Override
        public String getName() {
            return user.getAccount();
        }
    }
}
