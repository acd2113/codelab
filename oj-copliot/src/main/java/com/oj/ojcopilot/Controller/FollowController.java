package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.Service.WsPushService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.Follow;
import com.oj.ojcopilot.pojo.Message;
import com.oj.ojcopilot.pojo.MessageType;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.FollowRepository;
import com.oj.ojcopilot.repository.MessageRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/follow")
public class FollowController {
    @Autowired private FollowRepository followRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OperationLogService logService;
    @Autowired private MessageRepository messageRepository;
    @Autowired private WsPushService wsPushService;

    @PostMapping("/toggle")
    @Transactional
    public Map<String, Object> toggle(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Integer followedUserId = Integer.valueOf(params.get("followedUserId").toString());
        if (userId.equals(followedUserId)) {
            Map<String, Object> result = new HashMap<>();
            result.put("ok", false); result.put("msg", "不能关注自己");
            return result;
        }

        Map<String, Object> result = new HashMap<>();
        boolean exists = followRepository.existsByUserIdAndFollowedUserId(userId, followedUserId);
        if (exists) {
            followRepository.deleteByUserIdAndFollowedUserId(userId, followedUserId);
            result.put("followed", false);
        } else {
            Follow follow = new Follow();
            follow.setUserId(userId);
            follow.setFollowedUserId(followedUserId);
            try {
                followRepository.save(follow);
                result.put("followed", true);
                sendFollowNotification(userId, followedUserId);
            } catch (DataIntegrityViolationException e) {
                // 并发请求已创建，返回已关注状态
                result.put("followed", true);
            }
        }
        boolean isFollow = !exists;
        User u1 = userRepository.findById(userId).orElse(null);
        User u2 = userRepository.findById(followedUserId).orElse(null);
        if (u1 != null && u2 != null) logService.logUser(u1.getAccount(), isFollow ? ActionType.FOLLOW : ActionType.UNFOLLOW, OperationTargetType.FOLLOW, followedUserId, (isFollow ? "关注" : "取消关注") + "用户: " + u2.getAccount(), request);
        result.put("followerCount", followRepository.countByFollowedUserId(followedUserId));
        result.put("followingCount", followRepository.countByUserId(followedUserId));
        return result;
    }

    @GetMapping("/following")
    public List<Map<String, Object>> following(@RequestParam(required = false) Integer userId,
                                               @RequestParam(defaultValue = "0") Integer page,
                                               @RequestParam(defaultValue = "200") Integer size) {
        return followRepository.findByUserIdOrderByCreateTimeDesc(userId, PageRequest.of(page, size)).stream().map(f -> {
            Map<String, Object> m = new HashMap<>();
            User u = userRepository.findById(f.getFollowedUserId()).orElse(null);
            m.put("userId", f.getFollowedUserId());
            m.put("username", u != null ? u.getAccount() : ("用户" + f.getFollowedUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            m.put("createTime", f.getCreateTime());
            return m;
        }).collect(Collectors.toList());
    }

    @GetMapping("/followers")
    public List<Map<String, Object>> followers(@RequestParam(required = false) Integer userId,
                                               @RequestParam(defaultValue = "0") Integer page,
                                               @RequestParam(defaultValue = "200") Integer size) {
        return followRepository.findByFollowedUserIdOrderByCreateTimeDesc(userId, PageRequest.of(page, size)).stream().map(f -> {
            Map<String, Object> m = new HashMap<>();
            User u = userRepository.findById(f.getUserId()).orElse(null);
            m.put("userId", f.getUserId());
            m.put("username", u != null ? u.getAccount() : ("用户" + f.getUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            m.put("createTime", f.getCreateTime());
            return m;
        }).collect(Collectors.toList());
    }

    @GetMapping("/check")
    public Map<String, Object> check(@RequestParam(required = false) Integer userId, @RequestParam Integer targetUserId) {
        boolean followed = followRepository.existsByUserIdAndFollowedUserId(userId, targetUserId);
        return Map.of("followed", followed,
                "followerCount", followRepository.countByFollowedUserId(targetUserId),
                "followingCount", followRepository.countByUserId(targetUserId));
    }

    private void sendFollowNotification(Integer followerUserId, Integer followedUserId) {
        // F85: 检查被关注者的通知偏好
        User followed = userRepository.findById(followedUserId).orElse(null);
        if (followed != null && Boolean.FALSE.equals(followed.getNotifyOnFollow())) return;
        User follower = userRepository.findById(followerUserId).orElse(null);
        if (follower == null) return;
        // 保存通知消息
        Message notice = new Message();
        notice.setSenderUserId(-2); // SYSTEM类别，与前端分类一致
        notice.setRecipientUserId(followedUserId);
        notice.setType(MessageType.SYSTEM_ANNOUNCE);
        notice.setContent("用户 " + follower.getAccount() + " 关注了你");
        notice.setIsRead(false);
        messageRepository.save(notice);
        // WebSocket 推送
        try {
            wsPushService.pushNotification(followedUserId, "FOLLOW", Map.of("followerId", followerUserId));
        } catch (Exception ignored) {
            // 推送失败不影响主流程
        }
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    /** 好友列表（互相关注） */
    @GetMapping("/mutual")
    public List<Map<String, Object>> mutual(@RequestParam(required = false) Integer userId,
                                            @RequestParam(defaultValue = "0") Integer page,
                                            @RequestParam(defaultValue = "200") Integer size,
                                            HttpServletRequest request) {
        // LOW-4: 从JWT派生userId，不信任客户端参数
        Integer currentUserId = requireLogin(request);
        // 我关注的人ID集合（需全量计算交集）
        Set<Integer> myFollowing = followRepository.findByUserIdOrderByCreateTimeDesc(currentUserId, Pageable.unpaged())
                .stream().map(Follow::getFollowedUserId).collect(Collectors.toSet());
        // 关注我的人中，我也关注了的 = 互相关注（需全量计算交集）
        List<Map<String, Object>> allMutual = followRepository.findByFollowedUserId(currentUserId, Pageable.unpaged()).stream()
                .filter(f -> myFollowing.contains(f.getUserId()))
                .map(f -> {
                    Map<String, Object> m = new HashMap<>();
                    User u = userRepository.findById(f.getUserId()).orElse(null);
                    m.put("userId", f.getUserId());
                    m.put("username", u != null ? u.getAccount() : ("用户" + f.getUserId()));
                    m.put("avatar", u != null ? u.getAvatar() : null);
                    return m;
                }).collect(Collectors.toList());
        // 手动分页
        int from = page * size;
        int to = Math.min(from + size, allMutual.size());
        if (from >= allMutual.size()) return List.of();
        return allMutual.subList(from, to);
    }
}
