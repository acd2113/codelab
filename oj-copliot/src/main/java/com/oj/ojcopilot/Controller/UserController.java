package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.EmailService;
import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.Service.SmsService;
import com.oj.ojcopilot.dto.ResetPasswordRequest;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.Service.UserService;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/user")
public class UserController {
    @Autowired private UserService userService;
    @Autowired private UserRepository userRepository;
    @Autowired private EmailService emailService;
    @Autowired private SmsService smsService;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private OperationLogService logService;
    @Autowired private Validator validator;
    @Value("${app.cookie.secure}") private boolean cookieSecure;

    private Map<String, Object> ok(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", 200);
        m.put("message", msg);
        return m;
    }

    private Map<String, Object> err(String msg) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", 400);
        m.put("message", msg);
        return m;
    }

    @PostMapping("/send-code")
    public Map<String, Object> sendCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        if (email == null || email.isBlank()) return err("邮箱不能为空");
        if (userRepository.findByEmail(email.trim()) != null) return err("该邮箱已被注册");
        // 异步发送（EmailService.sendVerificationCode 使用 @Async + 线程池）
        emailService.sendVerificationCode(email);
        return ok("验证码已发送");
    }

    @GetMapping("/code-cooldown")
    public Map<String, Object> codeCooldown(@RequestParam String key) {
        long remaining = emailService.getCooldownSeconds(key);
        return Map.of("code", 200, "remaining", remaining);
    }

    @GetMapping("/verify-email")
    public Map<String, Object> verifyEmail(@RequestParam String token) {
        if (token == null || token.isBlank()) return err("token不能为空");
        Integer userId = emailService.verifyEmailToken(token);
        if (userId == null) return err("验证链接无效或已过期");
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return err("用户不存在");
        if (Boolean.TRUE.equals(user.getEmailVerified())) return ok("邮箱已验证，无需重复验证");
        user.setEmailVerified(true);
        userRepository.save(user);
        return ok("邮箱验证成功");
    }

    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody Map<String, String> params, HttpServletRequest request, HttpServletResponse response) {
        String account = params.get("account");
        String password = params.get("password");
        String confirmPassword = params.get("confirmPassword");
        String email = params.get("email");
        String phone = params.get("phone");
        String code = params.get("code");
        String result = userService.register(account, password, confirmPassword, email, phone, code);
        if ("注册成功".equals(result)) {
            logService.logUser(account, ActionType.REGISTER, OperationTargetType.USER, null, "新用户注册: " + account, request);
            // 注册后自动登录：签发JWT + 设置httpOnly cookie + 生成refreshToken
            User user = userService.login(account, password, null);
            if (user != null) {
                String token = jwtUtil.generateToken(account, user.getTokenVersion() != null ? user.getTokenVersion() : 0);
                String refreshToken = jwtUtil.generateRefreshToken(account, user.getTokenVersion() != null ? user.getTokenVersion() : 0);
                ResponseCookie cookie = ResponseCookie.from("oj_token", token)
                        .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(86400).build();
                response.addHeader("Set-Cookie", cookie.toString());
                Map<String, Object> resultMap = new HashMap<>();
                resultMap.put("code", 200);
                resultMap.put("message", "注册成功");
                resultMap.put("userId", user.getId());
                resultMap.put("account", user.getAccount());
                resultMap.put("avatar", user.getAvatar() != null ? user.getAvatar() : "");
                resultMap.put("problemPermission", user.getProblemPermission() != null ? user.getProblemPermission() : 0);
                resultMap.put("refreshToken", refreshToken);
                return resultMap;
            }
            return ok(result);
        }
        return err(result);
    }

    @PostMapping("/send-sms")
    public Map<String, Object> sendSms(@RequestBody Map<String, String> params) {
        // 短信服务暂未接入，返回明确提示
        return err("短信服务暂未开放，请使用邮箱验证");
    }

    @PostMapping("/send-reset-code")
    public Map<String, Object> sendResetCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        String phone = params.get("phone");
        if (email != null && !email.isBlank()) {
            // M-INP-4: 不泄露邮箱是否已注册 — 无论是否存在都返回相同消息
            if (userRepository.findByEmail(email.trim()) != null) {
                emailService.sendVerificationCode(email);
            }
            return ok("如该邮箱已注册，验证码已发送");
        }
        if (phone != null && !phone.isBlank()) {
            if (!phone.matches("^1[3-9]\\d{9}$")) return err("手机号格式不正确");
            if (userRepository.findByPhone(phone.trim()) != null) {
                String code = String.format("%06d", new java.security.SecureRandom().nextInt(1000000));
                smsService.sendVerificationCode(phone, code);
                emailService.storeVerificationCode("phone:" + phone, code);
            }
            return ok("如该手机号已注册，验证码已发送");
        }
        return err("请输入邮箱或手机号");
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> params,
                                      HttpServletRequest request,
                                      HttpServletResponse response) {
        String account = params.get("account");
        String password = params.get("password");
        if (account == null || account.isBlank()) return err("账号不能为空");
        if (password == null || password.isBlank()) return err("密码不能为空");

        User user = userService.login(account, password, getClientIp(request));
        if (user == null) return err("账号或密码错误");

        logService.logUser(account, ActionType.LOGIN, OperationTargetType.USER, user.getId(), "用户登录: " + account, request);

        String token = jwtUtil.generateToken(account, user.getTokenVersion() != null ? user.getTokenVersion() : 0);
        String refreshToken = jwtUtil.generateRefreshToken(account, user.getTokenVersion() != null ? user.getTokenVersion() : 0);
        // 设置 httpOnly cookie（JS 不可读，防止 XSS 窃取）
        ResponseCookie cookie = ResponseCookie.from("oj_token", token)
                .httpOnly(true)
                .secure(cookieSecure) // 通过 COOKIE_SECURE 环境变量控制，生产环境应设为 true（需 HTTPS）
                .sameSite("Strict")
                .path("/")
                .maxAge(86400) // 24小时，与 JWT 过期时间一致
                .build();
        response.addHeader("Set-Cookie", cookie.toString());

        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("message", "登录成功");
        // 不再返回 token 到 response body（仅通过 httpOnly cookie 传递）
        result.put("userId", user.getId());
        result.put("account", user.getAccount());
        result.put("avatar", user.getAvatar());
        result.put("problemPermission", user.getProblemPermission());
        result.put("refreshToken", refreshToken);
        return result;
    }

    @GetMapping("/me")
    public Map<String, Object> getCurrentUser(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("code", 401);
            err.put("message", "未登录");
            return err;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            Map<String, Object> err = new HashMap<>();
            err.put("code", 401);
            err.put("message", "用户不存在");
            return err;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("userId", user.getId());
        result.put("account", user.getAccount());
        result.put("avatar", user.getAvatar());
        result.put("problemPermission", user.getProblemPermission());
        return result;
    }

    @PostMapping("/reset-password")
    public Map<String, Object> resetPassword(@RequestBody Map<String, String> params, HttpServletRequest request) {
        String email = params.get("email");
        String phone = params.get("phone");
        String code = params.get("code");
        String newPassword = params.get("newPassword");

        // Bean Validation 手动校验
        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setEmail(email);
        req.setPhone(phone);
        req.setNewPassword(newPassword);
        req.setCode(code);

        Set<ConstraintViolation<ResetPasswordRequest>> violations = validator.validate(req);
        if (!violations.isEmpty()) {
            String msg = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.joining("; "));
            return err(msg);
        }

        if ((email == null || email.isBlank()) && (phone == null || phone.isBlank())) {
            return err("请输入邮箱或手机号");
        }

        // M-INP-4: 不泄露用户是否存在（与 sendResetCode 一致的防枚举策略）
        User user = null;
        if (email != null && !email.isBlank()) {
            user = userRepository.findByEmail(email.trim());
        } else {
            user = userRepository.findByPhone(phone.trim());
        }
        if (user == null) return err("验证码错误或账号不存在");
        String verifyKey = email != null && !email.isBlank() ? email : "phone:" + phone;
        if (!emailService.verifyCode(verifyKey, code)) return err("验证码错误或已过期");
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        logService.logUser(user.getAccount(), ActionType.UPDATE, OperationTargetType.USER, user.getId(), "重置密码", request);
        return ok("密码重置成功");
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(@RequestBody Map<String, String> params,
                                        HttpServletRequest request,
                                        HttpServletResponse response) {
        String refreshToken = params.get("refreshToken");
        if (refreshToken == null || refreshToken.isBlank()) return err("refreshToken不能为空");

        // 从 Redis 读取 refresh token 数据（格式: "username:tokenVersion"）
        String rtData = jwtUtil.getRefreshTokenData(refreshToken);
        if (rtData == null) return err("refreshToken无效或已过期");
        String username = jwtUtil.extractUsernameFromRefreshData(rtData);
        if (username == null) return err("refreshToken格式无效");

        User user = userRepository.findByAccount(username);
        if (user == null || Boolean.TRUE.equals(user.getBanned()) || !Boolean.FALSE.equals(user.getEnabled()))
            return err("用户不存在或已被禁用");

        // C-AUTH-5: 校验 tokenVersion — 用户强制登出所有设备后旧 refresh token 失效
        int currentVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0;
        if (!jwtUtil.validateRefreshTokenVersion(rtData, currentVersion))
            return err("refreshToken已失效，请重新登录");

        // 删除旧 refreshToken（rotation 防重放）
        jwtUtil.deleteRefreshToken(refreshToken);

        // 签发新 accessToken + 新 refreshToken
        String newToken = jwtUtil.generateToken(username, currentVersion);
        String newRefreshToken = jwtUtil.generateRefreshToken(username, currentVersion);

        ResponseCookie cookie = ResponseCookie.from("oj_token", newToken)
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(86400).build();
        response.addHeader("Set-Cookie", cookie.toString());

        logService.logUser(username, ActionType.LOGIN, OperationTargetType.USER, user.getId(), "Token刷新（静默续期）", request);

        Map<String, Object> result = new HashMap<>();
        result.put("code", 200);
        result.put("message", "Token已刷新");
        result.put("userId", user.getId());
        result.put("account", user.getAccount());
        result.put("avatar", user.getAvatar());
        result.put("problemPermission", user.getProblemPermission());
        result.put("refreshToken", newRefreshToken);
        return result;
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response,
                                       @RequestBody(required = false) Map<String, String> params) {
        // 删除 refreshToken（如果前端传了）
        if (params != null && params.containsKey("refreshToken")) {
            jwtUtil.deleteRefreshToken(params.get("refreshToken"));
        }
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId != null) {
            User user = userRepository.findById(userId).orElse(null);
            if (user != null) {
                user.setLastActive(null);
                userRepository.save(user);
                if (logService != null) logService.logUser(user.getAccount(), ActionType.LOGOUT, OperationTargetType.USER, userId, "用户退出登录", request);
            }
        }
        // 将当前token加入黑名单
        String token = null;
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) token = auth.substring(7);
        else {
            jakarta.servlet.http.Cookie[] cookies = request.getCookies();
            if (cookies != null) for (var c : cookies) if ("oj_token".equals(c.getName())) { token = c.getValue(); break; }
        }
        if (token != null) jwtUtil.blacklistToken(token);
        // 清除 httpOnly cookie
        ResponseCookie cookie = ResponseCookie.from("oj_token", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(0)
                .build();
        response.addHeader("Set-Cookie", cookie.toString());
        return ok("已退出");
    }

    @PostMapping("/logout-all")
    public Map<String, Object> logoutAll(HttpServletRequest request, HttpServletResponse response,
                                          @RequestBody(required = false) Map<String, String> params) {
        // 删除 refreshToken（如果前端传了）
        if (params != null && params.containsKey("refreshToken")) {
            jwtUtil.deleteRefreshToken(params.get("refreshToken"));
        }
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null) return err("未登录");
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return err("用户不存在");
        // tokenVersion+1，使所有旧token因版本不匹配而自动失效
        int newVersion = (user.getTokenVersion() != null ? user.getTokenVersion() : 0) + 1;
        user.setTokenVersion(newVersion);
        user.setLastActive(null);
        userRepository.save(user);
        // 同时将当前token加入黑名单
        String token = null;
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) token = auth.substring(7);
        else {
            jakarta.servlet.http.Cookie[] cookies = request.getCookies();
            if (cookies != null) for (var c : cookies) if ("oj_token".equals(c.getName())) { token = c.getValue(); break; }
        }
        if (token != null) jwtUtil.blacklistToken(token);
        // 清除 httpOnly cookie
        ResponseCookie cookie = ResponseCookie.from("oj_token", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path("/")
                .maxAge(0)
                .build();
        response.addHeader("Set-Cookie", cookie.toString());
        if (logService != null) logService.logUser(user.getAccount(), ActionType.LOGOUT, OperationTargetType.USER, userId, "强制登出所有设备", request);
        return ok("已登出所有设备");
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) ip = request.getHeader("X-Real-IP");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) ip = request.getRemoteAddr();
        if (ip != null && ip.contains(",")) ip = ip.split(",")[0].trim();
        return ip;
    }
}
