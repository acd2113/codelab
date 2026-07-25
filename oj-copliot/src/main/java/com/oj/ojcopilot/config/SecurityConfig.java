package com.oj.ojcopilot.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final RateLimitFilter rateLimitFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, ObjectProvider<RateLimitFilter> rateLimitFilterProvider) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.rateLimitFilter = rateLimitFilterProvider.getIfAvailable();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        if (rateLimitFilter != null) {
            http.addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class);
        }
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        // 公开资源
                        .requestMatchers("/", "/error", "/home/**", "/problems", "/problem/**",
                                "/contests", "/contest/**", "/articles", "/article/**",
                                "/resources", "/resource/**", "/discussion/**",
                                "/rank", "/rank/**", "/profile/**", "/about",
                                "/feedback", "/feedback/**", "/bookmarks",
                                "/notifications", "/submission/**", "/analytics/**",
                                "/uploads/**", "/ws/**", "/ws-sockjs/**",
                                "/user/login", "/user/register", "/user/send-code",
                                "/user/send-reset-code", "/user/reset-password",
                                "/user/send-sms", "/user/code-cooldown",
                                "/user/verify-email", "/user/refresh",
                                "/user/check-account/**", "/user/check-email/**",
                                "/admin/login",
                                "/actuator/health",
                                "/swagger-ui/**", "/v3/api-docs/**"
                        ).permitAll()
                        // 敏感写操作需认证
                        .requestMatchers("/problem/create", "/problem/update", "/problem/delete/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/contest/create").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/contest/*").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/contest/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/contest/*/register").authenticated()
                        .requestMatchers("/discussion/upload").authenticated()
                        .requestMatchers("/submission/run").authenticated()
                        .requestMatchers(HttpMethod.POST, "/discussion/posts", "/discussion/comments").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/discussion/posts/*").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/discussion/posts/*", "/discussion/comments/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/discussion/posts/*/like", "/discussion/comments/*/like").authenticated()
                        // 用户相关（登录后操作）
                        .requestMatchers("/user/me", "/user/logout", "/user/logout-all",
                                "/user/profile/update", "/user/settings/**",
                                "/user/avatar/**", "/user/api-key/**").authenticated()
                        // 管理员
                        .requestMatchers("/admin/**").permitAll()
                        // 其余需认证
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            res.setContentType("application/json;charset=UTF-8");
                            res.setStatus(401);
                            res.getWriter().write("{\"code\":401,\"message\":\"请先登录\"}");
                        })
                );

        return http.build();
    }
}
