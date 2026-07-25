package com.oj.ojcopilot.config;

import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 独立配置类，确保 JwtAuthFilter / RateLimitFilter Bean 在 SecurityConfig 之前注册。
 * 避免因 @Configuration 构造注入导致的循环依赖问题。
 */
@Configuration
public class FilterBeanConfig {

    @Bean
    public JwtAuthFilter jwtAuthFilter(JwtUtil jwtUtil, UserRepository userRepository) {
        return new JwtAuthFilter(jwtUtil, userRepository);
    }

    @Bean
    @ConditionalOnProperty(name = "app.rate-limit.enabled", havingValue = "true", matchIfMissing = false)
    public RateLimitFilter rateLimitFilter() {
        return new RateLimitFilter();
    }
}
