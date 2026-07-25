package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.Service.WsPushService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.oj.ojcopilot.pojo.Message;
import com.oj.ojcopilot.pojo.MessageType;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.BlockRepository;
import com.oj.ojcopilot.repository.MessageRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/messages")
public class MessageController {
    @Autowired private MessageRepository messageRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BlockRepository blockRepository;
    @Autowired private OperationLogService logService;
    @Autowired private WsPushService wsPushService;

    private static final Logger logger = LoggerFactory.getLogger(MessageController.class);

    private static final int SENDER_NOTIFICATION = -1;
    private static final int SENDER_SYSTEM = -2;

    @GetMapping("")
    public Map<String, Object> listMessages(
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        Map<String, Object> result = new HashMap<>();
        var pageable = PageRequest.of(page - 1, size);

        Integer senderFilter = null;
        if ("NOTIFICATION".equals(category)) senderFilter = SENDER_NOTIFICATION;
        else if ("SYSTEM".equals(category)) senderFilter = SENDER_SYSTEM;

        var msgPage = (senderFilter != null)
                ? messageRepository.findByRecipientUserIdAndSenderUserIdOrderByCreateTimeDesc(currentUserId, senderFilter, pageable)
                : messageRepository.findByRecipientUserIdOrderByCreateTimeDesc(currentUserId, pageable);

        List<Map<String, Object>> enriched = msgPage.getContent().stream().map(m -> {
            Map<String, Object> obj = new HashMap<>();
            obj.put("id", m.getId());
            obj.put("senderUserId", m.getSenderUserId());
            obj.put("recipientUserId", m.getRecipientUserId());
            obj.put("category", m.getCategory());
            obj.put("type", m.getType());
            obj.put("postId", m.getPostId());
            obj.put("commentId", m.getCommentId());
            obj.put("content", m.getContent());
            obj.put("isRead", m.getIsRead());
            obj.put("createTime", m.getCreateTime());
            if (m.getSenderUserId() != null && m.getSenderUserId() > 0) {
                User sender = userRepository.findById(m.getSenderUserId()).orElse(null);
                obj.put("senderUsername", sender != null ? sender.getAccount() : ("用户" + m.getSenderUserId()));
            }
            return obj;
        }).collect(Collectors.toList());

        int notifUnread = messageRepository.countByRecipientUserIdAndIsReadAndSenderUserId(currentUserId, false, SENDER_NOTIFICATION);
        int systemUnread = messageRepository.countByRecipientUserIdAndIsReadAndSenderUserId(currentUserId, false, SENDER_SYSTEM);

        result.put("messages", enriched);
        result.put("total", msgPage.getTotalElements());
        result.put("pages", msgPage.getTotalPages());
        result.put("notifUnread", notifUnread);
        result.put("systemUnread", systemUnread);
        return result;
    }

    @GetMapping("/unread")
    public Map<String, Object> unreadCount(@RequestParam(required = false) Integer userId,
                                           HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        int notifUnread = messageRepository.countByRecipientUserIdAndIsReadAndSenderUserId(currentUserId, false, SENDER_NOTIFICATION);
        int systemUnread = messageRepository.countByRecipientUserIdAndIsReadAndSenderUserId(currentUserId, false, SENDER_SYSTEM);
        int privateUnread = messageRepository.countByRecipientUserIdAndIsRead(currentUserId, false)
                - notifUnread - systemUnread;
        return Map.of("notifUnread", notifUnread, "systemUnread", systemUnread,
                "privateUnread", Math.max(0, privateUnread),
                "total", notifUnread + systemUnread + Math.max(0, privateUnread));
    }

    @PutMapping("/{id}/read")
    public Map<String, Object> markRead(@PathVariable Integer id, HttpServletRequest request) {
        requireLogin(request);
        Message m = messageRepository.findById(id).orElse(null);
        if (m != null) {
            m.setIsRead(true);
            messageRepository.save(m);
        }
        return Map.of("ok", true);
    }

    @Transactional
    @PutMapping("/read-all")
    public Map<String, Object> markAllRead(@RequestParam(required = false) String category,
                                            HttpServletRequest request) {
        Integer userId = requireLogin(request);
        if ("NOTIFICATION".equals(category)) {
            int count = messageRepository.markAllReadBySender(userId, SENDER_NOTIFICATION);
            return Map.of("ok", true, "count", count);
        }
        if ("SYSTEM".equals(category)) {
            int count = messageRepository.markAllReadBySender(userId, SENDER_SYSTEM);
            return Map.of("ok", true, "count", count);
        }
        if ("PRIVATE".equals(category)) {
            int count = messageRepository.markAllPrivateRead(userId, MessageType.PRIVATE_MSG);
            return Map.of("ok", true, "count", count);
        }
        return Map.of("ok", true, "count", 0);
    }

    // --- Private Messaging ---

    @PostMapping("/send")
    public Map<String, Object> sendMessage(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer senderUserId = requireLogin(request);
        Integer recipientUserId = Integer.valueOf(params.get("recipientUserId").toString());
        if (!userRepository.existsById(recipientUserId)) {
            Map<String, Object> r = new HashMap<>(); r.put("ok", false); r.put("msg", "用户不存在"); return r;
        }
        // F55: 检查是否被对方屏蔽（任一方向屏蔽均禁止私信）
        if (blockRepository.existsByUserIdAndBlockedUserId(recipientUserId, senderUserId)) {
            Map<String, Object> r = new HashMap<>(); r.put("ok", false); r.put("msg", "对方已将你屏蔽，无法发送私信"); return r;
        }
        if (blockRepository.existsByUserIdAndBlockedUserId(senderUserId, recipientUserId)) {
            Map<String, Object> r = new HashMap<>(); r.put("ok", false); r.put("msg", "你已屏蔽该用户，请先解除屏蔽"); return r;
        }
        String content = (String) params.get("content");
        Message msg = new Message();
        msg.setSenderUserId(senderUserId);
        msg.setRecipientUserId(recipientUserId);
        msg.setType(MessageType.PRIVATE_MSG);
        msg.setContent(content);
        messageRepository.save(msg);
        User sender = userRepository.findById(senderUserId).orElse(null);
        if (sender != null) logService.logUser(sender.getAccount(), ActionType.CREATE, OperationTargetType.MESSAGE, msg.getId(), "发送私信给用户ID: " + recipientUserId, request);

        // WebSocket 推送通知给接收者
        try {
            java.util.Map<String, Object> badgeData = new java.util.HashMap<>();
            badgeData.put("type", "PRIVATE_MSG");
            badgeData.put("fromUserId", senderUserId);
            badgeData.put("message", "收到新消息");
            wsPushService.pushNotification(recipientUserId, "PRIVATE_MSG", badgeData);
        } catch (Exception e) { logger.warn("WebSocket push failed for user {}", recipientUserId, e); }

        Map<String, Object> result = new HashMap<>();
        result.put("id", msg.getId());
        result.put("senderUserId", msg.getSenderUserId());
        result.put("recipientUserId", msg.getRecipientUserId());
        result.put("content", msg.getContent());
        result.put("isRead", msg.getIsRead());
        result.put("createTime", msg.getCreateTime());
        result.put("senderUsername", sender != null ? sender.getAccount() : ("用户" + senderUserId));
        return result;
    }

    @Transactional
    @DeleteMapping("/{id}")
    public Map<String, Object> deleteMessage(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Message msg = messageRepository.findById(id).orElse(null);
        if (msg == null) return Map.of("ok", false, "msg", "消息不存在");
        if (!userId.equals(msg.getSenderUserId())) return Map.of("ok", false, "msg", "无权操作");
        long minutes = java.time.Duration.between(msg.getCreateTime(), java.time.LocalDateTime.now()).toMinutes();
        User sender = userRepository.findById(userId).orElse(null);
        Integer recipientId = msg.getRecipientUserId();
        if (minutes <= 2) {
            msg.setContent("消息已撤回");
            msg.setType(MessageType.RECALLED);
            messageRepository.save(msg);
            if (sender != null) logService.logUser(sender.getAccount(), ActionType.DELETE, OperationTargetType.MESSAGE, id, "撤回消息", request);
            try {
                Map<String, Object> recallData = new HashMap<>();
                recallData.put("type", "MESSAGE_RECALL");
                recallData.put("messageId", id);
                recallData.put("conversationId", userId);
                recallData.put("content", "消息已撤回");
                wsPushService.pushNotification(recipientId, "MESSAGE_RECALL", recallData);
            } catch (Exception e) { logger.warn("WebSocket push failed for user {}", recipientId, e); }
            return Map.of("ok", true, "recalled", true);
        } else {
            messageRepository.delete(msg);
            if (sender != null) logService.logUser(sender.getAccount(), ActionType.DELETE, OperationTargetType.MESSAGE, id, "删除消息", request);
            try {
                Map<String, Object> deleteData = new HashMap<>();
                deleteData.put("type", "MESSAGE_DELETE");
                deleteData.put("messageId", id);
                deleteData.put("conversationId", userId);
                wsPushService.pushNotification(recipientId, "MESSAGE_DELETE", deleteData);
            } catch (Exception e) { logger.warn("WebSocket push failed for user {}", recipientId, e); }
            return Map.of("ok", true, "recalled", false);
        }
    }

    @GetMapping("/conversations")
    public Map<String, Object> listConversations(
            @RequestParam(required = false) Integer userId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "50") Integer size,
            HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);

        // Single query: latest message per PRIVATE_MSG conversation pair, paginated
        var msgPage = messageRepository.findLatestPerConversation(currentUserId, pageable);

        List<Map<String, Object>> conversations = msgPage.getContent().stream().map(m -> {
            int otherId = m.getSenderUserId().equals(currentUserId)
                    ? m.getRecipientUserId() : m.getSenderUserId();
            User u = userRepository.findById(otherId).orElse(null);
            Map<String, Object> conv = new HashMap<>();
            conv.put("userId", otherId);
            conv.put("username", u != null ? u.getAccount() : ("用户" + otherId));
            conv.put("avatar", u != null ? u.getAvatar() : null);
            conv.put("lastContent", m.getContent());
            conv.put("lastTime", m.getCreateTime());
            // If the latest message was sent by current user, it is read;
            // otherwise use the actual isRead flag.
            conv.put("isRead", m.getSenderUserId().equals(currentUserId)
                    ? true : (m.getIsRead() != null && m.getIsRead()));
            return conv;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("conversations", conversations);
        result.put("total", msgPage.getTotalElements());
        result.put("pages", msgPage.getTotalPages());
        result.put("page", page);
        return result;
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    @GetMapping("/conversation")
    public Map<String, Object> getConversation(
            @RequestParam(required = false) Integer userId,
            @RequestParam Integer withUserId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "50") Integer size,
            HttpServletRequest request) {
        Integer currentUserId = requireLogin(request);
        var pageable = PageRequest.of(page - 1, size);
        var msgPage = messageRepository.findConversationPaged(currentUserId, withUserId, pageable);

        // Query returns newest-first (DESC), reverse to oldest-first for chat display
        List<Map<String, Object>> messages = msgPage.getContent().stream().map(m -> {
            Map<String, Object> obj = new HashMap<>();
            obj.put("id", m.getId());
            obj.put("senderUserId", m.getSenderUserId());
            obj.put("recipientUserId", m.getRecipientUserId());
            obj.put("content", m.getContent());
            obj.put("isRead", m.getIsRead());
            obj.put("createTime", m.getCreateTime());
            User sender = userRepository.findById(m.getSenderUserId()).orElse(null);
            obj.put("senderUsername", sender != null ? sender.getAccount() : ("用户" + m.getSenderUserId()));
            return obj;
        }).collect(Collectors.toList());
        Collections.reverse(messages);

        Map<String, Object> result = new HashMap<>();
        result.put("messages", messages);
        result.put("total", msgPage.getTotalElements());
        result.put("pages", msgPage.getTotalPages());
        result.put("page", page);
        return result;
    }
}
