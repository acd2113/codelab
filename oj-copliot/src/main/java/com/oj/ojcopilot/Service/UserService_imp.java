package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.dto.RegisterRequest;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class UserService_imp implements UserService {
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private EmailService emailService;
    @Autowired private JwtUtil jwtUtil;

    @Autowired private StringRedisTemplate stringRedisTemplate;
    @Autowired private Validator validator;
    private static final int MAX_ATTEMPTS = 5;
    /** M11: IP 级最大失败次数（防账号 DoS，宽松阈值） */
    private static final int MAX_IP_ATTEMPTS = 20;
    private static final long LOCK_DURATION_SEC = 15 * 60;
    private static final String FAILED_KEY_PREFIX = "login:failed:";
    private static final String LOCKED_KEY_PREFIX = "login:locked:";
    /** M11: IP 级失败计数 */
    private static final String IP_FAILED_KEY_PREFIX = "login:ip:failed:";
    private static final String IP_LOCKED_KEY_PREFIX = "login:ip:locked:";

    @Override
    @Transactional
    public String register(String account, String password, String confirmPassword, String email, String phone, String code) {
        // Bean Validation 手动校验
        RegisterRequest req = new RegisterRequest();
        req.setAccount(account);
        req.setPassword(password);
        req.setConfirmPassword(confirmPassword);
        req.setEmail(email);
        req.setPhone(phone);
        req.setCode(code);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(req);
        if (!violations.isEmpty()) {
            return violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.joining("; "));
        }

        // 业务逻辑校验：确认密码一致性 + 密码强度（公共校验方法）
        if (!password.equals(confirmPassword)) return "两次密码不一致";
        String pwdError = validatePassword(password);
        if (pwdError != null) return pwdError;

        if (userRepository.findByAccount(account) != null) return "账号已存在";
        if (email != null && !email.isBlank() && userRepository.findByEmail(email.trim()) != null) return "该邮箱已被注册";
        if (phone != null && !phone.isBlank() && userRepository.findByPhone(phone.trim()) != null) return "该手机号已被注册";

        // 支持邮箱验证码或短信验证码
        boolean verified = false;
        if (email != null && !email.isBlank()) {
            verified = emailService.verifyCode(email, code);
        } else if (phone != null && !phone.isBlank()) {
            verified = emailService.verifyCode("phone:" + phone, code);
        }
        if (!verified) return "验证码错误或已过期";

        User newUser = new User();
        newUser.setAccount(account);
        newUser.setPassword(passwordEncoder.encode(password));
        newUser.setApiKey(JwtUtil.sha256(java.util.UUID.randomUUID().toString()));
        newUser.setAvatar("https://ui-avatars.com/api/?name=" + java.net.URLEncoder.encode(account, java.nio.charset.StandardCharsets.UTF_8) + "&background=6366f1&color=fff&size=128");
        if (email != null && !email.isBlank()) newUser.setEmail(email);
        if (phone != null && !phone.isBlank()) newUser.setPhone(phone.trim());
        userRepository.save(newUser);
        return "注册成功";
    }

    @Override
    public User login(String account, String password, String ip) {
        // M11: IP 级锁定 — 防止单个 IP 批量爆破任意账号
        if (ip != null && Boolean.TRUE.equals(stringRedisTemplate.hasKey(IP_LOCKED_KEY_PREFIX + ip))) {
            return null;
        }
        // 检查是否被Redis持久化锁定（TTL到期自动消失）
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(LOCKED_KEY_PREFIX + account))) {
            return null; // 仍在锁定期
        }
        // 支持账号名/手机号/邮箱三种登录
        User user = userRepository.findByAccount(account);
        if (user == null && account.matches("^1[3-9]\\d{9}$")) user = userRepository.findByPhone(account);
        if (user == null && account.contains("@")) user = userRepository.findByEmail(account);
        if (user == null) { trackFailed(account, ip); return null; }
        if (!passwordEncoder.matches(password, user.getPassword())) { trackFailed(account, ip); return null; }
        // 登录成功，清除失败记录
        stringRedisTemplate.delete(FAILED_KEY_PREFIX + account);
        stringRedisTemplate.delete(LOCKED_KEY_PREFIX + account);
        if (ip != null) {
            stringRedisTemplate.delete(IP_FAILED_KEY_PREFIX + ip);
            stringRedisTemplate.delete(IP_LOCKED_KEY_PREFIX + ip);
        }
        return user;
    }

    @Override
    public String validatePassword(String password) {
        if (password == null || password.isBlank()) return "密码不能为空";
        if (password.length() < 8) return "密码长度至少8位";
        if (!password.matches(".*[a-zA-Z].*") || !password.matches(".*[0-9].*")) return "密码需包含字母和数字";
        return null; // null表示校验通过
    }

    private void trackFailed(String account, String ip) {
        // M11: IP 级失败计数
        if (ip != null) {
            String ipFailedKey = IP_FAILED_KEY_PREFIX + ip;
            Long ipAttempts = stringRedisTemplate.opsForValue().increment(ipFailedKey);
            if (ipAttempts != null && ipAttempts == 1) {
                stringRedisTemplate.expire(ipFailedKey, LOCK_DURATION_SEC, TimeUnit.SECONDS);
            }
            if (ipAttempts != null && ipAttempts >= MAX_IP_ATTEMPTS) {
                stringRedisTemplate.opsForValue().set(IP_LOCKED_KEY_PREFIX + ip, "1",
                        LOCK_DURATION_SEC, TimeUnit.SECONDS);
            }
        }
        // 账号级失败计数
        String failedKey = FAILED_KEY_PREFIX + account;
        Long attempts = stringRedisTemplate.opsForValue().increment(failedKey);
        // M12: 只在首次设置 TTL，后续失败不刷新（防攻击者无限续期）
        if (attempts != null && attempts == 1) {
            stringRedisTemplate.expire(failedKey, LOCK_DURATION_SEC, TimeUnit.SECONDS);
        }
        if (attempts != null && attempts >= MAX_ATTEMPTS) {
            stringRedisTemplate.opsForValue().set(LOCKED_KEY_PREFIX + account, "1",
                    LOCK_DURATION_SEC, TimeUnit.SECONDS);
        }
    }
}
