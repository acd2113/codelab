package com.oj.ojcopilot.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class RabbitMQConfig {

    public static final String JUDGE_QUEUE = "judge_queue";
    public static final String JUDGE_PRIORITY_QUEUE = "judge_priority_queue";
    public static final String DLX_EXCHANGE = "judge_dlx";
    public static final String DLQ_QUEUE = "judge_dead_letter_queue";

    @Bean
    public Queue judgeQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", DLX_EXCHANGE);
        args.put("x-dead-letter-routing-key", DLQ_QUEUE);
        args.put("x-message-ttl", 60000); // 1分钟超时进死信
        return new Queue(JUDGE_QUEUE, true, false, false, args);
    }

    @Bean
    public Queue judgePriorityQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", DLX_EXCHANGE);
        args.put("x-dead-letter-routing-key", DLQ_QUEUE);
        args.put("x-message-ttl", 60000); // 1分钟超时进死信
        args.put("x-max-priority", 10);   // 支持优先级 1-10
        return new Queue(JUDGE_PRIORITY_QUEUE, true, false, false, args);
    }

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE);
    }

    @Bean
    public Queue deadLetterQueue() {
        return new Queue(DLQ_QUEUE, true);
    }

    @Bean
    public Binding dlqBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(dlxExchange()).with(DLQ_QUEUE);
    }

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }
}
