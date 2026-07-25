package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.pojo.Block;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.repository.BlockRepository;
import com.oj.ojcopilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/block")
public class BlockController {
    @Autowired private BlockRepository blockRepository;
    @Autowired private UserRepository userRepository;

    /** POST /block/toggle — 切换屏蔽状态 */
    @PostMapping("/toggle")
    @Transactional
    public Map<String, Object> toggle(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Integer blockedUserId = Integer.valueOf(params.get("blockedUserId").toString());
        if (userId.equals(blockedUserId)) {
            return Map.of("ok", false, "msg", "不能屏蔽自己");
        }

        boolean exists = blockRepository.existsByUserIdAndBlockedUserId(userId, blockedUserId);
        if (exists) {
            blockRepository.deleteByUserIdAndBlockedUserId(userId, blockedUserId);
            return Map.of("blocked", false);
        } else {
            Block block = new Block();
            block.setUserId(userId);
            block.setBlockedUserId(blockedUserId);
            try {
                blockRepository.save(block);
                return Map.of("blocked", true);
            } catch (DataIntegrityViolationException e) {
                return Map.of("blocked", true);
            }
        }
    }

    /** GET /block/list — 我屏蔽的用户列表 */
    @GetMapping("/list")
    public List<Map<String, Object>> list(@RequestParam(defaultValue = "0") Integer page,
                                          @RequestParam(defaultValue = "200") Integer size,
                                          HttpServletRequest request) {
        Integer userId = requireLogin(request);
        return blockRepository.findByUserIdOrderByCreateTimeDesc(userId, PageRequest.of(page, size)).stream().map(b -> {
            Map<String, Object> m = new HashMap<>();
            User u = userRepository.findById(b.getBlockedUserId()).orElse(null);
            m.put("blockId", b.getId());
            m.put("userId", b.getBlockedUserId());
            m.put("username", u != null ? u.getAccount() : ("用户" + b.getBlockedUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            m.put("createTime", b.getCreateTime());
            return m;
        }).collect(Collectors.toList());
    }

    /** DELETE /block/remove — 解除屏蔽 */
    @Transactional
    @DeleteMapping("/remove")
    public Map<String, Object> remove(@RequestBody Map<String, Object> params, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Integer blockedUserId = Integer.valueOf(params.get("blockedUserId").toString());
        blockRepository.deleteByUserIdAndBlockedUserId(userId, blockedUserId);
        return Map.of("ok", true);
    }

    /** GET /block/check — 检查是否已屏蔽 */
    @GetMapping("/check")
    public Map<String, Object> check(@RequestParam Integer targetUserId, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        boolean blocked = blockRepository.existsByUserIdAndBlockedUserId(userId, targetUserId);
        return Map.of("blocked", blocked);
    }

    /** GET /block/blocked-by-me — 获取当前用户屏蔽的所有用户ID（供内部过滤用） */
    @GetMapping("/blocked-by-me")
    public List<Integer> blockedByMe(HttpServletRequest request) {
        Integer userId = requireLogin(request);
        return blockRepository.findBlockedUserIdsByUserId(userId);
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }
}
