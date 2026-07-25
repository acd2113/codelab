package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.ContentFilterService;
import com.oj.ojcopilot.Service.WsPushService;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.FeedbackRepository;
import com.oj.ojcopilot.repository.MessageRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/feedback")
public class FeedbackController {

    @Autowired private FeedbackRepository feedbackRepository;
    @Autowired private MessageRepository messageRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ContentFilterService contentFilterService;
    @Autowired private WsPushService wsPushService;
    @Autowired private OperationLogService logService;

    private static final int SENDER_SYSTEM = -2;

    private Integer requireLogin(HttpServletRequest request) {
        Integer uid = (Integer) request.getAttribute("currentUserId");
        if (uid == null) throw new RuntimeException("请先登录");
        return uid;
    }

    /** 管理员权限校验：检查 admin_token（AdminAuthFilter）或 problemPermission（题目管理员） */
    private void requireAdmin(HttpServletRequest request) {
        String adminAccount = (String) request.getAttribute("admin_account");
        if (adminAccount != null) return; // AdminAuthFilter 已验证
        Integer perm = (Integer) request.getAttribute("currentUserPermission");
        if (perm != null && perm > 0) return; // 题目管理员
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "需要管理员权限");
    }

    /** 用户提交留言 */
    @PostMapping("")
    @Transactional
    public Map<String, Object> submit(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        String content = body.get("content");
        String banned = contentFilterService.findBannedWord(content);
        if (banned != null) return Map.of("ok", false, "msg", "内容包含敏感词：" + banned);
        Feedback fb = new Feedback();
        fb.setUserId(userId);
        fb.setContent(content);
        fb.setStatus(FeedbackStatus.PENDING);
        fb.setCreateTime(LocalDateTime.now());
        String vis = body.getOrDefault("visibility", "PUBLIC");
        fb.setVisibility("PRIVATE".equalsIgnoreCase(vis) ? FeedbackVisibility.PRIVATE : FeedbackVisibility.PUBLIC);
        feedbackRepository.save(fb);

        Map<String, Object> result = new HashMap<>();
        result.put("id", fb.getId());
        result.put("message", "留言已提交");
        return result;
    }

    /** 公开 - 留言列表（漂浮展示用，仅 PUBLIC） */
    @GetMapping("/public")
    public Map<String, Object> listPublic() {
        var pageable = PageRequest.of(0, 30);
        var fbPage = feedbackRepository.findByVisibilityOrderByCreateTimeDesc(FeedbackVisibility.PUBLIC, pageable);
        List<Map<String, Object>> enriched = new ArrayList<>();
        for (Feedback fb : fbPage.getContent()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", fb.getId());
            m.put("content", fb.getContent());
            m.put("createTime", fb.getCreateTime() != null ? fb.getCreateTime().toString() : null);
            User u = userRepository.findById(fb.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : "匿名");
            m.put("avatar", u != null ? u.getAvatar() : null);
            enriched.add(m);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("list", enriched);
        return result;
    }

    /** 管理员 - 留言列表 */
    @GetMapping("/admin")
    public Map<String, Object> listForAdmin(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            HttpServletRequest request) {
        requireAdmin(request);
        FeedbackStatus statusEnum = null;
        if (status != null && !status.isEmpty()) {
            try { statusEnum = FeedbackStatus.valueOf(status); } catch (IllegalArgumentException ignored) {}
        }
        var pageable = PageRequest.of(page - 1, size);
        var fbPage = (statusEnum != null)
                ? feedbackRepository.findByStatusOrderByCreateTimeDesc(statusEnum, pageable)
                : feedbackRepository.findAllByOrderByCreateTimeDesc(pageable);

        List<Map<String, Object>> enriched = new ArrayList<>();
        for (Feedback fb : fbPage.getContent()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", fb.getId());
            m.put("userId", fb.getUserId());
            m.put("content", fb.getContent());
            m.put("status", fb.getStatus().name());
            m.put("reply", fb.getReply());
            m.put("createTime", fb.getCreateTime() != null ? fb.getCreateTime().toString() : null);
            m.put("replyTime", fb.getReplyTime() != null ? fb.getReplyTime().toString() : null);
            User u = userRepository.findById(fb.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户" + fb.getUserId()));
            enriched.add(m);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", enriched);
        result.put("total", fbPage.getTotalElements());
        result.put("pages", fbPage.getTotalPages());
        return result;
    }

    /** 管理员 - 回复留言（发系统消息给用户） */
    @PostMapping("/admin/reply/{id}")
    @Transactional
    public Map<String, Object> reply(@PathVariable Integer id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        requireAdmin(request);
        Feedback fb = feedbackRepository.findById(id).orElse(null);
        if (fb == null) throw new RuntimeException("留言不存在");

        String replyContent = body.get("reply");
        fb.setReply(replyContent);
        fb.setStatus(FeedbackStatus.REPLIED);
        fb.setReplyTime(LocalDateTime.now());
        feedbackRepository.save(fb);
        logService.log((String) request.getAttribute("admin_account"), ActionType.UPDATE, OperationTargetType.FEEDBACK, id, "回复留言，用户ID: " + fb.getUserId(), request);

        // 发送系统消息给用户
        Message msg = new Message();
        msg.setSenderUserId(SENDER_SYSTEM);
        msg.setRecipientUserId(fb.getUserId());
        msg.setType(MessageType.SYSTEM_ANNOUNCE);
        msg.setContent("【留言回复】" + replyContent);
        msg.setIsRead(false);
        msg.setCreateTime(LocalDateTime.now());
        messageRepository.save(msg);

        // WebSocket 推送通知
        Map<String, Object> notifData = new HashMap<>();
        notifData.put("content", "【留言回复】" + replyContent);
        try { wsPushService.pushNotification(fb.getUserId(), "FEEDBACK_REPLY", notifData); } catch (Exception ignored) {}

        Map<String, Object> result = new HashMap<>();
        result.put("message", "回复成功");
        return result;
    }

    /** 管理员 - 删除留言 */
    @DeleteMapping("/admin/{id}")
    @Transactional
    public Map<String, Object> delete(@PathVariable Integer id, HttpServletRequest request) {
        requireAdmin(request);
        feedbackRepository.deleteById(id);
        logService.log((String) request.getAttribute("admin_account"), ActionType.DELETE, OperationTargetType.FEEDBACK, id, "删除留言", request);
        Map<String, Object> result = new HashMap<>();
        result.put("message", "删除成功");
        return result;
    }
}
