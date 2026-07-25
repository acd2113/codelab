package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.ContentFilterService;
import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.Service.WsPushService;
import com.oj.ojcopilot.enums.*;
import com.oj.ojcopilot.pojo.ApiResponse;
import com.oj.ojcopilot.pojo.Message;
import com.oj.ojcopilot.pojo.MessageType;
import com.oj.ojcopilot.pojo.ReportStatus;
import com.oj.ojcopilot.repository.MessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin")
public class AdminController {
    @Autowired private UserRepository userRepository;
    @Autowired private ProblemRepository problemRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private AdminRepository adminRepository;
    @Autowired private ContestRepository contestRepository;
    @Autowired private TestCaseRepository testCaseRepository;
    @Autowired private ContestProblemRepository contestProblemRepository;
    @Autowired private ContestAnnouncementRepository contestAnnouncementRepository;
    @Autowired private BookmarkRepository bookmarkRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private OperationLogService logService;
    @Autowired private OperationLogRepository logRepository;
    @Autowired private ContestRegistrationRepository contestRegistrationRepository;
    @Autowired private ReportRepository reportRepository;
    @Autowired private MessageRepository messageRepository;
    @Autowired private ContentFilterService contentFilterService;
    @Autowired private WsPushService wsPushService;
    @Autowired private StringRedisTemplate stringRedisTemplate;
    @Value("${spring.datasource.url}") private String datasourceUrl;
    @Value("${spring.datasource.username}") private String datasourceUsername;
    @Value("${spring.datasource.password}") private String datasourcePassword;
    @Value("${app.cookie.secure}") private boolean cookieSecure;
    @Value("${app.upload-dir:uploads}") private String uploadDir;
    private static final Logger logger = LoggerFactory.getLogger(AdminController.class);

    // 登录暴力破解防护（Redis持久化）
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final long LOGIN_LOCK_DURATION_SEC = 15 * 60;
    private static final String LOGIN_FAILED_KEY_PREFIX = "login:failed:";
    private static final String LOGIN_LOCKED_KEY_PREFIX = "login:locked:";

    private void log(HttpServletRequest req, ActionType action, OperationTargetType targetType, Integer targetId, String detail) {
        try {
            String account = (String) req.getAttribute("admin_account");
            if (account == null) account = "admin";
            logService.log(account, action, targetType, targetId, detail, req);
        } catch (Exception e) {
            logger.warn("写入操作日志失败: {}", e.getMessage());
        }
    }

    @Autowired private com.oj.ojcopilot.utils.JwtUtil jwtUtil;

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body, HttpServletRequest request,
            jakarta.servlet.http.HttpServletResponse response) {
        Map<String, Object> r = new HashMap<>();
        String account = body.get("account"), password = body.get("password");
        if (account == null || password == null) { r.put("ok", false); r.put("msg", "请输入账号密码"); return r; }

        // Redis 持久化暴力破解防护：检查是否被锁定
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(LOGIN_LOCKED_KEY_PREFIX + account))) {
            r.put("ok", false); r.put("msg", "账号已被临时锁定，请15分钟后再试");
            return r;
        }

        Admin admin = adminRepository.findByAccount(account);
        if (admin == null || !passwordEncoder.matches(password, admin.getPassword())) {
            trackLoginFailed(account);
            r.put("ok", false); r.put("msg", "账号或密码错误"); return r;
        }

        // 登录成功，清除失败记录
        stringRedisTemplate.delete(LOGIN_FAILED_KEY_PREFIX + account);
        stringRedisTemplate.delete(LOGIN_LOCKED_KEY_PREFIX + account);

        String token = jwtUtil.generateToken(admin.getAccount(), admin.getTokenVersion() != null ? admin.getTokenVersion() : 0);
        // C4: 通过 httpOnly cookie 传递 admin token（防 XSS 窃取）
        ResponseCookie cookie = ResponseCookie.from("admin_token", token)
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(86400).build();
        response.addHeader("Set-Cookie", cookie.toString());
        r.put("ok", true); r.put("account", admin.getAccount());
        log(request, ActionType.LOGIN, OperationTargetType.ADMIN, admin.getId(), "管理员登录: " + admin.getAccount());
        return r;
    }

    /**
     * 记录登录失败次数，达到阈值后锁定15分钟（Redis持久化）
     */
    private void trackLoginFailed(String account) {
        String failedKey = LOGIN_FAILED_KEY_PREFIX + account;
        Long attempts = stringRedisTemplate.opsForValue().increment(failedKey);
        stringRedisTemplate.expire(failedKey, LOGIN_LOCK_DURATION_SEC, TimeUnit.SECONDS);
        if (attempts != null && attempts >= MAX_LOGIN_ATTEMPTS) {
            stringRedisTemplate.opsForValue().set(LOGIN_LOCKED_KEY_PREFIX + account, "1",
                    LOGIN_LOCK_DURATION_SEC, TimeUnit.SECONDS);
        }
    }

    /**
     * 验证当前 session 是否有效（管理员仍存在于数据库）
     */
    @GetMapping("/check")
    public Map<String, Object> checkAuth(HttpServletRequest request) {
        Map<String, Object> r = new HashMap<>();
        String adminAccount = (String) request.getAttribute("admin_account");
        if (adminAccount == null) {
            r.put("ok", false); r.put("msg", "未登录");
            return r;
        }
        Admin admin = adminRepository.findByAccount(adminAccount);
        if (admin == null) {
            r.put("ok", false); r.put("msg", "管理员账号已被删除");
            return r;
        }
        r.put("ok", true); r.put("account", admin.getAccount());
        return r;
    }

    /**
     * 退出登录，清除 session
     */
    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request, HttpServletResponse response) {
        String adminAccount = (String) request.getAttribute("admin_account");
        if (adminAccount != null) {
            // 黑名单当前 token
            String token = extractAdminToken(request);
            if (token != null) jwtUtil.blacklistToken(token);
            log(request, ActionType.LOGOUT, OperationTargetType.ADMIN, null, "管理员退出登录");
        }
        // 清除 admin_token cookie
        ResponseCookie cookie = ResponseCookie.from("admin_token", "")
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(0).build();
        response.addHeader("Set-Cookie", cookie.toString());
        Map<String, Object> r = new HashMap<>();
        r.put("ok", true);
        return r;
    }

    /** 强制登出所有设备（递增 tokenVersion 使所有旧 token 失效） */
    @PostMapping("/logout-all")
    public Map<String, Object> logoutAll(HttpServletRequest request, HttpServletResponse response) {
        String adminAccount = (String) request.getAttribute("admin_account");
        if (adminAccount == null) {
            Map<String, Object> r = new HashMap<>();
            r.put("ok", false); r.put("msg", "未登录");
            return r;
        }
        Admin admin = adminRepository.findByAccount(adminAccount);
        if (admin != null) {
            admin.setTokenVersion((admin.getTokenVersion() != null ? admin.getTokenVersion() : 0) + 1);
            adminRepository.save(admin);
        }
        // 黑名单当前 token + 清除 cookie
        String token = extractAdminToken(request);
        if (token != null) jwtUtil.blacklistToken(token);
        ResponseCookie cookie = ResponseCookie.from("admin_token", "")
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(0).build();
        response.addHeader("Set-Cookie", cookie.toString());
        log(request, ActionType.LOGOUT, OperationTargetType.ADMIN, null, "管理员强制登出所有设备");
        Map<String, Object> r = new HashMap<>();
        r.put("ok", true);
        return r;
    }

    private String extractAdminToken(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) return auth.substring(7);
        jakarta.servlet.http.Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (var c : cookies) if ("admin_token".equals(c.getName())) return c.getValue();
        }
        return null;
    }

    // --- Profile ---

    @GetMapping("/profile")
    public Map<String, Object> getProfile(@RequestParam String account) {
        Map<String, Object> r = new HashMap<>();
        Admin admin = adminRepository.findByAccount(account);
        if (admin == null) { r.put("ok", false); return r; }
        r.put("ok", true); r.put("account", admin.getAccount());
        r.put("createTime", admin.getCreateTime());
        return r;
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@RequestParam String account, @RequestBody Map<String, String> data,
                                             HttpServletRequest request) {
        // C21: 只能修改自己的资料
        String currentAdmin = (String) request.getAttribute("admin_account");
        if (currentAdmin == null || !currentAdmin.equals(account)) {
            return ApiResponse.error("只能修改自己的资料");
        }
        Admin admin = adminRepository.findByAccount(account);
        if (admin == null) return ApiResponse.error("管理员不存在");
        String newPwd = data.get("newPassword");
        String oldPwd = data.get("oldPassword");
        if (newPwd != null && !newPwd.isBlank()) {
            if (oldPwd == null || !passwordEncoder.matches(oldPwd, admin.getPassword()))
                return ApiResponse.error("原密码错误");
            admin.setPassword(passwordEncoder.encode(newPwd));
        }
        if (data.get("account") != null && !data.get("account").equals(admin.getAccount())) {
            admin.setAccount(data.get("account"));
            // M-AUTH-3: 改名时递增tokenVersion，使旧JWT立即失效
            admin.setTokenVersion((admin.getTokenVersion() != null ? admin.getTokenVersion() : 0) + 1);
        }
        adminRepository.save(admin);
        return ApiResponse.success();
    }

    // --- Admin Account Management ---

    @GetMapping("/accounts")
    public List<Admin> listAccounts() {
        List<Admin> list = adminRepository.findAll();
        list.forEach(a -> a.setPassword(null));
        return list;
    }

    @PostMapping("/accounts")
    public Map<String, Object> createAccount(@RequestBody Admin data, HttpServletRequest request) {
        if (data.getAccount() == null || data.getAccount().isBlank()) return ApiResponse.error("账号不能为空");
        if (data.getPassword() == null || data.getPassword().isBlank()) return ApiResponse.error("密码不能为空");
        if (adminRepository.findByAccount(data.getAccount()) != null) return ApiResponse.error("账号已存在");
        data.setPassword(passwordEncoder.encode(data.getPassword()));
        adminRepository.save(data);
        log(request, ActionType.CREATE, OperationTargetType.ACCOUNT, data.getId(), "创建管理员: " + data.getAccount());
        return ApiResponse.success();
    }

    @PutMapping("/accounts/{id}")
    public Map<String, Object> updateAccount(@PathVariable Integer id, @RequestBody Admin data, HttpServletRequest request) {
        Admin admin = adminRepository.findById(id).orElse(null);
        if (admin == null) return ApiResponse.error("管理员不存在");
        if (data.getAccount() != null && !data.getAccount().equals(admin.getAccount())) {
            if (adminRepository.findByAccount(data.getAccount()) != null) return ApiResponse.error("账号已存在");
            admin.setAccount(data.getAccount());
        }
        if (data.getPassword() != null && !data.getPassword().isBlank())
            admin.setPassword(passwordEncoder.encode(data.getPassword()));
        adminRepository.save(admin);
        log(request, ActionType.UPDATE, OperationTargetType.ADMIN, id, "更新管理员账号");
        return ApiResponse.success();
    }

    @DeleteMapping("/accounts/{id}")
    public Map<String, Object> deleteAccount(@PathVariable Integer id, HttpServletRequest request) {
        if (adminRepository.count() <= 1) return ApiResponse.error("至少保留一个管理员");
        Admin a = adminRepository.findById(id).orElse(null);
        String account = a != null ? a.getAccount() : "未知";
        adminRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.ACCOUNT, id, "删除管理员: " + account);
        return ApiResponse.success();
    }

    @DeleteMapping("/accounts/batch")
    @Transactional
    public Map<String, Object> deleteAccountsBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的管理员");
        long remaining = adminRepository.count() - ids.size();
        if (remaining < 1) return Map.of("ok", false, "msg", "至少保留一个管理员");
        int count = 0;
        for (Integer id : ids) { adminRepository.deleteById(id); count++; }
        log(request, ActionType.DELETE, OperationTargetType.ACCOUNT, null, "批量删除管理员: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    // --- User Management ---

    @GetMapping("/users")
    public Map<String, Object> listUsers(@RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") Integer page, @RequestParam(defaultValue = "20") Integer size) {
        var pageable = org.springframework.data.domain.PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id"));
        var p = (keyword != null && !keyword.isBlank())
            ? userRepository.findByAccountContainingOrEmailContaining(keyword, keyword, pageable)
            : userRepository.findAll(pageable);
        p.getContent().forEach(u -> u.setPassword(null));
        return Map.of("users", p.getContent(), "total", p.getTotalElements(), "pages", p.getTotalPages());
    }

    @PostMapping("/users")
    public Map<String, Object> createUser(@RequestBody User user, HttpServletRequest request) {
        if (user.getAccount() == null || user.getAccount().isBlank()) return ApiResponse.error("账号不能为空");
        if (user.getPassword() == null || user.getPassword().isBlank()) return ApiResponse.error("密码不能为空");
        if (userRepository.findByAccount(user.getAccount()) != null) return ApiResponse.error("账号已存在");
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        userRepository.save(user);
        log(request, ActionType.CREATE, OperationTargetType.USER, user.getId(), "创建用户: " + user.getAccount());
        return ApiResponse.success();
    }

    @PutMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable Integer id, @RequestBody User data, HttpServletRequest request) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        if (data.getAccount() != null && !data.getAccount().equals(user.getAccount())) {
            if (userRepository.findByAccount(data.getAccount()) != null) return ApiResponse.error("账号已存在");
            user.setAccount(data.getAccount());
        }
        if (data.getEmail() != null && !data.getEmail().equals(user.getEmail())) {
            if (userRepository.findByEmail(data.getEmail()) != null) return ApiResponse.error("邮箱已被占用");
            user.setEmail(data.getEmail());
        }
        if (data.getPassword() != null && !data.getPassword().isBlank())
            user.setPassword(passwordEncoder.encode(data.getPassword()));
        userRepository.save(user);
        log(request, ActionType.UPDATE, OperationTargetType.USER, id, "更新用户: " + user.getAccount());
        return ApiResponse.success();
    }

    @DeleteMapping("/users/{id}")
    public Map<String, Object> deleteUser(@PathVariable Integer id, HttpServletRequest request) {
        User u = userRepository.findById(id).orElse(null);
        String account = u != null ? u.getAccount() : "未知";
        userRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.USER, id, "删除用户: " + account);
        return ApiResponse.success();
    }

    @DeleteMapping("/users/batch")
    @Transactional
    public Map<String, Object> deleteUsersBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的用户");
        int count = 0;
        for (Integer id : ids) {
            User u = userRepository.findById(id).orElse(null);
            if (u != null && !"admin".equals(u.getAccount())) {
                userRepository.deleteById(id); count++;
            }
        }
        log(request, ActionType.DELETE, OperationTargetType.USER, null, "批量删除用户: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    @PutMapping("/users/{id}/permission")
    public Map<String, Object> setPermission(@PathVariable Integer id, @RequestParam Integer permission, HttpServletRequest request) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        user.setProblemPermission(permission);
        userRepository.save(user);
        log(request, ActionType.UPDATE, OperationTargetType.USER, id, "设置权限: " + user.getAccount() + " → " + (permission == 1 ? "管理员" : "普通"));
        return ApiResponse.success();
    }

    @PutMapping("/users/{id}/ban")
    public Map<String, Object> toggleBan(@PathVariable Integer id, @RequestParam Boolean banned, HttpServletRequest request) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        user.setBanned(banned);
        userRepository.save(user);
        log(request, ActionType.UPDATE, OperationTargetType.USER, id, (banned ? "禁用" : "启用") + "用户: " + user.getAccount());
        return ApiResponse.success();
    }

    @PostMapping("/users/send-system-msg")
    public Map<String, Object> sendSystemMsg(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Integer recipientUserId = Integer.valueOf(body.get("recipientUserId").toString());
        String content = body.get("content") != null ? body.get("content").toString() : "";
        Message msg = new Message();
        msg.setSenderUserId(-2); // SENDER_SYSTEM
        msg.setRecipientUserId(recipientUserId);
        msg.setType(MessageType.SYSTEM_ANNOUNCE);
        msg.setContent(content);
        messageRepository.save(msg);
        try { wsPushService.pushNotification(recipientUserId, "SYSTEM_ANNOUNCE", Map.of("type", "SYSTEM_ANNOUNCE", "content", content)); } catch (Exception e) { /* ignore */ }
        log(request, ActionType.CREATE, OperationTargetType.MESSAGE, msg.getId(), "系统消息发给用户ID: " + recipientUserId);
        return Map.of("ok", true, "id", msg.getId());
    }

    // --- Problem Management ---

    @GetMapping("/problems")
    public List<Problem> listProblems(@RequestParam(required = false) String keyword,
                                      @RequestParam(required = false) Integer userId) {
        if (userId != null && (keyword != null && !keyword.isBlank())) {
            return problemRepository.findAll().stream()
                .filter(p -> p.getUserId().equals(userId) &&
                    p.getTitle().toLowerCase().contains(keyword.toLowerCase()))
                .toList();
        }
        if (userId != null)
            return problemRepository.findByUserId(userId);
        if (keyword != null && !keyword.isBlank())
            return problemRepository.findByTitleContainingIgnoreCase(keyword);
        return problemRepository.findAll();
    }

    @PostMapping("/problems")
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    public Map<String, Object> createProblem(@RequestBody Problem problem, HttpServletRequest request) {
        if (problem.getTitle() == null || problem.getTitle().isBlank()) {
            Map<String, Object> err = new HashMap<>();
            err.put("code", 400); err.put("message", "标题不能为空"); return err;
        }
        // H-AUTH-5: 管理后台创建的题目统一归属系统管理员(userId=1)，不信任客户端userId
        problem.setUserId(1);
        if (problem.getTimeLimit() == null) problem.setTimeLimit(1000);
        if (problem.getMemoryLimit() == null) problem.setMemoryLimit(262144);
        if (problem.getDifficulty() == null) problem.setDifficulty(Difficulty.EASY);
        problemRepository.save(problem);
        log(request, ActionType.CREATE, OperationTargetType.PROBLEM, problem.getId(), "创建题目 #" + problem.getId() + ": " + problem.getTitle());
        Map<String, Object> r = new HashMap<>();
        r.put("code", 200); r.put("id", problem.getId()); r.put("message", "创建成功");
        return r;
    }

    @PutMapping("/problems/{id}")
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    public ResponseEntity<Map<String, Object>> updateProblem(@PathVariable Integer id, @RequestBody Problem data, HttpServletRequest request) {
        Problem p = problemRepository.findById(id).orElse(null);
        if (p == null) return ResponseEntity.status(404).body(Map.of("message", "题目不存在"));
        if (data.getTitle() != null) p.setTitle(data.getTitle());
        if (data.getDescription() != null) p.setDescription(data.getDescription());
        if (data.getDifficulty() != null) p.setDifficulty(data.getDifficulty());
        p.setTimeLimit(data.getTimeLimit() != null ? data.getTimeLimit() : p.getTimeLimit());
        p.setMemoryLimit(data.getMemoryLimit() != null ? data.getMemoryLimit() : p.getMemoryLimit());
        if (data.getInputDesc() != null) p.setInputDesc(data.getInputDesc());
        if (data.getOutputDesc() != null) p.setOutputDesc(data.getOutputDesc());
        if (data.getConstraints() != null) p.setConstraints(data.getConstraints());
        if (data.getDescriptionZh() != null) p.setDescriptionZh(data.getDescriptionZh());
        if (data.getInputDescZh() != null) p.setInputDescZh(data.getInputDescZh());
        if (data.getOutputDescZh() != null) p.setOutputDescZh(data.getOutputDescZh());
        if (data.getConstraintsZh() != null) p.setConstraintsZh(data.getConstraintsZh());
        if (data.getDefaultLang() != null) p.setDefaultLang(data.getDefaultLang());
        if (data.getTags() != null) p.setTags(data.getTags());
        // H-AUTH-5: 不允许通过API转移题目所有权（防止IDOR）
        problemRepository.save(p);
        log(request, ActionType.UPDATE, OperationTargetType.PROBLEM, id, "更新题目 #" + id + ": " + p.getTitle());
        return ResponseEntity.ok(Map.of("message", "更新成功"));
    }

    @DeleteMapping("/problems/{id}")
    @Transactional
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    public Map<String, Object> deleteProblem(@PathVariable Integer id, HttpServletRequest request) {
        Problem p = problemRepository.findById(id).orElse(null);
        String title = p != null ? p.getTitle() : "未知";
        // 级联删除关联数据：测试用例、比赛关联、提交记录、收藏
        testCaseRepository.deleteByProblemId(id);
        contestProblemRepository.deleteByProblemId(id);
        submissionRepository.deleteByProblemId(id);
        bookmarkRepository.deleteByProblemId(id);
        problemRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.PROBLEM, id, "删除题目 #" + id + ": " + title);
        return ApiResponse.success();
    }

    @DeleteMapping("/problems/batch")
    @Transactional
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    public Map<String, Object> deleteProblemsBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的题目");
        int count = 0;
        for (Integer id : ids) {
            testCaseRepository.deleteByProblemId(id);
            contestProblemRepository.deleteByProblemId(id);
            submissionRepository.deleteByProblemId(id);
            bookmarkRepository.deleteByProblemId(id);
            problemRepository.deleteById(id);
            count++;
        }
        log(request, ActionType.DELETE, OperationTargetType.PROBLEM, null, "批量删除题目: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    // --- Submission Management ---

    @GetMapping("/submissions")
    public Map<String, Object> listSubmissions(
            @RequestParam(required = false) Integer problemId,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        // H-RES-1: 分页查询，不再全表加载。过滤仍在应用层（Admin后台低频使用，可接受）
        var pageable = org.springframework.data.domain.PageRequest.of(page - 1, size,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "submitTime"));
        var all = submissionRepository.findAllByOrderBySubmitTimeDesc(pageable);
        SubmissionStatus statusEnum = null;
        if (status != null && !status.isBlank()) {
            try { statusEnum = SubmissionStatus.valueOf(status); } catch (IllegalArgumentException ignored) {}
        }
        final SubmissionStatus finalStatus = statusEnum;
        List<Submission> filtered = all.getContent().stream()
                .filter(s -> problemId == null || problemId.equals(s.getProblemId()))
                .filter(s -> userId == null || userId.equals(s.getUserId()))
                .filter(s -> finalStatus == null || finalStatus.equals(s.getStatus()))
                .collect(Collectors.toList());
        return Map.of("submissions", filtered, "total", all.getTotalElements(), "pages", all.getTotalPages());
    }

    @DeleteMapping("/submissions/batch")
    @Transactional
    public Map<String, Object> deleteSubmissionsBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的提交");
        int count = 0;
        for (Integer id : ids) { submissionRepository.deleteById(id); count++; }
        log(request, ActionType.DELETE, OperationTargetType.SUBMISSION, null, "批量删除提交: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    // --- Contest Management ---

    @GetMapping("/contests")
    public Map<String, Object> listContests(@RequestParam(defaultValue = "0") Integer page, @RequestParam(defaultValue = "20") Integer size) {
        var contestPage = contestRepository.findAllByOrderByStartTimeDesc(PageRequest.of(page, size));
        LocalDateTime now = LocalDateTime.now();
        for (Contest c : contestPage.getContent()) {
            if (c.getEndTime() != null && now.isAfter(c.getEndTime())) c.setStatus(ContestStatus.ENDED);
            else if (c.getStartTime() != null && now.isBefore(c.getStartTime())) c.setStatus(ContestStatus.UPCOMING);
            else c.setStatus(ContestStatus.RUNNING);
        }
        return Map.of("contests", contestPage.getContent(), "total", (int) contestPage.getTotalElements(), "pages", contestPage.getTotalPages());
    }

    @PostMapping("/contests")
    @CacheEvict(value = "contestList", allEntries = true)
    public Map<String, Object> createContest(@RequestBody Contest contest, HttpServletRequest request) {
        if (contest.getDuration() == null) contest.setDuration(120);
        if (contest.getStartTime() == null) contest.setStartTime(LocalDateTime.now());
        contest.setEndTime(contest.getStartTime().plusMinutes(contest.getDuration()));
        contestRepository.save(contest);
        log(request, ActionType.CREATE, OperationTargetType.CONTEST, contest.getId(), "创建竞赛: " + contest.getTitle());
        return ApiResponse.success();
    }

    @PutMapping("/contests/{id}")
    @CacheEvict(value = "contestList", allEntries = true)
    public Map<String, Object> updateContest(@PathVariable Integer id, @RequestBody Contest data, HttpServletRequest request) {
        Contest c = contestRepository.findById(id).orElse(null);
        if (c == null) return ApiResponse.error("竞赛不存在");
        if (data.getTitle() != null) c.setTitle(data.getTitle());
        if (data.getDescription() != null) c.setDescription(data.getDescription());
        if (data.getStartTime() != null) c.setStartTime(data.getStartTime());
        if (data.getDuration() != null) c.setDuration(data.getDuration());
        if (data.getFormat() != null) c.setFormat(data.getFormat());
        if (c.getDuration() != null && c.getStartTime() != null) {
            c.setEndTime(c.getStartTime().plusMinutes(c.getDuration()));
        }
        contestRepository.save(c);
        log(request, ActionType.UPDATE, OperationTargetType.CONTEST, id, "更新比赛");
        return ApiResponse.success();
    }

    @DeleteMapping("/contests/{id}")
    @CacheEvict(value = "contestList", allEntries = true)
    @Transactional
    public Map<String, Object> deleteContest(@PathVariable Integer id, HttpServletRequest request) {
        contestProblemRepository.deleteByContestId(id);
        contestRegistrationRepository.deleteByContestId(id);
        contestAnnouncementRepository.deleteByContestId(id);
        submissionRepository.deleteByContestId(id);
        contestRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.CONTEST, id, "删除比赛及关联数据");
        return ApiResponse.success();
    }

    @DeleteMapping("/contests/batch")
    @CacheEvict(value = "contestList", allEntries = true)
    @Transactional
    public Map<String, Object> deleteContestsBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的竞赛");
        int count = 0;
        for (Integer id : ids) {
            contestProblemRepository.deleteByContestId(id);
            contestRegistrationRepository.deleteByContestId(id);
            contestAnnouncementRepository.deleteByContestId(id);
            submissionRepository.deleteByContestId(id);
            contestRepository.deleteById(id);
            count++;
        }
        log(request, ActionType.DELETE, OperationTargetType.CONTEST, null, "批量删除竞赛: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    @GetMapping("/contests/{id}/problems")
    public List<Map<String, Object>> contestProblems(@PathVariable Integer id) {
        List<ContestProblem> cps = contestProblemRepository.findByContestIdOrderBySortOrder(id);
        List<Map<String, Object>> result = new ArrayList<>();
        for (ContestProblem cp : cps) {
            Problem p = problemRepository.findById(cp.getProblemId()).orElse(null);
            if (p == null) continue;
            Map<String, Object> item = new HashMap<>();
            item.put("id", cp.getId());
            item.put("problemId", p.getId());
            item.put("title", p.getTitle());
            item.put("alias", cp.getAlias());
            item.put("sortOrder", cp.getSortOrder());
            result.add(item);
        }
        return result;
    }

    @PostMapping("/contests/{id}/problems")
    public Map<String, Object> addContestProblem(@PathVariable Integer id, @RequestBody Map<String, Object> data) {
        Integer problemId = Integer.valueOf(data.get("problemId").toString());
        String alias = (String) data.getOrDefault("alias", "A");
        int sortOrder = Integer.valueOf(data.getOrDefault("sortOrder", 0).toString());
        ContestProblem cp = new ContestProblem();
        cp.setContestId(id); cp.setProblemId(problemId); cp.setAlias(alias); cp.setSortOrder(sortOrder);
        contestProblemRepository.save(cp);
        return ApiResponse.success();
    }

    @DeleteMapping("/contests/{id}/problems/{cpId}")
    public Map<String, Object> removeContestProblem(@PathVariable Integer id, @PathVariable Integer cpId) {
        contestProblemRepository.deleteById(cpId);
        return ApiResponse.success();
    }

    // --- Contest Announcements ---

    @GetMapping("/contests/{id}/announcements")
    public List<ContestAnnouncement> contestAnnouncements(@PathVariable Integer id) {
        return contestAnnouncementRepository.findByContestIdOrderByCreateTimeDesc(id);
    }

    @PostMapping("/contests/{id}/announcements")
    public Map<String, Object> createContestAnnouncement(@PathVariable Integer id, @RequestBody ContestAnnouncement a, HttpServletRequest request) {
        a.setContestId(id);
        contestAnnouncementRepository.save(a);
        log(request, ActionType.CREATE, OperationTargetType.ANNOUNCEMENT, a.getId(), "发布比赛公告，比赛ID: " + id);
        return ApiResponse.success();
    }

    @PutMapping("/contests/{id}/announcements/{aid}")
    public Map<String, Object> updateContestAnnouncement(@PathVariable Integer id, @PathVariable Integer aid, @RequestBody ContestAnnouncement data, HttpServletRequest request) {
        ContestAnnouncement a = contestAnnouncementRepository.findById(aid).orElse(null);
        if (a == null) return ApiResponse.error("公告不存在");
        if (data.getTitle() != null) a.setTitle(data.getTitle());
        if (data.getContent() != null) a.setContent(data.getContent());
        log(request, ActionType.UPDATE, OperationTargetType.ANNOUNCEMENT, aid, "编辑比赛公告");
        contestAnnouncementRepository.save(a);
        return ApiResponse.success();
    }

    @DeleteMapping("/contests/{id}/announcements/{aid}")
    public Map<String, Object> deleteContestAnnouncement(@PathVariable Integer id, @PathVariable Integer aid, HttpServletRequest request) {
        log(request, ActionType.DELETE, OperationTargetType.ANNOUNCEMENT, aid, "删除比赛公告");
        contestAnnouncementRepository.deleteById(aid);
        return ApiResponse.success();
    }

    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userRepository.count());
        stats.put("totalProblems", problemRepository.count());
        stats.put("totalSubmissions", submissionRepository.count());
        stats.put("acceptedCount", submissionRepository.countByStatus(SubmissionStatus.AC));
        stats.put("pendingCount", submissionRepository.countByStatus(SubmissionStatus.PENDING));
        return stats;
    }

    // --- TestCase Management ---

    @GetMapping("/problems/{id}/testcases")
    public List<TestCase> listTestCases(@PathVariable Integer id) {
        return testCaseRepository.findByProblemIdOrderBySortOrder(id);
    }

    @PostMapping("/problems/{id}/testcases")
    public Map<String, Object> addTestCase(@PathVariable Integer id, @RequestBody TestCase tc, HttpServletRequest request) {
        tc.setProblemId(id);
        if (tc.getSortOrder() == null) tc.setSortOrder(0);
        if (tc.getIsShow() == null) tc.setIsShow(true);
        if (tc.getJudgeMode() == null) tc.setJudgeMode(JudgeMode.STANDARD);
        testCaseRepository.save(tc);
        log(request, ActionType.CREATE, OperationTargetType.TESTCASE, tc.getId() != null ? tc.getId() : null, "添加测试用例，题目ID: " + id);
        return ApiResponse.success();
    }

    @PutMapping("/testcases/{id}")
    public Map<String, Object> updateTestCase(@PathVariable Integer id, @RequestBody TestCase data, HttpServletRequest request) {
        TestCase tc = testCaseRepository.findById(id).orElse(null);
        if (tc == null) return ApiResponse.error("用例不存在");
        if (data.getInputData() != null) tc.setInputData(data.getInputData());
        if (data.getOutputData() != null) tc.setOutputData(data.getOutputData());
        if (data.getSortOrder() != null) tc.setSortOrder(data.getSortOrder());
        if (data.getIsShow() != null) tc.setIsShow(data.getIsShow());
        if (data.getJudgeMode() != null) tc.setJudgeMode(data.getJudgeMode());
        if (data.getSpjCode() != null) tc.setSpjCode(data.getSpjCode());
        testCaseRepository.save(tc);
        log(request, ActionType.UPDATE, OperationTargetType.TESTCASE, id, "修改测试用例");
        return ApiResponse.success();
    }

    @DeleteMapping("/testcases/{id}")
    public Map<String, Object> deleteTestCase(@PathVariable Integer id, HttpServletRequest request) {
        testCaseRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.TESTCASE, id, "删除测试用例");
        return ApiResponse.success();
    }

    @PostMapping("/problems/{id}/testcases/batch")
    @Transactional
    public Map<String, Object> batchSaveTestCases(@PathVariable Integer id, @RequestBody List<Map<String, Object>> cases, HttpServletRequest request) {
        testCaseRepository.deleteByProblemId(id);
        int order = 0;
        for (Map<String, Object> c : cases) {
            TestCase tc = new TestCase();
            tc.setProblemId(id);
            tc.setInputData((String) c.get("inputData"));
            tc.setOutputData((String) c.get("outputData"));
            tc.setSortOrder(c.get("sortOrder") != null ? Integer.valueOf(c.get("sortOrder").toString()) : order);
            tc.setIsShow(c.get("isShow") instanceof Boolean ? (Boolean) c.get("isShow") : true);
            // SPJ 支持
            if (c.containsKey("judgeMode") && c.get("judgeMode") != null) {
                try {
                    tc.setJudgeMode(JudgeMode.fromDbValue(c.get("judgeMode").toString()));
                } catch (IllegalArgumentException e) {
                    tc.setJudgeMode(JudgeMode.STANDARD);
                }
            }
            if (c.containsKey("spjCode") && c.get("spjCode") != null) {
                tc.setSpjCode((String) c.get("spjCode"));
            }
            testCaseRepository.save(tc);
            order++;
        }
        return ApiResponse.success();
    }

    // --- Problem Import/Export ---

    @PostMapping("/problems/export")
    public List<Map<String, Object>> exportProblems(@RequestBody List<Integer> ids) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Integer id : ids) {
            Problem p = problemRepository.findById(id).orElse(null);
            if (p == null) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("title", p.getTitle());
            item.put("description", p.getDescription());
            item.put("inputDesc", p.getInputDesc());
            item.put("outputDesc", p.getOutputDesc());
            item.put("timeLimit", p.getTimeLimit());
            item.put("memoryLimit", p.getMemoryLimit());
            item.put("difficulty", p.getDifficulty() != null ? p.getDifficulty().name() : null);
            item.put("tags", p.getTags());
            item.put("constraints", p.getConstraints());
            List<TestCase> testCases = testCaseRepository.findByProblemIdOrderBySortOrder(id);
            List<Map<String, Object>> tcList = new ArrayList<>();
            for (TestCase tc : testCases) {
                Map<String, Object> tcMap = new LinkedHashMap<>();
                tcMap.put("inputData", tc.getInputData());
                tcMap.put("outputData", tc.getOutputData());
                tcMap.put("isShow", tc.getIsShow());
                tcMap.put("sortOrder", tc.getSortOrder());
                tcList.add(tcMap);
            }
            item.put("testCases", tcList);
            result.add(item);
        }
        return result;
    }

    @PostMapping("/problems/import")
    @Transactional
    public Map<String, Object> importProblems(@RequestParam("file") MultipartFile file,
                                               HttpServletRequest request) {
        ObjectMapper mapper = new ObjectMapper();
        List<Map<String, Object>> problems;
        try {
            problems = mapper.readValue(file.getInputStream(),
                new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return ApiResponse.error("JSON解析失败: " + e.getMessage());
        }
        int created = 0;
        List<String> skipped = new ArrayList<>();
        String adminAccount = (String) request.getAttribute("admin_account");
        User adminUser = adminAccount != null ? userRepository.findByAccount(adminAccount) : null;
        int defaultUserId = adminUser != null ? adminUser.getId() : 1;
        for (Map<String, Object> item : problems) {
            String title = item.get("title") != null ? item.get("title").toString().trim() : "";
            if (title.isEmpty()) {
                skipped.add("(空标题)");
                continue;
            }
            // 防重复：跳过已存在标题的题目
            boolean exists = problemRepository.findAll().stream()
                .anyMatch(p -> p.getTitle().equals(title));
            if (exists) {
                skipped.add(title);
                continue;
            }
            Problem p = new Problem();
            p.setTitle(title);
            p.setDescription(item.get("description") != null ? item.get("description").toString() : "");
            p.setDescriptionZh(item.get("descriptionZh") != null ? item.get("descriptionZh").toString() : null);
            p.setInputDesc(item.get("inputDesc") != null ? item.get("inputDesc").toString() : "");
            p.setInputDescZh(item.get("inputDescZh") != null ? item.get("inputDescZh").toString() : null);
            p.setOutputDesc(item.get("outputDesc") != null ? item.get("outputDesc").toString() : "");
            p.setOutputDescZh(item.get("outputDescZh") != null ? item.get("outputDescZh").toString() : null);
            p.setTimeLimit(item.get("timeLimit") != null ? Integer.valueOf(item.get("timeLimit").toString()) : 1000);
            p.setMemoryLimit(item.get("memoryLimit") != null ? Integer.valueOf(item.get("memoryLimit").toString()) : 262144);
            p.setTags(item.get("tags") != null ? item.get("tags").toString() : null);
            p.setConstraints(item.get("constraints") != null ? item.get("constraints").toString() : null);
            p.setConstraintsZh(item.get("constraintsZh") != null ? item.get("constraintsZh").toString() : null);
            if (item.get("defaultLang") != null) p.setDefaultLang(item.get("defaultLang").toString());
            if (item.get("difficulty") != null) {
                try { p.setDifficulty(Difficulty.valueOf(item.get("difficulty").toString())); }
                catch (IllegalArgumentException ignored) { p.setDifficulty(Difficulty.EASY); }
            } else {
                p.setDifficulty(Difficulty.EASY);
            }
            p.setUserId(defaultUserId);
            problemRepository.save(p);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> tcList = (List<Map<String, Object>>) item.get("testCases");
            if (tcList != null) {
                int order = 0;
                for (Map<String, Object> tcMap : tcList) {
                    TestCase tc = new TestCase();
                    tc.setProblemId(p.getId());
                    tc.setInputData(tcMap.get("inputData") != null ? tcMap.get("inputData").toString() : "");
                    tc.setOutputData(tcMap.get("outputData") != null ? tcMap.get("outputData").toString() : "");
                    tc.setIsShow(tcMap.get("isShow") instanceof Boolean ? (Boolean) tcMap.get("isShow") : true);
                    tc.setSortOrder(tcMap.get("sortOrder") != null ? Integer.valueOf(tcMap.get("sortOrder").toString()) : order);
                    testCaseRepository.save(tc);
                    order++;
                }
            }
            created++;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("ok", true);
        result.put("created", created);
        result.put("skipped", skipped.size());
        result.put("skippedTitles", skipped);
        log(request, ActionType.CREATE, OperationTargetType.PROBLEM, null,
            "导入题目: 创建" + created + "个, 跳过" + skipped.size() + "个");
        return result;
    }

    // --- Problem Version Management ---

    /** GET /admin/problems/{id}/versions — 获取版本列表 */
    @GetMapping("/problems/{id}/versions")
    public List<Map<String, Object>> listProblemVersions(@PathVariable Integer id,
                                              @RequestParam(defaultValue = "5") Integer limit) {
        return problemService.getVersions(id, limit).stream().map(v -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", v.getId()); m.put("version", v.getVersion());
            m.put("title", v.getTitle()); m.put("createTime", v.getCreateTime());
            return m;
        }).collect(Collectors.toList());
    }

    /** GET /admin/problems/{id}/versions/{versionId} — 获取指定版本内容 */
    @GetMapping("/problems/{id}/versions/{versionId}")
    public Map<String, Object> getProblemVersion(@PathVariable Integer id,
                                                  @PathVariable Integer versionId) {
        com.oj.ojcopilot.pojo.ProblemVersion v = problemService.getVersion(versionId, id);
        if (v == null) return Map.of("error", "版本不存在");
        Map<String, Object> m = new HashMap<>();
        m.put("id", v.getId()); m.put("version", v.getVersion());
        m.put("title", v.getTitle()); m.put("description", v.getDescription());
        m.put("inputDesc", v.getInputDesc()); m.put("outputDesc", v.getOutputDesc());
        m.put("timeLimit", v.getTimeLimit()); m.put("memoryLimit", v.getMemoryLimit());
        m.put("difficulty", v.getDifficulty() != null ? v.getDifficulty().name() : null);
        m.put("tags", v.getTags()); m.put("constraints", v.getConstraints());
        m.put("createTime", v.getCreateTime());
        return m;
    }

    /** POST /admin/problems/{id}/versions/{versionId}/restore — 恢复指定版本 */
    @PostMapping("/problems/{id}/versions/{versionId}/restore")
    public Map<String, Object> restoreProblemVersion(@PathVariable Integer id,
                                                      @PathVariable Integer versionId,
                                                      HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Problem restored = problemService.restoreVersion(versionId, id);
        if (restored == null) return Map.of("ok", false, "msg", "版本不存在");
        problemService.createVersion(restored);
        log(request, ActionType.UPDATE, OperationTargetType.PROBLEM, id,
            "恢复题目到版本 v" + versionId);
        return Map.of("ok", true);
    }

    // --- Rejudge ---

    @Autowired private org.springframework.amqp.rabbit.core.RabbitTemplate rabbitTemplate;
    @Autowired private RabbitAdmin rabbitAdmin;

    @PostMapping("/submissions/{id}/rejudge")
    @Transactional
    public Map<String, Object> rejudge(@PathVariable Integer id, HttpServletRequest request) {
        Submission sub = submissionRepository.findById(id).orElse(null);
        if (sub == null) return ApiResponse.error("提交不存在");
        sub.setStatus(SubmissionStatus.PENDING);
        sub.setTestCaseResult(null);
        sub.setErrorInfo(null);
        submissionRepository.save(sub);
        rabbitTemplate.convertAndSend("judge_queue", String.valueOf(sub.getId()));
        log(request, ActionType.UPDATE, OperationTargetType.SUBMISSION, id, "重新评测提交 #" + id);
        return ApiResponse.success();
    }

    /**
     * 批量重判某题所有提交，最多1000条，超限分批
     */
    @PostMapping("/problems/{id}/rejudge-all")
    @Transactional
    public Map<String, Object> rejudgeAll(@PathVariable Integer id,
                                          @RequestParam(defaultValue = "0") Integer offset,
                                          @RequestParam(defaultValue = "1000") Integer limit,
                                          HttpServletRequest request) {
        if (limit > 1000) limit = 1000; // 单次最多1000条
        List<Submission> all = submissionRepository.findByProblemIdOrderBySubmitTimeDesc(id);
        int total = all.size();
        int from = offset;
        int to = Math.min(from + limit, total);
        if (from >= total) {
            return Map.of("ok", true, "total", total, "processed", 0, "remaining", 0);
        }
        List<Submission> batch = all.subList(from, to);
        int count = 0;
        for (Submission sub : batch) {
            sub.setStatus(SubmissionStatus.PENDING);
            sub.setTestCaseResult(null);
            sub.setErrorInfo(null);
            submissionRepository.save(sub);
            rabbitTemplate.convertAndSend("judge_queue", String.valueOf(sub.getId()));
            count++;
        }
        int remaining = total - to;
        log(request, ActionType.UPDATE, OperationTargetType.PROBLEM, id,
            "批量重判题目 #" + id + " 的提交，已处理 " + count + " 条" +
            (remaining > 0 ? "，剩余 " + remaining + " 条" : "，全部完成"));
        return Map.of("ok", true, "total", total, "processed", count, "remaining", remaining,
                      "nextOffset", remaining > 0 ? to : -1);
    }

    // --- Trend Data ---

    @GetMapping("/trend")
    public List<Map<String, Object>> trend() {
        List<Object[]> rows = submissionRepository.countDailyAll();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] row : rows) {
            Map<String, Object> entry = new HashMap<>();
            entry.put("date", row[0].toString());
            entry.put("count", ((Number) row[1]).intValue());
            result.add(entry);
        }
        return result;
    }

    // --- Notice Management ---

    @Autowired private AnnouncementRepository announcementRepository;
    @Autowired private SysConfigRepository sysConfigRepository;

    @GetMapping("/notices")
    public Map<String, Object> listNotices(@RequestParam(defaultValue = "0") Integer page, @RequestParam(defaultValue = "20") Integer size) {
        List<Announcement> all = announcementRepository.findAll();
        int total = all.size();
        int from = page * size;
        int to = Math.min(from + size, total);
        return Map.of("notices", from < total ? all.subList(from, to) : List.of(), "total", total, "pages", (total + size - 1) / size);
    }

    @PostMapping("/notices")
    @CacheEvict(value = "announcement", allEntries = true)
    public Map<String, Object> createNotice(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        Announcement a = new Announcement();
        a.setTitle(body.get("title") != null ? body.get("title").toString() : "");
        a.setContent(body.get("content") != null ? body.get("content").toString() : "");
        a.setType(body.get("type") != null ? body.get("type").toString() : "info");
        // F80: 支持定时发布
        if (body.get("scheduledPublishTime") != null) {
            try {
                a.setScheduledPublishTime(LocalDateTime.parse(body.get("scheduledPublishTime").toString()));
                // 如果定时时间在未来，设为SCHEDULED状态
                if (a.getScheduledPublishTime().isAfter(LocalDateTime.now())) {
                    a.setStatus("SCHEDULED");
                }
            } catch (Exception ignored) {}
        }
        announcementRepository.save(a);
        log(request, ActionType.CREATE, OperationTargetType.NOTICE, a.getId(), "创建公告: " + a.getTitle());
        return ApiResponse.success();
    }

    @PutMapping("/notices/{id}")
    @CacheEvict(value = "announcement", allEntries = true)
    public Map<String, Object> updateNotice(@PathVariable Integer id, @RequestBody Map<String, Object> data, HttpServletRequest request) {
        Announcement a = announcementRepository.findById(id).orElse(null);
        if (a == null) return ApiResponse.error("公告不存在");
        if (data.get("title") != null) a.setTitle(data.get("title").toString());
        if (data.get("content") != null) a.setContent(data.get("content").toString());
        if (data.get("type") != null) a.setType(data.get("type").toString());
        // F80: 支持定时发布更新
        if (data.get("scheduledPublishTime") != null) {
            try {
                String sptStr = data.get("scheduledPublishTime").toString();
                if (sptStr.isEmpty()) {
                    a.setScheduledPublishTime(null);
                    if ("SCHEDULED".equals(a.getStatus())) a.setStatus("PUBLISHED");
                } else {
                    a.setScheduledPublishTime(LocalDateTime.parse(sptStr));
                    if (a.getScheduledPublishTime().isAfter(LocalDateTime.now())) {
                        a.setStatus("SCHEDULED");
                    } else {
                        a.setStatus("PUBLISHED");
                    }
                }
            } catch (Exception ignored) {}
        }
        if (data.get("status") != null) a.setStatus(data.get("status").toString());
        announcementRepository.save(a);
        log(request, ActionType.UPDATE, OperationTargetType.NOTICE, id, "编辑公告: " + a.getTitle());
        return ApiResponse.success();
    }

    @DeleteMapping("/notices/{id}")
    @CacheEvict(value = "announcement", allEntries = true)
    public Map<String, Object> deleteNotice(@PathVariable Integer id, HttpServletRequest request) {
        Announcement a_notice = announcementRepository.findById(id).orElse(null);
        String title = a_notice != null ? a_notice.getTitle() : "未知";
        announcementRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.NOTICE, id, "删除公告: " + title);
        return ApiResponse.success();
    }

    @DeleteMapping("/notices/batch")
    @CacheEvict(value = "announcement", allEntries = true)
    @Transactional
    public Map<String, Object> deleteNoticesBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的公告");
        int count = ids.size();
        announcementRepository.deleteAllById(ids);
        log(request, ActionType.DELETE, OperationTargetType.NOTICE, null, "批量删除公告: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    // --- Post Management ---

    @Autowired private PostRepository postRepository;
    @Autowired private CommentRepository commentRepository;

    @GetMapping("/posts")
    public Map<String, Object> listPosts(@RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") Integer page, @RequestParam(defaultValue = "20") Integer size) {
        var pageable = org.springframework.data.domain.PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createTime"));
        var p = (keyword != null && !keyword.isBlank())
            ? postRepository.searchByKeyword(keyword, pageable)
            : postRepository.findAllByOrderByCreateTimeDesc(pageable);
        return Map.of("posts", p.getContent(), "total", p.getTotalElements(), "pages", p.getTotalPages());
    }

    @DeleteMapping("/posts/{id}")
    public Map<String, Object> deletePost(@PathVariable Integer id, HttpServletRequest request) {
        Post p = postRepository.findById(id).orElse(null);
        String title = p != null ? (p.getTitle() != null ? p.getTitle() : "无标题") : "未知";
        commentRepository.deleteByPostId(id); // 级联删除评论
        postRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.POST, id, "删除帖子: " + title);
        return ApiResponse.success();
    }

    // --- Comment Management ---

    @GetMapping("/comments")
    public Map<String, Object> listComments(@RequestParam(defaultValue = "") String keyword,
                                            @RequestParam(defaultValue = "0") Integer page,
                                            @RequestParam(defaultValue = "20") Integer size) {
        // H-RES-2: 分页查询，不再全表加载。每种评论取 page*size+size 条后合并排序截断
        var pageable = org.springframework.data.domain.PageRequest.of(0, (page + 1) * size,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createTime"));
        boolean noKeyword = keyword.isEmpty();
        List<Comment> discComments = noKeyword
            ? commentRepository.findAllByOrderByCreateTimeDesc(pageable).getContent()
            : commentRepository.findByContentContaining(keyword, pageable).getContent();
        List<ArticleComment> artComments = noKeyword
            ? articleCommentRepository.findAllByOrderByCreateTimeDesc(pageable).getContent()
            : articleCommentRepository.findByContentContaining(keyword, pageable).getContent();

        List<Map<String, Object>> all = new java.util.ArrayList<>();
        for (Comment c : discComments) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId()); m.put("content", c.getContent()); m.put("createTime", c.getCreateTime());
            m.put("userId", c.getUserId()); m.put("type", "讨论"); m.put("postId", c.getPostId());
            User u = userRepository.findById(c.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户"+c.getUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            all.add(m);
        }
        for (ArticleComment c : artComments) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId()); m.put("content", c.getContent()); m.put("createTime", c.getCreateTime());
            m.put("userId", c.getUserId()); m.put("type", "文章"); m.put("articleId", c.getArticleId());
            User u = userRepository.findById(c.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户"+c.getUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            all.add(m);
        }
        all.sort((a, b) -> ((java.time.LocalDateTime) b.get("createTime")).compareTo((java.time.LocalDateTime) a.get("createTime")));
        int from = page * size;
        int to = Math.min(from + size, all.size());
        return Map.of("comments", from < all.size() ? all.subList(from, to) : List.of(), "total", all.size());
    }

    @DeleteMapping("/comments/{id}")
    public Map<String, Object> deleteComment(@PathVariable Integer id, @RequestParam String type, HttpServletRequest request) {
        if ("讨论".equals(type)) {
            commentRepository.deleteById(id);
        } else {
            articleCommentRepository.deleteById(id);
        }
        log(request, ActionType.DELETE, OperationTargetType.COMMENT, id, "删除" + type + "评论");
        return Map.of("ok", true);
    }

    @DeleteMapping("/comments/batch")
    @Transactional
    public Map<String, Object> deleteCommentsBatch(@RequestBody List<Map<String, Object>> items, HttpServletRequest request) {
        int count = 0;
        for (Map<String, Object> item : items) {
            Integer id = Integer.valueOf(item.get("id").toString());
            String type = item.get("type") != null ? item.get("type").toString() : "";
            if ("讨论".equals(type)) { commentRepository.deleteById(id); }
            else { articleCommentRepository.deleteById(id); }
            count++;
        }
        log(request, ActionType.DELETE, OperationTargetType.COMMENT, null, "批量删除" + count + "条评论");
        return Map.of("ok", true, "count", count);
    }

    @DeleteMapping("/posts/batch")
    @Transactional
    public Map<String, Object> deletePostsBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的帖子");
        int count = 0;
        for (Integer id : ids) { commentRepository.deleteByPostId(id); postRepository.deleteById(id); count++; }
        log(request, ActionType.DELETE, OperationTargetType.POST, null, "批量删除帖子: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    @PutMapping("/posts/{id}")
    public Map<String, Object> updatePost(@PathVariable Integer id, @RequestBody Post body, HttpServletRequest request) {
        Post p = postRepository.findById(id).orElse(null);
        if (p == null) return Map.of("ok", false, "msg", "帖子不存在");
        if (body.getTitle() != null) p.setTitle(body.getTitle());
        if (body.getContent() != null) p.setContent(body.getContent());
        if (body.getType() != null) p.setType(body.getType());
        postRepository.save(p);
        log(request, ActionType.UPDATE, OperationTargetType.POST, id, "编辑帖子: " + p.getTitle());
        return ApiResponse.success();
    }

    // --- Report Management ---

    @GetMapping("/reports")
    public Map<String, Object> listReports(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        ReportStatus statusEnum = null;
        if (status != null && !status.isEmpty()) {
            try { statusEnum = ReportStatus.valueOf(status); } catch (IllegalArgumentException ignored) {}
        }
        Map<String, Object> result = new HashMap<>();
        var pageable = PageRequest.of(page - 1, size);
        var reportPage = (statusEnum != null)
                ? reportRepository.findByStatusOrderByCreateTimeDesc(statusEnum, pageable)
                : reportRepository.findAllByOrderByCreateTimeDesc(pageable);

        List<Map<String, Object>> enriched = reportPage.getContent().stream().map(r -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("reporterUserId", r.getReporterUserId());
            m.put("targetType", r.getTargetType());
            m.put("targetId", r.getTargetId());
            m.put("reason", r.getReason());
            m.put("status", r.getStatus());
            m.put("createTime", r.getCreateTime());
            User reporter = userRepository.findById(r.getReporterUserId()).orElse(null);
            m.put("reporterUsername", reporter != null ? reporter.getAccount() : ("用户" + r.getReporterUserId()));
            return m;
        }).collect(Collectors.toList());

        result.put("reports", enriched);
        result.put("total", reportPage.getTotalElements());
        result.put("pages", reportPage.getTotalPages());
        return result;
    }

    @PutMapping("/reports/{id}")
    public Map<String, Object> updateReport(@PathVariable Integer id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        Report report = reportRepository.findById(id).orElse(null);
        if (report == null) return Map.of("ok", false, "msg", "举报不存在");
        if (body.containsKey("status")) {
            try {
                report.setStatus(ReportStatus.valueOf((String) body.get("status")));
            } catch (IllegalArgumentException ignored) {}
        }
        reportRepository.save(report);
        // 通知举报者处理结果
        try {
            Message notice = new Message();
            notice.setSenderUserId(-2); // SYSTEM
            notice.setRecipientUserId(report.getReporterUserId());
            notice.setType(MessageType.SYSTEM_ANNOUNCE);
            String statusText = report.getStatus() == ReportStatus.RESOLVED ? "已处理" : "已驳回";
            notice.setContent("您的举报(" + report.getTargetType() + "#" + report.getTargetId() + ")已被管理员" + statusText);
            notice.setIsRead(false);
            messageRepository.save(notice);
            try { wsPushService.pushNotification(notice.getRecipientUserId(), "REPORT_RESOLVED", java.util.Map.of("reportId", id, "status", report.getStatus().name())); } catch (Exception ignored) {}
        } catch (Exception e) { logger.warn("发送举报处理通知失败: {}", e.getMessage()); }
        log(request, ActionType.UPDATE, OperationTargetType.REPORT, id, "更新举报状态: " + report.getStatus());
        return Map.of("ok", true);
    }

    @DeleteMapping("/reports/batch")
    @Transactional
    public Map<String, Object> deleteReportsBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的举报");
        int count = ids.size();
        reportRepository.deleteAllById(ids);
        log(request, ActionType.DELETE, OperationTargetType.REPORT, null, "批量删除举报: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    // --- System Settings ---

    @GetMapping("/settings")
    @Cacheable("sysSettings")
    public Map<String, String> getSettings() {
        Map<String, String> settings = new HashMap<>();
        settings.put("siteName", "OJ");
        settings.put("defaultTimeLimit", "1000");
        settings.put("defaultMemoryLimit", "262144");
        settings.put("allowRegister", "true");
        settings.put("announcement", "欢迎使用 OJ 在线判题系统！");
        settings.put("maintenanceMode", String.valueOf(com.oj.ojcopilot.config.MaintenanceFilter.MAINTENANCE_MODE.get()));
        // F81: 特性开关
        settings.put("articleReviewRequired", "false");
        settings.put("bannedWords", "");
        // Override with DB values
        List<SysConfig> configs = sysConfigRepository.findAll();
        for (SysConfig c : configs) {
            settings.put(c.getConfigKey(), c.getConfigValue() != null ? c.getConfigValue() : "");
        }
        return settings;
    }

    @PutMapping("/settings")
    @CacheEvict(value = "sysSettings", allEntries = true)
    public Map<String, Object> updateSettings(@RequestBody Map<String, String> data, HttpServletRequest request) {
        for (Map.Entry<String, String> e : data.entrySet()) {
            SysConfig config = sysConfigRepository.findByConfigKey(e.getKey()).orElse(null);
            if (config == null) {
                config = new SysConfig();
                config.setConfigKey(e.getKey());
            }
            config.setConfigValue(e.getValue());
            sysConfigRepository.save(config);
            // F79: 维护模式开关即时生效
            if ("maintenanceMode".equals(e.getKey())) {
                com.oj.ojcopilot.config.MaintenanceFilter.MAINTENANCE_MODE.set("true".equals(e.getValue()));
                logger.info("维护模式已{}", "true".equals(e.getValue()) ? "开启" : "关闭");
            }
        }
        contentFilterService.clearCache();
        log(request, ActionType.UPDATE, OperationTargetType.SETTING, null, "更新系统设置");
        return ApiResponse.success();
    }

    // --- Operation Logs ---

    @GetMapping("/logs")
    public Map<String, Object> getLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String adminAccount,
            @RequestParam(required = false) String targetType,
            @RequestParam(required = false) String userAccount) {
        OperationTargetType tt = (targetType != null && !targetType.isBlank())
                ? OperationTargetType.valueOf(targetType) : null;
        var logPage = logService.findAll(page, size, adminAccount, tt, userAccount);
        Map<String, Object> result = new HashMap<>();
        result.put("content", logPage.getContent());
        result.put("totalElements", logPage.getTotalElements());
        result.put("totalPages", logPage.getTotalPages());
        result.put("number", logPage.getNumber());
        return result;
    }

    @GetMapping("/monitor")
    @Cacheable("adminMonitor")
    public Map<String, Object> getMonitor() {
        Map<String, Object> data = new HashMap<>();
        LocalDateTime todayStart = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        data.put("totalUsers", userRepository.count());
        data.put("totalProblems", problemRepository.count());
        data.put("totalSubmissions", submissionRepository.count());
        data.put("acceptedCount", submissionRepository.countByStatus(SubmissionStatus.AC));
        data.put("pendingCount", submissionRepository.countByStatus(SubmissionStatus.PENDING));
        data.put("totalPosts", postRepository.count());
        data.put("todayUsers", userRepository.countByCreateTimeAfter(todayStart));
        data.put("todayProblems", problemRepository.countByCreateTimeAfter(todayStart));
        data.put("todaySubmissions", submissionRepository.countBySubmitTimeAfter(todayStart));
        data.put("todayPosts", postRepository.countByCreateTimeAfter(todayStart));
        // 访客统计：独立访客（按IP去重）
        data.put("totalVisitors", logRepository.countDistinctIpByAction(ActionType.PAGE_VIEW));
        data.put("todayVisitors", logRepository.countDistinctIpByActionAndCreateTimeAfter(ActionType.PAGE_VIEW, todayStart));
        data.put("serverTime", LocalDateTime.now().toString());
        // F78: JVM 资源用量监控
        Runtime runtime = Runtime.getRuntime();
        long heapMax = runtime.maxMemory();
        long heapTotal = runtime.totalMemory();
        long heapFree = runtime.freeMemory();
        long heapUsed = heapTotal - heapFree;
        data.put("heapUsed", heapUsed);
        data.put("heapMax", heapMax);
        data.put("heapTotal", heapTotal);
        data.put("heapFree", heapFree);
        data.put("cpuCores", runtime.availableProcessors());
        // RabbitMQ 队列监控
        try {
            Properties queueProps = rabbitAdmin.getQueueProperties("judge_queue");
            if (queueProps != null) {
                Object msgCount = queueProps.get("QUEUE_MESSAGE_COUNT");
                Object consumerCount = queueProps.get("QUEUE_CONSUMER_COUNT");
                data.put("queueMessageCount", msgCount != null ? Integer.valueOf(msgCount.toString()) : 0);
                data.put("queueConsumerCount", consumerCount != null ? Integer.valueOf(consumerCount.toString()) : 0);
            } else {
                data.put("queueMessageCount", 0);
                data.put("queueConsumerCount", 0);
            }
        } catch (Exception e) {
            logger.warn("获取RabbitMQ队列信息失败: {}", e.getMessage());
            data.put("queueMessageCount", 0);
            data.put("queueConsumerCount", 0);
        }
        return data;
    }

    // --- CSV 导出 ---

    /**
     * CSV字段转义：包含逗号、双引号、换行时用双引号包裹，内部双引号转义为两个双引号
     */
    private String csvEscape(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /**
     * F76: 导出用户列表CSV（含BOM头兼容Excel）
     */
    @GetMapping("/export/users")
    public ResponseEntity<byte[]> exportUsers() {
        List<User> users = userRepository.findAll();
        StringBuilder sb = new StringBuilder();
        sb.append('﻿'); // BOM for Excel UTF-8 compatibility
        sb.append("ID,账号,邮箱,手机号,性别,国籍,生日,团队,权限,是否禁用,注册时间,最后活跃\n");
        for (User u : users) {
            sb.append(u.getId()).append(",");
            sb.append(csvEscape(u.getAccount())).append(",");
            sb.append(csvEscape(u.getEmail())).append(",");
            sb.append(csvEscape(u.getPhone())).append(",");
            sb.append(csvEscape(u.getGender())).append(",");
            sb.append(csvEscape(u.getNationality())).append(",");
            sb.append(u.getBirthday() != null ? u.getBirthday().toString() : "").append(",");
            sb.append(csvEscape(u.getTeamGroup())).append(",");
            sb.append(u.getProblemPermission()).append(",");
            sb.append(Boolean.TRUE.equals(u.getBanned()) ? "是" : "否").append(",");
            sb.append(u.getCreateTime() != null ? u.getCreateTime().toString() : "").append(",");
            sb.append(u.getLastActive() != null ? u.getLastActive().toString() : "").append("\n");
        }
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"users.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(bytes);
    }

    /**
     * F76: 导出提交列表CSV（含BOM头兼容Excel），支持按题目/用户/状态筛选
     */
    @GetMapping("/export/submissions")
    public ResponseEntity<byte[]> exportSubmissions(
            @RequestParam(required = false) Integer problemId,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String status) {
        List<Submission> all = submissionRepository.findAllByOrderBySubmitTimeDesc();
        SubmissionStatus statusEnum = null;
        if (status != null && !status.isBlank()) {
            try { statusEnum = SubmissionStatus.valueOf(status); } catch (IllegalArgumentException ignored) {}
        }
        final SubmissionStatus finalStatus = statusEnum;
        List<Submission> filtered = all.stream()
                .filter(s -> problemId == null || problemId.equals(s.getProblemId()))
                .filter(s -> userId == null || userId.equals(s.getUserId()))
                .filter(s -> finalStatus == null || finalStatus.equals(s.getStatus()))
                .collect(Collectors.toList());
        StringBuilder sb = new StringBuilder();
        sb.append('﻿'); // BOM for Excel
        sb.append("ID,题目ID,用户ID,语言,状态,通过用例,总用例,耗时ms,内存KB,提交时间,练习模式\n");
        for (Submission s : filtered) {
            sb.append(s.getId()).append(",");
            sb.append(s.getProblemId()).append(",");
            sb.append(s.getUserId()).append(",");
            sb.append(s.getLanguage() != null ? s.getLanguage().name() : "").append(",");
            sb.append(s.getStatus() != null ? s.getStatus().name() : "").append(",");
            sb.append(s.getJudgedCases() != null ? s.getJudgedCases() : 0).append(",");
            sb.append(s.getTotalCases() != null ? s.getTotalCases() : 0).append(",");
            sb.append(s.getTotalTime() != null ? s.getTotalTime() : 0).append(",");
            sb.append(s.getUsedMemory() != null ? s.getUsedMemory() : 0).append(",");
            sb.append(s.getSubmitTime() != null ? s.getSubmitTime().toString() : "").append(",");
            sb.append(s.isPractice() ? "是" : "否").append("\n");
        }
        byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"submissions.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(bytes);
    }

    // --- 文章管理 ---

    @Autowired private com.oj.ojcopilot.repository.ArticleRepository articleRepository;
    @Autowired private com.oj.ojcopilot.repository.ArticleCommentRepository articleCommentRepository;
    @Autowired private com.oj.ojcopilot.repository.ArticleLikeRepository articleLikeRepository;
    @Autowired private com.oj.ojcopilot.repository.ArticleBookmarkRepository articleBookmarkRepository;

    @GetMapping("/articles")
    public Map<String, Object> listArticles(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        com.oj.ojcopilot.pojo.ArticleStatus as = null;
        if (status != null && !status.isBlank()) {
            try { as = com.oj.ojcopilot.pojo.ArticleStatus.valueOf(status); }
            catch (IllegalArgumentException ignored) {}
        }
        final com.oj.ojcopilot.pojo.ArticleStatus finalStatus = as;
        List<com.oj.ojcopilot.pojo.Article> all;
        if (keyword != null && !keyword.isBlank()) {
            all = articleRepository.findAll().stream()
                .filter(a -> a.getTitle().toLowerCase().contains(keyword.toLowerCase()))
                .collect(java.util.stream.Collectors.toList());
        } else {
            all = articleRepository.findAll();
        }
        if (finalStatus != null) {
            all = all.stream().filter(a -> a.getStatus() == finalStatus)
                .collect(java.util.stream.Collectors.toList());
        }
        // F69: 无status时优先展示待审核文章（审核队列排最前），其余按时间降序
        all.sort((a, b) -> {
            boolean aPending = a.getStatus() == com.oj.ojcopilot.pojo.ArticleStatus.PENDING_REVIEW;
            boolean bPending = b.getStatus() == com.oj.ojcopilot.pojo.ArticleStatus.PENDING_REVIEW;
            if (aPending && !bPending) return -1;
            if (!aPending && bPending) return 1;
            return b.getCreateTime().compareTo(a.getCreateTime());
        });
        int total = all.size();
        int from = page * size;
        int to = Math.min(from + size, total);
        return Map.of("articles", from < total ? all.subList(from, to) : List.of(),
                      "total", total, "pages", (total + size - 1) / size);
    }

    @DeleteMapping("/articles/{id}")
    @Transactional
    public Map<String, Object> deleteArticle(@PathVariable Integer id, HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Article a = articleRepository.findById(id).orElse(null);
        String title = a != null ? a.getTitle() : "未知";
        articleCommentRepository.deleteByArticleId(id);
        articleLikeRepository.deleteByArticleId(id);
        articleBookmarkRepository.deleteByArticleId(id);
        articleRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.POST, id, "删除文章: " + title);
        return ApiResponse.success();
    }

    @DeleteMapping("/articles/batch")
    @Transactional
    public Map<String, Object> deleteArticlesBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的文章");
        int count = 0;
        for (Integer id : ids) {
            articleCommentRepository.deleteByArticleId(id);
            articleLikeRepository.deleteByArticleId(id);
            articleBookmarkRepository.deleteByArticleId(id);
            articleRepository.deleteById(id);
            count++;
        }
        log(request, ActionType.DELETE, OperationTargetType.POST, null, "批量删除文章: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    @PutMapping("/articles/{id}/hide")
    public Map<String, Object> toggleArticleHide(@PathVariable Integer id, @RequestParam Boolean hidden,
                                                  HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Article a = articleRepository.findById(id).orElse(null);
        if (a == null) return ApiResponse.error("文章不存在");
        a.setStatus(hidden ? com.oj.ojcopilot.pojo.ArticleStatus.HIDDEN :
                   com.oj.ojcopilot.pojo.ArticleStatus.PUBLISHED);
        articleRepository.save(a);
        log(request, ActionType.UPDATE, OperationTargetType.POST, id,
            (hidden ? "隐藏" : "显示") + "文章: " + a.getTitle());
        return ApiResponse.success();
    }

    /** GET /admin/articles/pending — 待审核文章队列（分页） */
    @GetMapping("/articles/pending")
    public Map<String, Object> listPendingArticles(
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        var pageable = PageRequest.of(page, size);
        var pendingPage = articleRepository.findByStatus(com.oj.ojcopilot.pojo.ArticleStatus.PENDING_REVIEW, pageable);
        List<Map<String, Object>> enriched = pendingPage.getContent().stream().map(a -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId());
            m.put("title", a.getTitle());
            m.put("summary", a.getSummary());
            m.put("tags", a.getTags());
            m.put("createTime", a.getCreateTime());
            User author = userRepository.findById(a.getUserId()).orElse(null);
            m.put("username", author != null ? author.getAccount() : ("用户" + a.getUserId()));
            m.put("avatar", author != null ? author.getAvatar() : null);
            return m;
        }).collect(Collectors.toList());
        return Map.of("articles", enriched, "total", pendingPage.getTotalElements(),
                      "pages", pendingPage.getTotalPages());
    }

    /** PUT /admin/articles/{id}/approve — 审核通过（PUBLISHED）并通知作者 */
    @PutMapping("/articles/{id}/approve")
    public Map<String, Object> approveArticle(@PathVariable Integer id, HttpServletRequest request,
            @RequestBody(required = false) Map<String, String> body) {
        com.oj.ojcopilot.pojo.Article a = articleRepository.findById(id).orElse(null);
        if (a == null) return ApiResponse.error("文章不存在");
        a.setStatus(com.oj.ojcopilot.pojo.ArticleStatus.PUBLISHED);
        articleRepository.save(a);
        log(request, ActionType.UPDATE, OperationTargetType.POST, id, "审核通过文章: " + a.getTitle());
        // 通知作者
        notifyArticleAuthor(a, "审核通过", "文章《" + a.getTitle() + "》已审核通过并发布");
        return ApiResponse.success();
    }

    /** PUT /admin/articles/{id}/reject — 审核驳回（退回DRAFT）并通知作者 */
    @PutMapping("/articles/{id}/reject")
    public Map<String, Object> rejectArticle(@PathVariable Integer id, @RequestBody Map<String, String> body,
            HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Article a = articleRepository.findById(id).orElse(null);
        if (a == null) return ApiResponse.error("文章不存在");
        String reason = body != null ? body.getOrDefault("reason", "") : "";
        a.setStatus(com.oj.ojcopilot.pojo.ArticleStatus.DRAFT);
        articleRepository.save(a);
        log(request, ActionType.UPDATE, OperationTargetType.POST, id, "审核驳回文章: " + a.getTitle() + "，原因: " + reason);
        String content = "文章《" + a.getTitle() + "》审核未通过";
        if (!reason.isBlank()) content += "。原因：" + reason;
        notifyArticleAuthor(a, "审核驳回", content);
        return ApiResponse.success();
    }

    /** 通知文章作者系统消息 */
    private void notifyArticleAuthor(com.oj.ojcopilot.pojo.Article article, String title, String content) {
        try {
            Message msg = new Message();
            msg.setSenderUserId(-2);
            msg.setRecipientUserId(article.getUserId());
            msg.setType(MessageType.SYSTEM_ANNOUNCE);
            msg.setContent(content);
            messageRepository.save(msg);
            wsPushService.pushNotification(article.getUserId(), "SYSTEM_ANNOUNCE",
                    Map.of("type", "SYSTEM_ANNOUNCE", "content", content));
        } catch (Exception e) {
            logger.warn("通知文章作者失败: articleId={}, error={}", article.getId(), e.getMessage());
        }
    }

    // --- 资料管理 ---

    @Autowired private com.oj.ojcopilot.repository.ResourceRepository resourceRepository;
    @Autowired private com.oj.ojcopilot.repository.ResourceBookmarkRepository resourceBookmarkRepository;
    @Autowired private com.oj.ojcopilot.repository.ResourceCategoryRepository resourceCategoryRepository;
    @Autowired private com.oj.ojcopilot.repository.ProblemVersionRepository problemVersionRepository;
    @Autowired private com.oj.ojcopilot.Service.ProblemService problemService;

    @GetMapping("/resources")
    public Map<String, Object> listResources(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String categoryId,
            @RequestParam(defaultValue = "0") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {
        com.oj.ojcopilot.pojo.ResourceStatus rs = null;
        if (status != null && !status.isBlank()) {
            try { rs = com.oj.ojcopilot.pojo.ResourceStatus.valueOf(status); }
            catch (IllegalArgumentException ignored) {}
        }
        final com.oj.ojcopilot.pojo.ResourceStatus finalStatus = rs;
        final String finalCategoryId = categoryId;
        List<com.oj.ojcopilot.pojo.Resource> all;
        if (keyword != null && !keyword.isBlank()) {
            all = resourceRepository.findAll().stream()
                .filter(r -> r.getTitle().toLowerCase().contains(keyword.toLowerCase()))
                .collect(java.util.stream.Collectors.toList());
        } else {
            all = resourceRepository.findAll();
        }
        if (finalStatus != null) {
            all = all.stream().filter(r -> r.getStatus() == finalStatus)
                .collect(java.util.stream.Collectors.toList());
        }
        if (finalCategoryId != null) {
            java.util.Set<Integer> descendantIds = new java.util.HashSet<>();
            for (String s : String.valueOf(finalCategoryId).split(",")) {
                try { collectDescendantIds(Integer.valueOf(s.trim()), descendantIds); } catch (NumberFormatException ignored) {}
            }
            all = all.stream().filter(r -> r.getCategoryId() != null && descendantIds.contains(r.getCategoryId()))
                .collect(java.util.stream.Collectors.toList());
        }
        all.sort((a, b) -> b.getCreateTime().compareTo(a.getCreateTime()));
        int total = all.size();
        int from = page * size;
        int to = Math.min(from + size, total);
        return Map.of("resources", from < total ? all.subList(from, to) : List.of(),
                      "total", total, "pages", (total + size - 1) / size);
    }

    @PostMapping("/resources")
    @Transactional
    public Map<String, Object> createResource(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Resource resource = new com.oj.ojcopilot.pojo.Resource();
        String title = body.get("title") != null ? body.get("title").toString().trim() : "";
        if (title.isEmpty()) return ApiResponse.error("标题不能为空");
        resource.setTitle(title);
        String adminAccount = (String) request.getAttribute("admin_account");
        com.oj.ojcopilot.pojo.User adminUser = adminAccount != null ? userRepository.findByAccount(adminAccount) : null;
        resource.setUserId(adminUser != null ? adminUser.getId() : 0);
        if (body.get("url") != null) resource.setUrl(body.get("url").toString());
        if (body.get("summary") != null) resource.setSummary(body.get("summary").toString());
        if (body.get("content") != null) resource.setContent(body.get("content").toString());
        if (body.get("coverImage") != null) resource.setCoverImage(body.get("coverImage").toString());
        if (body.get("tags") != null) resource.setTags(body.get("tags").toString());
        if (body.get("categoryId") != null) resource.setCategoryId(Integer.valueOf(body.get("categoryId").toString()));
        if (body.get("source") != null) resource.setSource(body.get("source").toString());
        if (body.get("resourceType") != null) {
            try { resource.setResourceType(com.oj.ojcopilot.pojo.ResourceType.valueOf(body.get("resourceType").toString().toUpperCase())); }
            catch (IllegalArgumentException ignored) {}
        }
        if (body.get("status") != null) {
            try { resource.setStatus(com.oj.ojcopilot.pojo.ResourceStatus.valueOf(body.get("status").toString().toUpperCase())); }
            catch (IllegalArgumentException ignored) {}
        }
        resourceRepository.save(resource);
        log(request, ActionType.CREATE, OperationTargetType.RESOURCE, resource.getId(), "创建资料: " + resource.getTitle());
        return ApiResponse.success();
    }

    @PutMapping("/resources/{id}")
    @Transactional
    public Map<String, Object> updateResource(@PathVariable Integer id, @RequestBody Map<String, Object> body,
                                              HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Resource r = resourceRepository.findById(id).orElse(null);
        if (r == null) return ApiResponse.error("资料不存在");
        if (body.get("title") != null) r.setTitle(body.get("title").toString());
        if (body.get("url") != null) r.setUrl(body.get("url").toString());
        if (body.get("summary") != null) r.setSummary(body.get("summary").toString());
        if (body.get("content") != null) r.setContent(body.get("content").toString());
        if (body.get("coverImage") != null) r.setCoverImage(body.get("coverImage").toString());
        if (body.get("tags") != null) r.setTags(body.get("tags").toString());
        if (body.get("categoryId") != null) r.setCategoryId(Integer.valueOf(body.get("categoryId").toString()));
        if (body.get("source") != null) r.setSource(body.get("source").toString());
        if (body.get("resourceType") != null) {
            try { r.setResourceType(com.oj.ojcopilot.pojo.ResourceType.valueOf(body.get("resourceType").toString().toUpperCase())); }
            catch (IllegalArgumentException ignored) {}
        }
        if (body.get("status") != null) {
            try { r.setStatus(com.oj.ojcopilot.pojo.ResourceStatus.valueOf(body.get("status").toString().toUpperCase())); }
            catch (IllegalArgumentException ignored) {}
        }
        resourceRepository.save(r);
        log(request, ActionType.UPDATE, OperationTargetType.RESOURCE, id, "编辑资料: " + r.getTitle());
        return ApiResponse.success();
    }

    @DeleteMapping("/resources/{id}")
    @Transactional
    public Map<String, Object> deleteResource(@PathVariable Integer id, HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Resource r = resourceRepository.findById(id).orElse(null);
        String title = r != null ? r.getTitle() : "未知";
        resourceBookmarkRepository.deleteByResourceId(id);
        resourceRepository.deleteById(id);
        log(request, ActionType.DELETE, OperationTargetType.RESOURCE, id, "删除资料: " + title);
        return ApiResponse.success();
    }

    @DeleteMapping("/resources/batch")
    @Transactional
    public Map<String, Object> deleteResourcesBatch(@RequestBody List<Integer> ids, HttpServletRequest request) {
        if (ids == null || ids.isEmpty()) return Map.of("ok", false, "msg", "请选择要删除的资料");
        int count = 0;
        for (Integer id : ids) { resourceBookmarkRepository.deleteByResourceId(id); resourceRepository.deleteById(id); count++; }
        log(request, ActionType.DELETE, OperationTargetType.RESOURCE, null, "批量删除资料: " + count + "个");
        return Map.of("ok", true, "count", count);
    }

    @PutMapping("/resources/{id}/hide")
    public Map<String, Object> toggleResourceHide(@PathVariable Integer id, @RequestParam Boolean hidden,
                                                  HttpServletRequest request) {
        com.oj.ojcopilot.pojo.Resource r = resourceRepository.findById(id).orElse(null);
        if (r == null) return ApiResponse.error("资料不存在");
        r.setStatus(hidden ? com.oj.ojcopilot.pojo.ResourceStatus.HIDDEN :
                   com.oj.ojcopilot.pojo.ResourceStatus.PUBLISHED);
        resourceRepository.save(r);
        log(request, ActionType.UPDATE, OperationTargetType.RESOURCE, id,
            (hidden ? "隐藏" : "显示") + "资料: " + r.getTitle());
        return ApiResponse.success();
    }

    // --- 文件夹管理 ---

    @GetMapping("/resource-categories")
    public List<Map<String, Object>> listResourceCategories() {
        List<com.oj.ojcopilot.pojo.ResourceCategory> all = resourceCategoryRepository.findAllByOrderBySortOrderAsc();
        // Build map first for O(1) lookup
        java.util.Map<Integer, Map<String, Object>> nodeMap = new java.util.LinkedHashMap<>();
        for (com.oj.ojcopilot.pojo.ResourceCategory cat : all) {
            Map<String, Object> node = new HashMap<>();
            node.put("id", cat.getId()); node.put("name", cat.getName());
            node.put("parentId", cat.getParentId()); node.put("sortOrder", cat.getSortOrder());
            node.put("children", new ArrayList<Map<String, Object>>());
            nodeMap.put(cat.getId(), node);
        }
        // Attach children to parents recursively
        List<Map<String, Object>> roots = new ArrayList<>();
        for (com.oj.ojcopilot.pojo.ResourceCategory cat : all) {
            Map<String, Object> node = nodeMap.get(cat.getId());
            if (cat.getParentId() != null && cat.getParentId() > 0) {
                Map<String, Object> parent = nodeMap.get(cat.getParentId());
                if (parent != null) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                    children.add(node);
                } else {
                    roots.add(node); // orphan, treat as root
                }
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    @PostMapping("/resource-categories")
    public Map<String, Object> createResourceCategory(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String name = body.get("name") != null ? body.get("name").toString().trim() : "";
        if (name.isEmpty()) return ApiResponse.error("文件夹名称不能为空");
        com.oj.ojcopilot.pojo.ResourceCategory cat = new com.oj.ojcopilot.pojo.ResourceCategory();
        cat.setName(name);
        if (body.get("parentId") != null) cat.setParentId(Integer.valueOf(body.get("parentId").toString()));
        if (body.get("sortOrder") != null) cat.setSortOrder(Integer.valueOf(body.get("sortOrder").toString()));
        resourceCategoryRepository.save(cat);
        log(request, ActionType.CREATE, OperationTargetType.RESOURCE, cat.getId(), "创建文件夹: " + cat.getName());
        return ApiResponse.success();
    }

    @DeleteMapping("/resource-categories/{id}")
    @Transactional
    public Map<String, Object> deleteResourceCategory(@PathVariable Integer id, HttpServletRequest request) {
        com.oj.ojcopilot.pojo.ResourceCategory cat = resourceCategoryRepository.findById(id).orElse(null);
        if (cat == null) return ApiResponse.error("文件夹不存在");
        String name = cat.getName();
        deleteCategoryTree(id);
        log(request, ActionType.DELETE, OperationTargetType.RESOURCE, id, "删除文件夹（含子文件夹）: " + name);
        return ApiResponse.success();
    }

    private void deleteCategoryTree(Integer parentId) {
        List<com.oj.ojcopilot.pojo.ResourceCategory> children = resourceCategoryRepository.findByParentIdOrderBySortOrderAsc(parentId);
        for (com.oj.ojcopilot.pojo.ResourceCategory child : children) deleteCategoryTree(child.getId());
        resourceCategoryRepository.deleteById(parentId);
    }

    private void collectDescendantIds(Integer parentId, java.util.Set<Integer> ids) {
        ids.add(parentId);
        List<com.oj.ojcopilot.pojo.ResourceCategory> children = resourceCategoryRepository.findByParentIdOrderBySortOrderAsc(parentId);
        for (var child : children) collectDescendantIds(child.getId(), ids);
    }

    // --- 数据库备份 (F82) ---

    /**
     * 从 datasource URL 中解析数据库名
     * 格式: jdbc:mysql://host:port/dbname?params
     */
    private String parseDbName(String url) {
        // jdbc:mysql://127.0.0.1:3306/oj?useUnicode=true...
        int lastSlash = url.lastIndexOf('/');
        if (lastSlash < 0) return "oj";
        String dbPart = url.substring(lastSlash + 1);
        int qmark = dbPart.indexOf('?');
        return qmark > 0 ? dbPart.substring(0, qmark) : dbPart;
    }

    /**
     * 从 datasource URL 中解析主机:端口
     */
    private String parseHostPort(String url) {
        // jdbc:mysql://127.0.0.1:3306/oj?...
        int atIndex = url.indexOf("://");
        if (atIndex < 0) return "127.0.0.1:3306";
        String hostPart = url.substring(atIndex + 3);
        int slashIndex = hostPart.indexOf('/');
        return slashIndex > 0 ? hostPart.substring(0, slashIndex) : "127.0.0.1:3306";
    }

    // --- F89: 页面分析 ---

    /**
     * GET /admin/analytics/pageviews?days=7 — 返回页面访问统计
     * 按页面路径聚合，返回浏览次数和独立访客数
     */
    @GetMapping("/analytics/pageviews")
    public List<Map<String, Object>> getPageviews(@RequestParam(defaultValue = "7") int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<OperationLog> logs = logRepository.findByActionAndTargetTypeAndCreateTimeAfterOrderByCreateTimeDesc(
                ActionType.PAGE_VIEW, OperationTargetType.PAGE, since);

        // 按页面路径聚合: detail 格式为 "path|title"
        Map<String, Map<String, Object>> pageMap = new LinkedHashMap<>();
        for (OperationLog log : logs) {
            String detail = log.getDetail();
            if (detail == null) continue;
            String[] parts = detail.split("\\|", 2);
            String path = parts[0];
            String title = parts.length > 1 ? parts[1] : "";

            Map<String, Object> entry = pageMap.computeIfAbsent(path, k -> {
                Map<String, Object> m = new HashMap<>();
                m.put("path", path);
                m.put("title", title);
                m.put("views", 0);
                m.put("visitors", new HashSet<String>());
                m.put("lastVisit", log.getCreateTime());
                return m;
            });

            int views = (int) entry.get("views");
            @SuppressWarnings("unchecked")
            Set<String> visitors = (Set<String>) entry.get("visitors");
            entry.put("views", views + 1);
            if (log.getUserAccount() != null) visitors.add(log.getUserAccount());
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> entry : pageMap.values()) {
            @SuppressWarnings("unchecked")
            Set<String> visitors = (Set<String>) entry.get("visitors");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("path", entry.get("path"));
            item.put("title", entry.get("title"));
            item.put("views", entry.get("views"));
            item.put("uniqueVisitors", visitors.size());
            item.put("lastVisit", entry.get("lastVisit") != null ? entry.get("lastVisit").toString() : null);
            result.add(item);
        }
        result.sort((a, b) -> Integer.compare((int) b.get("views"), (int) a.get("views")));
        return result;
    }

    /**
     * GET /admin/analytics/recent-visitors?limit=20 — 返回近期访客流水
     * 每条包含：时间、IP、页面、用户
     */
    @GetMapping("/analytics/recent-visitors")
    public List<Map<String, Object>> getRecentVisitors(@RequestParam(defaultValue = "50") int limit) {
        List<OperationLog> logs = logRepository.findByActionAndTargetTypeAndCreateTimeAfterOrderByCreateTimeDesc(
                ActionType.PAGE_VIEW, OperationTargetType.PAGE, LocalDateTime.now().minusDays(7));
        List<Map<String, Object>> result = new ArrayList<>();
        int count = 0;
        for (OperationLog log : logs) {
            if (count >= limit) break;
            String detail = log.getDetail();
            String path = "", title = "";
            if (detail != null) {
                String[] parts = detail.split("\\|", 2);
                path = parts[0];
                title = parts.length > 1 ? parts[1] : "";
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("createTime", log.getCreateTime() != null ? log.getCreateTime().toString() : null);
            item.put("ipAddress", log.getIpAddress());
            item.put("path", path);
            item.put("title", title);
            item.put("userAccount", log.getUserAccount());
            result.add(item);
            count++;
        }
        return result;
    }

    /**
     * GET /admin/analytics/visitor-trend?days=30 — 返回每日独立访客数
     */
    @GetMapping("/analytics/visitor-trend")
    public List<Map<String, Object>> getVisitorTrend(@RequestParam(defaultValue = "30") int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        List<OperationLog> logs = logRepository.findByActionAndTargetTypeAndCreateTimeAfterOrderByCreateTimeDesc(
                ActionType.PAGE_VIEW, OperationTargetType.PAGE, since);

        // 按日期聚合独立IP
        Map<LocalDate, Set<String>> dailyVisitors = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = days - 1; i >= 0; i--) {
            dailyVisitors.put(today.minusDays(i), new HashSet<>());
        }
        for (OperationLog log : logs) {
            if (log.getCreateTime() == null || log.getIpAddress() == null) continue;
            LocalDate date = log.getCreateTime().toLocalDate();
            Set<String> ips = dailyVisitors.get(date);
            if (ips != null) ips.add(log.getIpAddress());
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<LocalDate, Set<String>> entry : dailyVisitors.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", entry.getKey().toString());
            item.put("count", entry.getValue().size());
            result.add(item);
        }
        return result;
    }

    // --- F90: 题目难度分析 ---

    /**
     * GET /admin/analytics/difficulty — 返回各难度题目数、平均通过率
     */
    @GetMapping("/analytics/difficulty")
    public List<Map<String, Object>> getDifficultyAnalytics() {
        List<Problem> allProblems = problemRepository.findAll();
        Map<Difficulty, List<Problem>> byDiff = new LinkedHashMap<>();
        for (Difficulty d : Difficulty.values()) byDiff.put(d, new ArrayList<>());
        for (Problem p : allProblems) {
            Difficulty d = p.getDifficulty() != null ? p.getDifficulty() : Difficulty.EASY;
            byDiff.computeIfAbsent(d, k -> new ArrayList<>()).add(p);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Difficulty difficulty : Difficulty.values()) {
            List<Problem> problems = byDiff.getOrDefault(difficulty, List.of());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("difficulty", difficulty.name());
            item.put("difficultyLabel", difficulty.name().equals("EASY") ? "简单" :
                    difficulty.name().equals("MEDIUM") ? "中等" : "困难");
            item.put("problemCount", problems.size());

            // 计算该难度所有题目的平均通过率
            double totalPassRate = 0;
            int problemsWithSubs = 0;
            for (Problem p : problems) {
                long totalSubs = submissionRepository.countByProblemId(p.getId());
                long acSubs = submissionRepository.countByProblemIdAndStatus(p.getId(), SubmissionStatus.AC);
                if (totalSubs > 0) {
                    totalPassRate += (double) acSubs / totalSubs;
                    problemsWithSubs++;
                }
            }
            double avgPassRate = problemsWithSubs > 0 ? totalPassRate / problemsWithSubs : 0;
            item.put("avgPassRate", Math.round(avgPassRate * 10000.0) / 100.0); // 百分比形式，如65.5
            result.add(item);
        }
        return result;
    }

    /**
     * F82: 数据库备份
     * POST /admin/backup — 调用 mysqldump 导出 SQL 文件到 uploads 目录，返回下载链接
     */
    @PostMapping("/backup")
    public Map<String, Object> backupDatabase(HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();
        String dbName = parseDbName(datasourceUrl);
        String hostPort = parseHostPort(datasourceUrl);
        String host = hostPort.contains(":") ? hostPort.split(":")[0] : hostPort;
        String port = hostPort.contains(":") ? hostPort.split(":")[1] : "3306";

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String fileName = "backup_" + dbName + "_" + timestamp + ".sql";
        Path backupDir = Paths.get(uploadDir, "backups");
        try {
            Files.createDirectories(backupDir);
        } catch (Exception e) {
            logger.error("创建备份目录失败: {}", e.getMessage());
            return ApiResponse.error("创建备份目录失败: " + e.getMessage());
        }
        Path backupFile = backupDir.resolve(fileName);

        // 构建 mysqldump 命令
        // M67: 用临时配置文件传密码，避免 -p{password} 暴露在 ps aux
        java.nio.file.Path myCnf = null;
        ProcessBuilder pb = null;
        try {
            myCnf = java.nio.file.Files.createTempFile("my", ".cnf");
            // LOW-7: 限制临时凭证文件权限（仅当前进程可读），finally 块删除
            myCnf.toFile().setReadable(false, false);
            myCnf.toFile().setReadable(true, true);
            java.nio.file.Files.write(myCnf, ("[client]\nhost=" + host + "\nport=" + port +
                    "\nuser=" + datasourceUsername + "\npassword=" + datasourcePassword +
                    "\n").getBytes(StandardCharsets.UTF_8));
            pb = new ProcessBuilder(
                "mysqldump",
                "--defaults-extra-file=" + myCnf.toString(),
                "--single-transaction",
                "--routines",
                "--triggers",
                "--default-character-set=utf8mb4",
                dbName
            );
            pb.redirectOutput(backupFile.toFile());
            pb.redirectError(ProcessBuilder.Redirect.PIPE);

            Process process = pb.start();
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                String error = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
                logger.error("mysqldump 执行失败 (exit={}): {}", exitCode, error);
                // 删除可能的不完整文件
                try { Files.deleteIfExists(backupFile); } catch (Exception ignored) {}
                return ApiResponse.error("数据库备份失败: " + error);
            }
            long fileSize = Files.size(backupFile);
            String downloadUrl = "/uploads/backups/" + fileName;
            logger.info("数据库备份成功: {} ({} bytes), 操作者: {}",
                fileName, fileSize, request.getAttribute("admin_account"));
            log(request, ActionType.OTHER, OperationTargetType.SYSTEM, null,
                "数据库备份: " + fileName + " (" + fileSize + " bytes)");
            result.put("ok", true);
            result.put("fileName", fileName);
            result.put("fileSize", fileSize);
            result.put("downloadUrl", downloadUrl);
            return result;
        } catch (Exception e) {
            logger.error("数据库备份异常: {}", e.getMessage(), e);
            try { Files.deleteIfExists(backupFile); } catch (Exception ignored) {}
            return ApiResponse.error("数据库备份异常: " + e.getMessage());
        } finally {
            if (myCnf != null) try { java.nio.file.Files.deleteIfExists(myCnf); } catch (Exception ignored) {}
        }
    }
}
