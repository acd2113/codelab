package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.pojo.*;
import com.oj.ojcopilot.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/group")
public class GroupController {

    @Autowired private DiscussionGroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private com.oj.ojcopilot.repository.UserLikeRepository userLikeRepository;
    @Autowired private com.oj.ojcopilot.repository.ProblemRepository problemRepository;
    @Autowired private com.oj.ojcopilot.repository.ContestRepository contestRepository;

    // ==================== 创建组 ====================

    /** POST /group — 创建私密讨论组 */
    @PostMapping("")
    public Map<String, Object> createGroup(@RequestBody Map<String, Object> body,
                                           HttpServletRequest request) {
        Integer userId = requireLogin(request);
        String name = body.get("name") != null ? body.get("name").toString().trim() : "";
        if (name.isEmpty()) return Map.of("ok", false, "msg", "组名不能为空");

        DiscussionGroup group = new DiscussionGroup();
        group.setName(name);
        group.setOwnerUserId(userId);
        group = groupRepository.save(group);

        // 创建者自动成为OWNER成员
        GroupMember member = new GroupMember();
        member.setGroupId(group.getId());
        member.setUserId(userId);
        member.setRole(GroupMemberRole.OWNER);
        groupMemberRepository.save(member);

        return Map.of("ok", true, "id", group.getId(), "name", group.getName());
    }

    // ==================== 我的组列表 ====================

    /** GET /group — 我所属的讨论组列表 */
    @GetMapping("")
    public List<Map<String, Object>> myGroups(HttpServletRequest request) {
        Integer userId = requireLogin(request);
        List<DiscussionGroup> groups = groupRepository.findByUserId(userId);
        return groups.stream().map(g -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", g.getId());
            m.put("name", g.getName());
            m.put("ownerUserId", g.getOwnerUserId());
            m.put("createTime", g.getCreateTime());
            // 成员数
            List<GroupMember> members = groupMemberRepository.findByGroupIdOrderByCreateTimeAsc(g.getId());
            m.put("memberCount", members.size());
            // 当前用户角色
            GroupMember me = members.stream()
                    .filter(mb -> mb.getUserId().equals(userId))
                    .findFirst().orElse(null);
            m.put("role", me != null ? me.getRole().name() : null);
            return m;
        }).collect(Collectors.toList());
    }

    // ==================== 组详情 ====================

    /** GET /group/{id} — 组详情+成员列表 */
    @GetMapping("/{id}")
    public Map<String, Object> getGroup(@PathVariable Integer id,
                                         HttpServletRequest request) {
        Integer userId = requireLogin(request);
        DiscussionGroup group = groupRepository.findById(id).orElse(null);
        if (group == null) return Map.of("error", "讨论组不存在");

        // 检查当前用户是否为组成员
        if (!groupMemberRepository.existsByGroupIdAndUserId(id, userId)) {
            return Map.of("error", "你不是该组成员，无权查看");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", group.getId());
        result.put("name", group.getName());
        result.put("ownerUserId", group.getOwnerUserId());
        result.put("createTime", group.getCreateTime());

        // 成员列表
        List<GroupMember> members = groupMemberRepository.findByGroupIdOrderByCreateTimeAsc(id);
        List<Map<String, Object>> memberList = members.stream().map(mb -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", mb.getId());
            m.put("userId", mb.getUserId());
            m.put("role", mb.getRole().name());
            m.put("joinTime", mb.getCreateTime());
            User u = userRepository.findById(mb.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户" + mb.getUserId()));
            m.put("avatar", u != null ? u.getAvatar() : null);
            return m;
        }).collect(Collectors.toList());
        result.put("members", memberList);

        // 当前用户角色
        GroupMember me = members.stream()
                .filter(mb -> mb.getUserId().equals(userId))
                .findFirst().orElse(null);
        result.put("role", me != null ? me.getRole().name() : null);

        return result;
    }

    // ==================== 邀请成员 ====================

    /** POST /group/{id}/invite — 邀请成员（仅OWNER可操作） */
    @PostMapping("/{id}/invite")
    public Map<String, Object> inviteMember(@PathVariable Integer id,
                                             @RequestBody Map<String, Object> body,
                                             HttpServletRequest request) {
        Integer inviterId = requireLogin(request);
        DiscussionGroup group = groupRepository.findById(id).orElse(null);
        if (group == null) return Map.of("ok", false, "msg", "讨论组不存在");

        // 检查邀请者是否为OWNER
        GroupMember inviter = groupMemberRepository.findByGroupIdAndUserId(id, inviterId).orElse(null);
        if (inviter == null || inviter.getRole() != GroupMemberRole.OWNER) {
            return Map.of("ok", false, "msg", "只有群主才能邀请成员");
        }

        Integer targetUserId = body.get("userId") != null
                ? Integer.valueOf(body.get("userId").toString()) : null;
        if (targetUserId == null) return Map.of("ok", false, "msg", "请指定要邀请的用户ID");

        // 检查目标用户是否存在
        if (userRepository.findById(targetUserId).isEmpty()) {
            return Map.of("ok", false, "msg", "用户不存在");
        }

        // 检查是否已在该组
        if (groupMemberRepository.existsByGroupIdAndUserId(id, targetUserId)) {
            return Map.of("ok", false, "msg", "该用户已在组中");
        }

        GroupMember newMember = new GroupMember();
        newMember.setGroupId(id);
        newMember.setUserId(targetUserId);
        newMember.setRole(GroupMemberRole.MEMBER);
        groupMemberRepository.save(newMember);

        return Map.of("ok", true, "msg", "已邀请用户加入");
    }

    // ==================== 移除成员 ====================

    /** DELETE /group/{id}/members/{userId} — 移除成员（仅OWNER可操作，不能移除自己） */
    @Transactional
    @DeleteMapping("/{id}/members/{userId}")
    public Map<String, Object> removeMember(@PathVariable Integer id,
                                             @PathVariable Integer userId,
                                             HttpServletRequest request) {
        Integer operatorId = requireLogin(request);
        DiscussionGroup group = groupRepository.findById(id).orElse(null);
        if (group == null) return Map.of("ok", false, "msg", "讨论组不存在");

        // 检查操作者是否为OWNER
        GroupMember operator = groupMemberRepository.findByGroupIdAndUserId(id, operatorId).orElse(null);
        if (operator == null || operator.getRole() != GroupMemberRole.OWNER) {
            return Map.of("ok", false, "msg", "只有群主才能移除成员");
        }

        if (operatorId.equals(userId)) {
            return Map.of("ok", false, "msg", "群主不能移除自己，请使用退出功能");
        }

        GroupMember target = groupMemberRepository.findByGroupIdAndUserId(id, userId).orElse(null);
        if (target == null) return Map.of("ok", false, "msg", "该用户不在组中");

        groupMemberRepository.delete(target);
        return Map.of("ok", true, "msg", "已移除成员");
    }

    // ==================== 退出组 ====================

    /** POST /group/{id}/leave — 退出组 */
    @Transactional
    @PostMapping("/{id}/leave")
    public Map<String, Object> leaveGroup(@PathVariable Integer id,
                                           HttpServletRequest request) {
        Integer userId = requireLogin(request);
        GroupMember member = groupMemberRepository.findByGroupIdAndUserId(id, userId).orElse(null);
        if (member == null) return Map.of("ok", false, "msg", "你不是该组成员");

        // OWNER不能直接退出，需要先转让或删除组
        if (member.getRole() == GroupMemberRole.OWNER) {
            return Map.of("ok", false, "msg", "群主不能直接退出，请先删除讨论组或转让群主");
        }

        groupMemberRepository.delete(member);
        return Map.of("ok", true, "msg", "已退出讨论组");
    }

    // ==================== 删除组 ====================

    /** DELETE /group/{id} — 删除讨论组（仅OWNER可操作） */
    @Transactional
    @DeleteMapping("/{id}")
    public Map<String, Object> deleteGroup(@PathVariable Integer id,
                                            HttpServletRequest request) {
        Integer userId = requireLogin(request);
        DiscussionGroup group = groupRepository.findById(id).orElse(null);
        if (group == null) return Map.of("ok", false, "msg", "讨论组不存在");

        GroupMember member = groupMemberRepository.findByGroupIdAndUserId(id, userId).orElse(null);
        if (member == null || member.getRole() != GroupMemberRole.OWNER) {
            return Map.of("ok", false, "msg", "只有群主才能删除讨论组");
        }

        // 删除组内所有帖子
        var groupPosts = postRepository.findByGroupIdOrderByCreateTimeDesc(id, PageRequest.of(0, Integer.MAX_VALUE));
        postRepository.deleteAll(groupPosts.getContent());

        // 删除所有成员
        groupMemberRepository.deleteByGroupId(id);

        // 删除组
        groupRepository.delete(group);

        return Map.of("ok", true, "msg", "讨论组已删除");
    }

    // ==================== 组内帖子列表 ====================

    /** GET /group/{id}/posts — 查看组内帖子（仅成员可见） */
    @GetMapping("/{id}/posts")
    public Map<String, Object> listGroupPosts(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            HttpServletRequest request) {
        Integer userId = requireLogin(request);

        // 检查是否为组成员
        if (!groupMemberRepository.existsByGroupIdAndUserId(id, userId)) {
            return Map.of("error", "你不是该组成员，无权查看帖子");
        }

        var pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createTime"));
        Page<Post> postPage = postRepository.findByGroupIdOrderByCreateTimeDesc(id, pageable);

        List<Map<String, Object>> enriched = postPage.getContent().stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId()); m.put("title", p.getTitle()); m.put("content", p.getContent());
            m.put("type", p.getType()); m.put("likeCount", p.getLikeCount()); m.put("commentCount", p.getCommentCount());
            m.put("userId", p.getUserId()); m.put("problemId", p.getProblemId()); m.put("contestId", p.getContestId());
            m.put("groupId", p.getGroupId()); m.put("createTime", p.getCreateTime());
            User u = userRepository.findById(p.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户" + p.getUserId()));
            if (p.getProblemId() != null) {
                var pr = problemRepository.findById(p.getProblemId()).orElse(null);
                m.put("problemName", pr != null ? pr.getTitle() : null);
            }
            if (p.getContestId() != null) {
                var ct = contestRepository.findById(p.getContestId()).orElse(null);
                m.put("contestName", ct != null ? ct.getTitle() : null);
            }
            m.put("liked", userLikeRepository.existsByUserIdAndTargetTypeAndTargetId(userId, TargetType.POST, p.getId()));
            return m;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("posts", enriched);
        result.put("total", postPage.getTotalElements());
        result.put("pages", postPage.getTotalPages());
        return result;
    }

    // ==================== 组内发帖 ====================

    /** POST /group/{id}/posts — 在组内发帖（仅成员） */
    @PostMapping("/{id}/posts")
    public Map<String, Object> createGroupPost(@PathVariable Integer id,
                                                @RequestBody Post post,
                                                HttpServletRequest request) {
        Integer userId = requireLogin(request);

        // 检查是否为组成员
        if (!groupMemberRepository.existsByGroupIdAndUserId(id, userId)) {
            return Map.of("ok", false, "msg", "你不是该组成员，无法发帖");
        }

        post.setUserId(userId);
        post.setGroupId(id);
        if (post.getLikeCount() == null) post.setLikeCount(0);
        if (post.getCommentCount() == null) post.setCommentCount(0);
        if (post.getType() == null) post.setType(PostType.GENERAL);
        postRepository.save(post);

        return Map.of("ok", true, "id", post.getId());
    }

    // ==================== 工具方法 ====================

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }
}
