package com.oj.ojcopilot.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("CodeLab OJ API")
                        .version("1.0")
                        .description("在线判题系统 RESTful API 文档 — 题目、比赛、讨论、用户、消息中心")
                        .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")));
    }
}
