package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.VerificationCode;
import com.oj.ojcopilot.repository.VerificationCodeRepository;
import com.oj.ojcopilot.utils.LogSanitizer;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.util.UUID;

@Service
public class EmailService {
    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    @Autowired private JavaMailSender mailSender;
    @Autowired private VerificationCodeRepository verificationCodeRepository;
    @Autowired private StringRedisTemplate stringRedisTemplate;

    @Value("${spring.mail.username}")
    private String from;

    @Value("${app.base-url:http://localhost:5173}")
    private String baseUrl;

    private static final String CODE_PREFIX = "verify:code:";
    private static final String COOLDOWN_PREFIX = "verify:cd:";
    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final Duration COOLDOWN_TTL = Duration.ofSeconds(60);

    /** 共享邮件 HTML 外壳：标题 + 内容 + 页脚 */
    private String emailShell(String title, String body) {
        return "<!DOCTYPE html><html lang=\"zh\"><head><meta charset=\"UTF-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"></head>"
            + "<body style=\"margin:0;padding:0;background:#f0f2f5;font-family:-apple-system,'PingFang SC','Microsoft YaHei','Segoe UI',sans-serif\">"
            + "<table width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#f0f2f5;padding:48px 0\">"
            + "<tr><td align=\"center\">"
            + "<table width=\"520\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#fff;border-radius:16px;overflow:hidden;box-shadow:0 2px 16px rgba(0,0,0,.06)\">"
            // Header
            + "<tr><td style=\"padding:32px 40px 28px;text-align:center;background:linear-gradient(135deg,#2563eb,#4f46e5)\">"
            + "<h1 style=\"margin:0 0 4px;font-size:22px;font-weight:800;color:#fff;letter-spacing:1px\">CodeLab OJ</h1>"
            + "<p style=\"margin:0;font-size:12px;color:rgba(255,255,255,.75);letter-spacing:2px;font-weight:500\">在线判题与编程学习平台</p>"
            + "</td></tr>"
            // Body
            + "<tr><td style=\"padding:36px 40px 40px\">"
            + "<h2 style=\"margin:0 0 8px;font-size:20px;font-weight:700;color:#1e293b\">" + title + "</h2>"
            + body
            + "</td></tr>"
            // Footer
            + "<tr><td style=\"padding:14px 40px;background:#f8fafc;border-top:1px solid #e2e8f0;text-align:center\">"
            + "<p style=\"margin:0;font-size:11px;color:#94a3b8;line-height:1.6\">CodeLab OJ · 在线判题系统<br>此邮件由系统自动发送，请勿回复</p>"
            + "</td></tr>"
            + "</table></td></tr></table></body></html>";
    }

    /** 生成验证码并发送邮件（异步执行，使用 AppConfig 线程池） */
    @org.springframework.scheduling.annotation.Async
    public void sendVerificationCode(String toEmail) {
        String key = toEmail.trim();
        // 检查冷却时间
        String cdKey = COOLDOWN_PREFIX + key;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(cdKey))) {
            Long remaining = stringRedisTemplate.getExpire(cdKey);
            throw new RuntimeException("请" + (remaining != null && remaining > 0 ? remaining : 60) + "秒后再试");
        }
        String code = String.format("%06d", new SecureRandom().nextInt(1000000));
        // 存 Redis
        stringRedisTemplate.opsForValue().set(CODE_PREFIX + key, code, CODE_TTL);
        stringRedisTemplate.opsForValue().set(cdKey, "1", COOLDOWN_TTL);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(new InternetAddress(from, "CodeLab Mail"));
            helper.setTo(toEmail);
            helper.setSubject("CodeLab OJ 验证码");
            String body = "<p style=\"margin:0 0 8px;font-size:15px;color:#475569;line-height:1.7\">欢迎加入 CodeLab OJ！您正在请求邮箱验证码：</p>"
                + "<table width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin-bottom:20px\"><tr><td align=\"center\" style=\"background:#eff6ff;border-radius:12px;padding:28px 20px\">"
                + "<span style=\"font-family:'JetBrains Mono','SF Mono','Consolas',monospace;font-size:40px;font-weight:800;color:#2563eb;letter-spacing:10px;line-height:1\">" + code + "</span>"
                + "</td></tr></table>"
                + "<p style=\"margin:0 0 4px;font-size:13px;color:#94a3b8;text-align:center\">验证码 5 分钟内有效，请勿泄露给他人</p>"
                + "<p style=\"margin:0 0 18px;font-size:12px;color:#cbd5e1;text-align:center\">如非本人操作，请忽略此邮件</p>"
                + "<table width=\"100%\" cellpadding=\"0\" cellspacing=\"0\"><tr><td align=\"center\">"
                + "<span style=\"display:inline-block;padding:10px 20px;background:#f1f5f9;border-radius:24px;font-size:13px;color:#64748b;font-style:italic;line-height:1.6;max-width:380px\">"
                + "「任何傻瓜都能写出计算机能懂的代码，好的程序员写出人能读懂的代码。」"
                + "</span></td></tr></table>";
            helper.setText(emailShell("邮箱验证码", body), true);
            mailSender.send(message);
            logger.debug("[EMAIL] Sent to {}", LogSanitizer.maskEmail(toEmail));
        } catch (Exception e) {
            // 发送失败，删除 Redis 中的 code 和 cooldown
            stringRedisTemplate.delete(CODE_PREFIX + key);
            stringRedisTemplate.delete(cdKey);
            logger.error("[EMAIL] Send failed to {}", LogSanitizer.maskEmail(toEmail), e);
            throw new RuntimeException("邮件发送失败: " + e.getMessage());
        }
    }

    /** 获取剩余冷却秒数，-1 表示可以发送 */
    public long getCooldownSeconds(String key) {
        String cdKey = COOLDOWN_PREFIX + key.trim();
        Long remaining = stringRedisTemplate.getExpire(cdKey);
        return (remaining != null && remaining > 0) ? remaining : -1;
    }

    @Transactional
    public boolean verifyCode(String email, String code) {
        // 优先查 Redis
        String redisCode = stringRedisTemplate.opsForValue().get(CODE_PREFIX + email.trim());
        if (redisCode != null && redisCode.equals(code)) {
            stringRedisTemplate.delete(CODE_PREFIX + email.trim());
            logger.debug("[CODE] Redis verified OK for {}", LogSanitizer.maskEmail(email));
            return true;
        }
        // 回退查 DB（兼容旧数据）
        VerificationCode vc = verificationCodeRepository
            .findTopByEmailAndUsedFalseOrderByExpireTimeDesc(email.trim()).orElse(null);
        if (vc == null) return false;
        if (vc.getExpireTime().isBefore(LocalDateTime.now())) return false;
        if (!vc.getCode().equals(code)) return false;
        vc.setUsed(true);
        verificationCodeRepository.save(vc);
        logger.debug("[CODE] DB verified OK for {}", LogSanitizer.maskEmail(email));
        return true;
    }

    /** @deprecated 使用 Redis 版本 sendVerificationCode */
    @Transactional
    public void storeVerificationCode(String key, String code) {
        stringRedisTemplate.opsForValue().set(CODE_PREFIX + key.trim(), code, CODE_TTL);
    }

    /** 发送邮箱验证邮件（用于注册后验证邮箱所有权） */
    @org.springframework.scheduling.annotation.Async
    public boolean sendEmailVerification(String toEmail, Integer userId) {
        String token = UUID.randomUUID().toString();
        // 存入 Redis，24小时有效
        stringRedisTemplate.opsForValue().set("verify:email:" + token, String.valueOf(userId), Duration.ofHours(24));

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(toEmail);
            helper.setSubject("CodeLab OJ 邮箱验证");
            // LOW-15: 移除前端端口前缀，直接构造后端验证URL（避免硬编码端口替换）
            String verifyUrl = baseUrl.replaceFirst(":\\d+", "") + ":8080/user/verify-email?token=" + token;
            String body = "<p style=\"margin:0 0 20px;font-size:15px;color:#475569;line-height:1.7\">感谢注册 CodeLab OJ！请点击下方按钮验证您的邮箱地址：</p>"
                + "<table width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin-bottom:20px\"><tr><td align=\"center\">"
                + "<a href=\"" + verifyUrl + "\" style=\"display:inline-block;padding:14px 40px;background:linear-gradient(135deg,#2563eb,#4f46e5);color:#fff;text-decoration:none;border-radius:10px;font-size:15px;font-weight:600;box-shadow:0 4px 12px rgba(37,99,235,.3)\">验证邮箱</a>"
                + "</td></tr></table>"
                + "<p style=\"margin:0 0 4px;font-size:13px;color:#94a3b8;text-align:center\">链接 24 小时内有效，请尽快完成验证</p>"
                + "<p style=\"margin:0;font-size:12px;color:#cbd5e1;text-align:center\">如非本人操作，请忽略此邮件</p>";
            helper.setText(emailShell("验证您的邮箱", body), true);
            mailSender.send(message);
            logger.debug("[EMAIL] Verification email sent to {}", LogSanitizer.maskEmail(toEmail));
            return true;
        } catch (MessagingException e) {
            logger.error("[EMAIL] Verification email send failed to {}", LogSanitizer.maskEmail(toEmail), e);
            return false;
        }
    }

    /** 验证邮箱token */
    public Integer verifyEmailToken(String token) {
        try {
            String userIdStr = stringRedisTemplate.opsForValue().get("verify:email:" + token);
            if (userIdStr == null) return null;
            stringRedisTemplate.delete("verify:email:" + token);
            return Integer.parseInt(userIdStr);
        } catch (NumberFormatException e) {
            logger.warn("邮箱token无效: {}", token);
            return null;
        }
    }

    /** 每小时清理过期的验证码 */
    @Scheduled(fixedRate = 3600000)
    public void cleanExpiredCodes() {
        verificationCodeRepository.deleteByExpireTimeBefore(LocalDateTime.now());
    }
}
