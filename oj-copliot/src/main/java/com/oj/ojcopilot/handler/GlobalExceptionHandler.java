package com.oj.ojcopilot.handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/**
 * 全局异常处理器 — 统一异常响应格式，防止堆栈泄露到前端。
 * <p>
 * 响应格式与 {@link com.oj.ojcopilot.pojo.ApiResponse} 兼容：
 * <pre>{@code
 *   { "ok": false, "message": "错误描述", "data": null }
 * }</pre>
 * 校验失败时额外包含 {@code errors} 字段；
 * 开发环境（dev profile）额外包含 {@code detail} 字段。
 * </p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Value("${spring.profiles.active:}")
    private String activeProfile;

    // ==================== 400 — 请求参数校验失败 ====================

    /**
     * 处理 @Valid / @Validated 校验失败（MethodArgumentNotValidException）。
     * 返回 400 并附带各字段的错误详情。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        log.warn("请求参数校验失败: {}", ex.getMessage());

        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
            fieldErrors.put(error.getField(), error.getDefaultMessage())
        );

        Map<String, Object> body = baseErrorBody(400, "请求参数校验失败");
        body.put("errors", fieldErrors);

        if (isDev()) {
            body.put("detail", ex.getMessage());
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    // ==================== 400 — 非法参数 ====================

    /**
     * 处理非法参数异常。
     * 返回 400，消息取自异常 message。
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("非法参数: {}", ex.getMessage());

        Map<String, Object> body = baseErrorBody(400,
            ex.getMessage() != null && !ex.getMessage().isBlank()
                ? ex.getMessage()
                : "参数错误");

        if (isDev()) {
            body.put("detail", ex.toString());
        }

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    // ==================== 403 — 权限不足 ====================

    /**
     * 处理 Spring Security 权限拒绝异常。
     * 返回 403。
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("权限不足: {}", ex.getMessage());

        Map<String, Object> body = baseErrorBody(403, "没有权限执行此操作");

        if (isDev()) {
            body.put("detail", ex.getMessage());
        }

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    // ==================== 409 — 数据冲突 ====================

    /**
     * 处理数据库约束冲突（唯一键、外键等）。
     * 返回 409 Conflict，生产中不暴露具体 SQL 错误。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.error("数据完整性冲突", ex);

        Map<String, Object> body = baseErrorBody(409, "数据冲突，操作无法完成");

        if (isDev()) {
            body.put("detail", extractRootMessage(ex));
        }

        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    // ==================== ResponseStatusException — 保留原 HTTP 状态码 ====================

    /**
     * 处理 {@link ResponseStatusException}，保留其设定的 HTTP 状态码和消息。
     * 项目中大量 Controller 使用此类抛出业务异常（如 NOT_FOUND、UNAUTHORIZED 等）。
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(ResponseStatusException ex) {
        int statusCode = ex.getStatusCode().value();
        String reason = ex.getReason() != null ? ex.getReason() : "请求错误";

        if (statusCode >= 500) {
            log.error("服务端错误 [{}]: {}", statusCode, reason, ex);
        } else {
            log.warn("客户端错误 [{}]: {}", statusCode, reason);
        }

        Map<String, Object> body = baseErrorBody(statusCode, reason);

        if (isDev()) {
            body.put("detail", ex.toString());
        }

        return ResponseEntity.status(ex.getStatusCode()).body(body);
    }

    // ==================== 500 — 兜底 ====================

    /**
     * 兜底异常处理：捕获所有未被上述 handler 处理的其他异常。
     * 生产环境中固定返回 "服务器内部错误"，不泄露堆栈；
     * 开发环境中额外返回异常类名以便调试。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
        log.error("未处理的异常", ex);

        Map<String, Object> body = baseErrorBody(500, "服务器内部错误");

        if (isDev()) {
            body.put("detail", ex.toString());
        }

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    // ==================== 工具方法 ====================

    /**
     * 构建统一错误响应基础结构。
     * 格式：{@code { "ok": false, "message": "...", "data": null }}
     */
    private Map<String, Object> baseErrorBody(int code, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("ok", false);
        body.put("message", message);
        body.put("data", null);
        return body;
    }

    /**
     * 提取异常根因的 message，避免在开发环境中暴露完整堆栈。
     */
    private String extractRootMessage(Throwable ex) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getClass().getSimpleName() + ": " + root.getMessage();
    }

    /**
     * 判断当前是否为开发环境。
     * activeProfile 为空或包含 "dev" 时视为开发环境。
     */
    private boolean isDev() {
        return "dev".equals(activeProfile);
    }
}
