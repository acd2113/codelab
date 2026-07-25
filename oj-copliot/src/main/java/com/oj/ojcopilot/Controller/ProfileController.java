package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.EmailService;
import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.ApiResponse;
import com.oj.ojcopilot.pojo.Contest;
import com.oj.ojcopilot.pojo.ContestRegistration;
import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.ContestRegistrationRepository;
import com.oj.ojcopilot.repository.ContestRepository;
import com.oj.ojcopilot.repository.SubmissionRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseCookie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/profile")
public class ProfileController {
    private static final Logger logger = LoggerFactory.getLogger(ProfileController.class);

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private OperationLogService logService;
    @Autowired private EmailService emailService;
    @Autowired private ContestRegistrationRepository registrationRepository;
    @Autowired private ContestRepository contestRepository;
    @Autowired private SubmissionRepository submissionRepository;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    @Value("${app.cookie.secure}")
    private boolean cookieSecure;

    @GetMapping("/{id}")
    public Map<String, Object> getProfile(@PathVariable Integer id, HttpServletRequest request) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "用户不存在");
        user.setPassword(null);
        // C-AUTH-8: email/phone/birthday 仅本人和管理员可见
        Integer currentUserId = tryGetUserId(request);
        boolean isSelf = currentUserId != null && currentUserId.equals(id);
        boolean isAdmin = isAdmin(request);
        boolean canViewSensitive = isSelf || isAdmin;
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("id", user.getId());
        result.put("account", user.getAccount());
        result.put("email", canViewSensitive ? user.getEmail() : null);
        result.put("phone", canViewSensitive ? user.getPhone() : null);
        result.put("gender", user.getGender());
        result.put("nationality", user.getNationality());
        result.put("teamGroup", user.getTeamGroup());
        result.put("birthday", canViewSensitive ? user.getBirthday() : null);
        result.put("avatar", user.getAvatar());
        result.put("problemPermission", user.getProblemPermission());
        result.put("createTime", user.getCreateTime());
        result.put("lastActive", user.getLastActive());
        result.put("signature", user.getSignature());
        result.put("skills", user.getSkills());
        result.put("githubUrl", user.getGithubUrl());
        result.put("codeforcesHandle", user.getCodeforcesHandle());
        // F85: 通知偏好
        result.put("notifyOnReply", user.getNotifyOnReply());
        result.put("notifyOnLike", user.getNotifyOnLike());
        result.put("notifyOnFollow", user.getNotifyOnFollow());
        // F86: 隐私设置
        result.put("showOnlineStatus", user.getShowOnlineStatus());
        result.put("showSubmissionCode", user.getShowSubmissionCode());
        result.put("hideFromRank", user.getHideFromRank());
        result.put("apiKey", user.getApiKey() != null ? "••••••••" : null);
        boolean online = user.getLastActive() != null
            && java.time.Duration.between(user.getLastActive(), java.time.LocalDateTime.now()).toMinutes() < 5;
        // 尊重隐私设置：如果用户关闭了在线状态展示，则对外显示为离线
        if (!Boolean.TRUE.equals(user.getShowOnlineStatus())) {
            online = false;
        }
        result.put("online", online);
        return result;
    }

    @PutMapping("/email")
    public Map<String, Object> changeEmail(@RequestBody Map<String, String> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        String newEmail = params.get("email");
        String code = params.get("code");
        if (newEmail == null || newEmail.isBlank()) return ApiResponse.error("邮箱不能为空");
        if (code == null || code.isBlank()) return ApiResponse.error("验证码不能为空");
        if (userRepository.findByEmail(newEmail.trim()) != null) return ApiResponse.error("该邮箱已被使用");
        if (!emailService.verifyCode(newEmail.trim(), code)) return ApiResponse.error("验证码错误或已过期");
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        user.setEmail(newEmail.trim());
        userRepository.save(user);
        logService.logUser(user.getAccount(), ActionType.UPDATE, OperationTargetType.USER, userId, "修改邮箱", request);
        return ApiResponse.success();
    }

    @PutMapping("/password")
    public Map<String, Object> changePassword(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        String oldPwd = (String) params.get("oldPassword");
        String newPwd = (String) params.get("newPassword");
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        if (!passwordEncoder.matches(oldPwd, user.getPassword())) return ApiResponse.error("原密码错误");
        user.setPassword(passwordEncoder.encode(newPwd));
        userRepository.save(user);
        logService.logUser(user.getAccount(), ActionType.UPDATE, OperationTargetType.USER, userId, "修改密码", request);
        return ApiResponse.success();
    }

    @PutMapping("/update")
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        if (params.containsKey("gender")) user.setGender((String) params.get("gender"));
        if (params.containsKey("nationality")) user.setNationality((String) params.get("nationality"));
        if (params.containsKey("teamGroup")) user.setTeamGroup((String) params.get("teamGroup"));
        if (params.containsKey("birthday")) {
            try {
                user.setBirthday(java.time.LocalDate.parse((String) params.get("birthday")));
            } catch (Exception e) {
                return ApiResponse.error("生日格式错误，请使用 YYYY-MM-DD 格式");
            }
        }
        if (params.containsKey("avatar")) user.setAvatar((String) params.get("avatar"));
        if (params.containsKey("signature")) user.setSignature((String) params.get("signature"));
        if (params.containsKey("skills")) user.setSkills((String) params.get("skills"));
        if (params.containsKey("githubUrl")) user.setGithubUrl((String) params.get("githubUrl"));
        if (params.containsKey("codeforcesHandle")) user.setCodeforcesHandle((String) params.get("codeforcesHandle"));
        // F85: 通知偏好
        if (params.containsKey("notifyOnReply")) user.setNotifyOnReply((Boolean) params.get("notifyOnReply"));
        if (params.containsKey("notifyOnLike")) user.setNotifyOnLike((Boolean) params.get("notifyOnLike"));
        if (params.containsKey("notifyOnFollow")) user.setNotifyOnFollow((Boolean) params.get("notifyOnFollow"));
        // F86: 隐私设置
        if (params.containsKey("showOnlineStatus")) user.setShowOnlineStatus((Boolean) params.get("showOnlineStatus"));
        if (params.containsKey("showSubmissionCode")) user.setShowSubmissionCode((Boolean) params.get("showSubmissionCode"));
        if (params.containsKey("hideFromRank")) user.setHideFromRank((Boolean) params.get("hideFromRank"));
        userRepository.save(user);
        logService.logUser(user.getAccount(), ActionType.UPDATE, OperationTargetType.USER, userId, "更新个人资料", request);
        return ApiResponse.success();
    }

    @PostMapping("/avatar")
    public Map<String, Object> uploadAvatar(@RequestParam("file") MultipartFile file,
                                             HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> result = new java.util.HashMap<>();
        Path filePath = null;
        try {
            if (file.isEmpty()) {
                result.put("code", 400);
                result.put("message", "文件为空");
                return result;
            }

            // Validate file type — check both Content-Type and extension whitelist
            String contentType = file.getContentType();
            if (contentType == null || !contentType.startsWith("image/")) {
                result.put("code", 400);
                result.put("message", "只允许上传图片");
                return result;
            }

            // M-INP-1: 文件扩展名白名单（防止 .html/.svg/.jsp 等恶意文件）
            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null || !originalFilename.contains(".")) {
                result.put("code", 400);
                result.put("message", "无效的文件名");
                return result;
            }
            String ext = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
            Set<String> allowedExts = Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");
            if (!allowedExts.contains(ext)) {
                result.put("code", 400);
                result.put("message", "不支持的图片格式，仅允许 jpg/jpeg/png/gif/webp");
                return result;
            }

            // 文件大小限制 5MB
            final long MAX_FILE_SIZE = 5 * 1024 * 1024;
            if (file.getSize() > MAX_FILE_SIZE) {
                result.put("code", 400);
                result.put("message", "文件过大，最大允许 5MB");
                return result;
            }

            // Save file
            String filename = "avatar_" + userId + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;

            Path uploadPath = Paths.get(uploadDir, "avatars");
            if (!Files.exists(uploadPath)) Files.createDirectories(uploadPath);

            filePath = uploadPath.resolve(filename);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            // Update user
            String avatarUrl = "/uploads/avatars/" + filename;
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) {
                result.put("code", 400);
                result.put("message", "用户不存在");
                return result;
            }
            user.setAvatar(avatarUrl);
            userRepository.save(user);
            logService.logUser(user.getAccount(), ActionType.UPDATE, OperationTargetType.USER, userId, "上传头像", request);

            result.put("code", 200);
            result.put("message", "上传成功");
            result.put("avatar", avatarUrl);
        } catch (IOException e) {
            logger.error("头像上传失败: userId={}", userId, e);
            // M-BIZ-6: 仅删除本次写入失败的具体文件，不删整个目录
            try { Files.deleteIfExists(filePath); } catch (IOException ignored) {}
            result.put("code", 500);
            result.put("message", "上传失败，请稍后重试");
        }
        return result;
    }

    /** F12: 重新生成 API Key */
    @PostMapping("/api-key/regenerate")
    public Map<String, Object> regenerateApiKey(HttpServletRequest request) {
        Integer userId = requireLogin(request);
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        String plainKey = java.util.UUID.randomUUID().toString();
        user.setApiKey(com.oj.ojcopilot.utils.JwtUtil.sha256(plainKey));
        userRepository.save(user);
        logService.logUser(user.getAccount(), ActionType.UPDATE, OperationTargetType.USER, userId, "重新生成API Key", request);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("code", 200);
        result.put("apiKey", plainKey);
        return result;
    }

    @DeleteMapping("/self")
    public Map<String, Object> deleteAccount(HttpServletRequest request, HttpServletResponse response) {
        Integer userId = requireLogin(request);
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return ApiResponse.error("用户不存在");
        user.setEnabled(false);
        userRepository.save(user);
        // 清除JWT cookie
        ResponseCookie cookie = ResponseCookie.from("oj_token", "").httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(0).build();
        response.addHeader("Set-Cookie", cookie.toString());
        logService.logUser(user.getAccount(), ActionType.DELETE, OperationTargetType.USER, userId, "账号注销", request);
        return ApiResponse.success();
    }

    /** F73: 返回用户参加的比赛历史 + 排名 */
    @GetMapping("/{id}/contest-history")
    public List<Map<String, Object>> contestHistory(@PathVariable Integer id) {
        User user = userRepository.findById(id).orElse(null);
        if (user == null) return Collections.emptyList();

        List<ContestRegistration> registrations = registrationRepository.findByUserId(id);
        if (registrations.isEmpty()) return Collections.emptyList();

        List<Map<String, Object>> result = new ArrayList<>();
        for (ContestRegistration reg : registrations) {
            Contest contest = contestRepository.findById(reg.getContestId()).orElse(null);
            if (contest == null) continue;

            // 计算该用户在本场比赛中的排名
            List<Submission> allSubs = submissionRepository.findByContestId(reg.getContestId()).stream()
                    .filter(s -> !s.isPractice())
                    .collect(Collectors.toList());

            // 分组计算每个用户的AC数和罚时
            Map<Integer, List<Submission>> userSubs = allSubs.stream()
                    .collect(Collectors.groupingBy(Submission::getUserId));

            List<Map<String, Object>> ranking = new ArrayList<>();
            for (Map.Entry<Integer, List<Submission>> entry : userSubs.entrySet()) {
                int uid = entry.getKey();
                List<Submission> subs = entry.getValue();

                Set<Integer> solvedProblems = new HashSet<>();
                Map<Integer, Long> firstAcTime = new HashMap<>();
                Map<Integer, Integer> failCount = new HashMap<>();

                for (Submission s : subs) {
                    if (s.getSubmitTime() == null || s.getSubmitTime().isAfter(contest.getEndTime())) continue;
                    int pid = s.getProblemId();
                    if (s.getStatus() == SubmissionStatus.AC) {
                        if (!solvedProblems.contains(pid)) {
                            solvedProblems.add(pid);
                            long minutes = s.getSubmitTime().isAfter(contest.getStartTime())
                                    ? ChronoUnit.MINUTES.between(contest.getStartTime(), s.getSubmitTime()) : 0;
                            firstAcTime.put(pid, minutes);
                        }
                    } else if (s.getStatus() != SubmissionStatus.PENDING && s.getStatus() != SubmissionStatus.CE) {
                        if (!solvedProblems.contains(pid)) {
                            failCount.put(pid, failCount.getOrDefault(pid, 0) + 1);
                        }
                    }
                }

                long penalty = 0;
                for (int pid : solvedProblems) {
                    long min = firstAcTime.getOrDefault(pid, 0L);
                    int fails = failCount.getOrDefault(pid, 0);
                    penalty += min + fails * 20L;
                }

                Map<String, Object> row = new HashMap<>();
                row.put("userId", uid);
                row.put("solved", solvedProblems.size());
                row.put("penalty", penalty);
                ranking.add(row);
            }

            // 补充注册但零提交的用户
            Set<Integer> rankedUserIds = userSubs.keySet();
            for (ContestRegistration r : registrationRepository.findByContestId(reg.getContestId())) {
                if (!rankedUserIds.contains(r.getUserId())) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("userId", r.getUserId());
                    row.put("solved", 0);
                    row.put("penalty", 0L);
                    ranking.add(row);
                }
            }

            ranking.sort((a, b) -> {
                int sc = Integer.compare((int) b.get("solved"), (int) a.get("solved"));
                if (sc != 0) return sc;
                return Long.compare((long) a.get("penalty"), (long) b.get("penalty"));
            });

            // 找到该用户的排名
            int userRank = -1;
            int rankNum = 1;
            int prevSolved = -1;
            long prevPenalty = -1;
            for (int i = 0; i < ranking.size(); i++) {
                Map<String, Object> row = ranking.get(i);
                int solved = (int) row.get("solved");
                long penaltyVal = (long) row.get("penalty");
                if (solved != prevSolved || penaltyVal != prevPenalty) {
                    rankNum = i + 1;
                }
                if ((int) row.get("userId") == id) {
                    userRank = rankNum;
                    break;
                }
                prevSolved = solved;
                prevPenalty = penaltyVal;
            }

            Map<String, Object> item = new HashMap<>();
            item.put("contestId", contest.getId());
            item.put("contestTitle", contest.getTitle());
            item.put("startTime", contest.getStartTime() != null ? contest.getStartTime().toString() : null);
            item.put("endTime", contest.getEndTime() != null ? contest.getEndTime().toString() : null);
            item.put("format", contest.getFormat() != null ? contest.getFormat().name() : "ACM");
            item.put("registerTime", reg.getRegisterTime() != null ? reg.getRegisterTime().toString() : null);
            item.put("rank", userRank);
            item.put("totalParticipants", ranking.size());

            // 计算该用户的 solved 和 penalty
            Map<String, Object> userRow = ranking.stream()
                    .filter(r -> (int) r.get("userId") == id).findFirst().orElse(null);
            if (userRow != null) {
                item.put("solved", userRow.get("solved"));
                item.put("penalty", userRow.get("penalty"));
            } else {
                item.put("solved", 0);
                item.put("penalty", 0L);
            }

            result.add(item);
        }

        // 按比赛开始时间倒序
        result.sort((a, b) -> {
            String ta = (String) a.get("startTime");
            String tb = (String) b.get("startTime");
            if (ta == null && tb == null) return 0;
            if (ta == null) return 1;
            if (tb == null) return -1;
            return tb.compareTo(ta);
        });

        return result;
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    private Integer tryGetUserId(HttpServletRequest request) {
        try { return (Integer) request.getAttribute("currentUserId"); }
        catch (Exception e) { return null; }
    }

    private boolean isAdmin(HttpServletRequest request) {
        if (request.getAttribute("admin_account") != null) return true;
        Integer perm = (Integer) request.getAttribute("currentUserPermission");
        return perm != null && perm > 0;
    }
}
