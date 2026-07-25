package com.oj.ojcopilot.utils;

/**
 * 日志脱敏工具 — 防止 PII（邮箱、手机号）泄露到日志中。
 * <p>
 * 使用示例：
 * <pre>
 *   logger.debug("发送验证码到 {}", LogSanitizer.maskEmail(email));
 *   logger.info("短信发送到 {}", LogSanitizer.maskPhone(phone));
 * </pre>
 */
public final class LogSanitizer {

    private LogSanitizer() { /* 工具类不可实例化 */ }

    /**
     * 邮箱脱敏：只显示前 3 位 + @域名。
     * <ul>
     *   <li>{@code user@example.com} → {@code use***@example.com}</li>
     *   <li>{@code ab@test.org} → {@code ab****@test.org}</li>
     * </ul>
     */
    public static String maskEmail(String email) {
        if (email == null) return "null";
        int at = email.indexOf('@');
        if (at <= 0) {
            // 无 @ 或 @ 在开头，整体脱敏
            if (email.length() <= 3) return "***";
            return email.substring(0, 3) + "***";
        }
        String local = email.substring(0, at);
        String domain = email.substring(at);
        String masked;
        if (local.length() <= 3) {
            masked = local + "****";
        } else {
            masked = local.substring(0, 3) + "***";
        }
        return masked + domain;
    }

    /**
     * 手机号脱敏：只显示前 3 位 + 后 4 位。
     * <ul>
     *   <li>{@code 13812345678} → {@code 138****5678}</li>
     *   <li>{@code 12345} → {@code 123**}</li>
     * </ul>
     */
    public static String maskPhone(String phone) {
        if (phone == null) return "null";
        int len = phone.length();
        if (len <= 3) {
            return phone + "***";
        }
        if (len <= 7) {
            return phone.substring(0, 3) + "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(len - 4);
    }
}
