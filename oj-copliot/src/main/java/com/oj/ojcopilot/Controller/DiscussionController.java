package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.Service.ContentFilterService;
import com.oj.ojcopilot.Service.OperationLogService;
import com.oj.ojcopilot.Service.WsPushService;
import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.Comment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.oj.ojcopilot.pojo.Post;
import com.oj.ojcopilot.pojo.PostType;
import com.oj.ojcopilot.pojo.User;
import com.oj.ojcopilot.pojo.Message;
import com.oj.ojcopilot.pojo.MessageType;
import com.oj.ojcopilot.pojo.UserLike;
import com.oj.ojcopilot.pojo.TargetType;
import com.oj.ojcopilot.pojo.VoteType;
import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.Contest;
import com.oj.ojcopilot.repository.CommentRepository;
import com.oj.ojcopilot.repository.MessageRepository;
import com.oj.ojcopilot.repository.PostRepository;
import com.oj.ojcopilot.repository.UserLikeRepository;
import com.oj.ojcopilot.repository.UserRepository;
import com.oj.ojcopilot.repository.ProblemRepository;
import com.oj.ojcopilot.repository.ContestRepository;
import com.oj.ojcopilot.repository.BlockRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import com.oj.ojcopilot.utils.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.ArrayList;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/discussion")
public class DiscussionController {
    @Autowired private PostRepository postRepository;
    @Autowired private CommentRepository commentRepository;
    @Autowired private UserLikeRepository userLikeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private MessageRepository messageRepository;
    @Autowired private ProblemRepository problemRepository;
    @Autowired private ContestRepository contestRepository;
    @Autowired private BlockRepository blockRepository;
    @Autowired private ContentFilterService contentFilterService;
    @Autowired private OperationLogService logService;
    @Autowired private WsPushService wsPushService;
    @Autowired private JwtUtil jwtUtil;

    private static final Logger logger = LoggerFactory.getLogger(DiscussionController.class);

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    private String extractUser(HttpServletRequest req) {
        String auth = req.getHeader("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            try { return jwtUtil.extractUsername(auth.substring(7)); } catch (Exception e) { logger.warn("JWT username extraction failed", e); }
        }
        return null;
    }

    private String getUserName(Integer userId) {
        if (userId == null) return null;
        User u = userRepository.findById(userId).orElse(null);
        return u != null ? u.getAccount() : null;
    }

    // --- Post CRUD ---

    @GetMapping("/posts")
    public Map<String, Object> listPosts(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "15") Integer size,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) Integer authorId,
            @RequestParam(required = false) Integer problemId,
            @RequestParam(required = false) Integer contestId,
            HttpServletRequest request) {
        // H-AUTH-3: 从JWT派生userId，不信任客户端参数
        final Integer viewerId = tryGetUserId(request);
        Map<String, Object> result = new HashMap<>();
        PostType postType = null;
        if (type != null && !type.isEmpty()) {
            try { postType = PostType.valueOf(type); } catch (IllegalArgumentException ignored) {}
        }
        var pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createTime"));
        var postPage = postRepository.searchPublicPosts(postType, keyword, authorId, problemId, contestId, pageable);
        var rawPosts = new ArrayList<>(postPage.getContent());

        // F55: 过滤屏蔽用户的帖子
        if (viewerId != null) {
            List<Integer> blockedUserIds = blockRepository.findBlockedUserIdsByUserId(viewerId);
            if (!blockedUserIds.isEmpty()) {
                rawPosts.removeIf(p -> blockedUserIds.contains(p.getUserId()));
            }
        }
        if ("hot".equals(sort)) {
            rawPosts.sort((a, b) -> {
                int scoreA = (a.getLikeCount() != null ? a.getLikeCount() : 0) * 2
                           + (a.getCommentCount() != null ? a.getCommentCount() : 0) * 3;
                int scoreB = (b.getLikeCount() != null ? b.getLikeCount() : 0) * 2
                           + (b.getCommentCount() != null ? b.getCommentCount() : 0) * 3;
                return Integer.compare(scoreB, scoreA);
            });
        }
        // Enrich with usernames + like status
        List<Map<String, Object>> enriched = rawPosts.stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId()); m.put("title", p.getTitle()); m.put("content", p.getContent());
            m.put("type", p.getType()); m.put("likeCount", p.getLikeCount()); m.put("commentCount", p.getCommentCount());
            m.put("userId", p.getUserId()); m.put("problemId", p.getProblemId()); m.put("contestId", p.getContestId()); m.put("createTime", p.getCreateTime());
            User u = userRepository.findById(p.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户" + p.getUserId()));
            if (p.getProblemId() != null) {
                Problem pr = problemRepository.findById(p.getProblemId()).orElse(null);
                m.put("problemName", pr != null ? pr.getTitle() : null);
            }
            if (p.getContestId() != null) {
                Contest ct = contestRepository.findById(p.getContestId()).orElse(null);
                m.put("contestName", ct != null ? ct.getTitle() : null);
            }
            if (viewerId != null) {
                UserLike ul = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(viewerId, TargetType.POST, p.getId());
                m.put("userVote", ul != null ? ul.getVoteType().name() : null);
                m.put("liked", ul != null && ul.getVoteType() == com.oj.ojcopilot.pojo.VoteType.UP);
            }
            m.put("downCount", userLikeRepository.countByTargetTypeAndTargetIdAndVoteType(TargetType.POST, p.getId(), com.oj.ojcopilot.pojo.VoteType.DOWN));
            return m;
        }).collect(Collectors.toList());
        result.put("posts", enriched);
        result.put("total", postPage.getTotalElements());
        result.put("pages", postPage.getTotalPages());
        return result;
    }

    @GetMapping("/posts/{id}")
    public Map<String, Object> getPost(@PathVariable Integer id,
                                        @RequestParam(required = false) Integer userId,
                                        HttpServletRequest request) {
        final Integer viewerId = tryGetUserId(request); // H-AUTH-3: 从JWT派生，不信任客户端参数
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return Map.of("error", "帖子不存在");
        Map<String, Object> m = new HashMap<>();
        m.put("id", post.getId()); m.put("title", post.getTitle()); m.put("content", post.getContent());
        m.put("type", post.getType()); m.put("likeCount", post.getLikeCount()); m.put("commentCount", post.getCommentCount());
        m.put("userId", post.getUserId()); m.put("problemId", post.getProblemId()); m.put("contestId", post.getContestId()); m.put("createTime", post.getCreateTime());
        User u = userRepository.findById(post.getUserId()).orElse(null);
        m.put("username", u != null ? u.getAccount() : ("用户" + post.getUserId()));
        if (post.getProblemId() != null) {
            Problem pr = problemRepository.findById(post.getProblemId()).orElse(null);
            m.put("problemName", pr != null ? pr.getTitle() : null);
        }
        if (post.getContestId() != null) {
            Contest ct = contestRepository.findById(post.getContestId()).orElse(null);
            m.put("contestName", ct != null ? ct.getTitle() : null);
        }
        if (viewerId != null) {
            UserLike ul = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(viewerId, TargetType.POST, post.getId());
            m.put("userVote", ul != null ? ul.getVoteType().name() : null);
            m.put("liked", ul != null && ul.getVoteType() == com.oj.ojcopilot.pojo.VoteType.UP);
        }
        m.put("downCount", userLikeRepository.countByTargetTypeAndTargetIdAndVoteType(TargetType.POST, post.getId(), com.oj.ojcopilot.pojo.VoteType.DOWN));
        return m;
    }

    @PostMapping("/posts")
    public Post createPost(@RequestBody Post post, HttpServletRequest request) {
        post.setUserId(requireLogin(request));
        String banned = contentFilterService.findBannedWord(post.getTitle(), post.getContent());
        if (banned != null) throw new IllegalArgumentException("内容包含敏感词：" + banned);
        postRepository.save(post);
        String username = extractUser(request);
        if (username != null) logService.logUser(username, ActionType.CREATE, OperationTargetType.POST, post.getId(), "发布帖子: " + (post.getTitle() != null ? post.getTitle() : "无标题"), request);
        return post;
    }

 
    @PutMapping("/posts/{id}")
    public Map<String, Object> updatePost(@PathVariable Integer id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return Map.of("ok", false, "msg", "帖子不存在");
        Integer userId = requireLogin(request);
        if (!userId.equals(post.getUserId())) return Map.of("ok", false, "msg", "无权编辑");
        if (body.get("title") != null) post.setTitle(body.get("title").toString());
        if (body.get("content") != null) post.setContent(body.get("content").toString());
        String banned = contentFilterService.findBannedWord(
            body.get("title") != null ? body.get("title").toString() : "",
            body.get("content") != null ? body.get("content").toString() : "");
        if (banned != null) return Map.of("ok", false, "msg", "内容包含敏感词：" + banned);
        if (body.get("type") != null) {
            try { post.setType(PostType.valueOf(body.get("type").toString())); }
            catch (IllegalArgumentException ignored) {}
        }
        postRepository.save(post);
        return Map.of("ok", true);
    }

    @Transactional
    @DeleteMapping("/posts/{id}")
    public Map<String, Object> deletePost(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) return Map.of("ok", false, "msg", "帖子不存在");
        if (!userId.equals(post.getUserId())) return Map.of("ok", false, "msg", "无权删除");
        String title = post.getTitle();
        commentRepository.deleteByPostId(id);
        userLikeRepository.deleteByTargetTypeAndTargetId(TargetType.POST, id);
        postRepository.delete(post);
        String username = extractUser(request);
        if (username != null) logService.logUser(username, ActionType.DELETE, OperationTargetType.POST, id, "删除帖子: " + title, request);
        return Map.of("ok", true);
    }

    /** 点赞/踩帖子，voteType=UP/DOWN，同一目标再次发送同类型则取消，不同类型则切换 */
    @Transactional
    @PostMapping("/posts/{id}/vote")
    public Map<String, Object> votePost(@PathVariable Integer id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> result = new HashMap<>();
        Post post = postRepository.findById(id).orElse(null);
        if (post == null) { result.put("error", "帖子不存在"); return result; }

        String voteStr = body.getOrDefault("voteType", "UP");
        VoteType voteType;
        try { voteType = VoteType.valueOf(voteStr.toUpperCase()); } catch (IllegalArgumentException e) { voteType = VoteType.UP; }

        UserLike existingLike = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(userId, TargetType.POST, id);
        if (existingLike != null) {
            if (existingLike.getVoteType() == voteType) {
                // 同类型 -> 取消投票
                if (voteType == VoteType.UP) {
                    postRepository.decrementLikeCount(id);
                }
                userLikeRepository.delete(existingLike);
            } else {
                // 不同类型 -> 切换投票
                if (voteType == VoteType.UP) {
                    postRepository.incrementLikeCount(id);
                } else {
                    postRepository.decrementLikeCount(id);
                }
                existingLike.setVoteType(voteType);
                userLikeRepository.save(existingLike);
            }
        } else {
            UserLike like = new UserLike(); like.setUserId(userId); like.setTargetType(TargetType.POST); like.setTargetId(id); like.setVoteType(voteType);
            try {
                userLikeRepository.save(like);
                if (voteType == VoteType.UP) {
                    postRepository.incrementLikeCount(id);
                }
            } catch (DataIntegrityViolationException e) {
                // 并发请求已创建，不修改计数
            }
        }
        // 重新获取最新的计数
        post = postRepository.findById(id).orElseThrow();
        UserLike afterVote = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(userId, TargetType.POST, id);
        result.put("userVote", afterVote != null ? afterVote.getVoteType().name() : null);
        result.put("liked", afterVote != null && afterVote.getVoteType() == VoteType.UP);
        result.put("upCount", post.getLikeCount());
        result.put("downCount", userLikeRepository.countByTargetTypeAndTargetIdAndVoteType(TargetType.POST, id, VoteType.DOWN));
        return result;
    }

    /** 向后兼容：点赞帖子（等同于 UP vote） */
    @Transactional
    @PostMapping("/posts/{id}/like")
    public Map<String, Object> likePost(@PathVariable Integer id, HttpServletRequest request) {
        Map<String, String> body = new HashMap<>();
        body.put("voteType", "UP");
        return votePost(id, body, request);
    }

    // --- Comment CRUD ---

    @GetMapping("/posts/{id}/comments")
    public Map<String, Object> listComments(@PathVariable Integer id,
                                             @RequestParam(required = false) Integer userId,
                                             @RequestParam(defaultValue = "1") Integer page,
                                             @RequestParam(defaultValue = "10") Integer size,
                                             HttpServletRequest request) {
        final Integer viewerId = tryGetUserId(request); // H-AUTH-3: 从JWT派生，不信任客户端参数
        // 分页只针对父评论（parentId = 0），子评论全量返回
        var parentPageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createTime"));
        var parentPage = commentRepository.findByPostIdAndParentId(id, 0, parentPageable);
        List<Comment> parents = new ArrayList<>(parentPage.getContent());

        // 查询所有子评论（无分页限制）
        List<Comment> allChildren = commentRepository.findByPostIdAndParentIdNot(id, 0);

        // 过滤屏蔽用户
        List<Integer> blockedUserIds = viewerId != null ? blockRepository.findBlockedUserIdsByUserId(viewerId) : List.of();
        if (!blockedUserIds.isEmpty()) {
            parents.removeIf(c -> blockedUserIds.contains(c.getUserId()));
            allChildren.removeIf(c -> blockedUserIds.contains(c.getUserId()));
        }

        // 合并：父评论 + 所有子评论
        List<Comment> all = new ArrayList<>(parents);
        all.addAll(allChildren);

        List<Map<String, Object>> list = all.stream().map(c -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId()); m.put("postId", c.getPostId()); m.put("userId", c.getUserId());
            m.put("content", c.getContent());
            m.put("parentId", c.getParentId());
            m.put("replyToUserId", c.getReplyToUserId());
            m.put("replyToUsername", c.getReplyToUsername());
            m.put("likeCount", c.getLikeCount()); m.put("createTime", c.getCreateTime());
            User u = userRepository.findById(c.getUserId()).orElse(null);
            m.put("username", u != null ? u.getAccount() : ("用户" + c.getUserId()));
            if (viewerId != null) {
                UserLike ul = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(viewerId, TargetType.COMMENT, c.getId());
                m.put("userVote", ul != null ? ul.getVoteType().name() : null);
                m.put("liked", ul != null && ul.getVoteType() == com.oj.ojcopilot.pojo.VoteType.UP);
            }
            m.put("downCount", userLikeRepository.countByTargetTypeAndTargetIdAndVoteType(TargetType.COMMENT, c.getId(), com.oj.ojcopilot.pojo.VoteType.DOWN));
            return m;
        }).collect(Collectors.toList());
        Map<String, Object> result = new HashMap<>();
        result.put("comments", list);
        result.put("total", parentPage.getTotalElements());
        result.put("pages", parentPage.getTotalPages());
        result.put("totalAll", commentRepository.countByPostId(id));
        return result;
    }

    @PostMapping("/comments")
    public Comment createComment(@RequestBody Comment comment, HttpServletRequest request) {
        comment.setUserId(requireLogin(request));
        String banned = contentFilterService.findBannedWord(comment.getContent());
        if (banned != null) throw new IllegalArgumentException("内容包含敏感词：" + banned);
        logger.info("创建评论: postId={}, parentId={}, replyToUserId={}", comment.getPostId(), comment.getParentId(), comment.getReplyToUserId());
        commentRepository.save(comment);
        String username = extractUser(request);
        if (username != null) logService.logUser(username, ActionType.CREATE, OperationTargetType.COMMENT, comment.getId(), "发表评论，帖子ID: " + comment.getPostId(), request);
        Post post = postRepository.findById(comment.getPostId()).orElse(null);
        if (post != null) {
            post.setCommentCount(commentRepository.countByPostId(comment.getPostId()));
            postRepository.save(post);
        }

        // Notify post author (REPLY notification)
        if (post != null && !comment.getUserId().equals(post.getUserId())) {
            String snippet = comment.getContent();
            if (snippet != null && snippet.length() > 200) snippet = snippet.substring(0, 197) + "...";
            Message msg = createMessage(post.getUserId(), comment.getUserId(), -1, MessageType.REPLY,
                    post.getId(), comment.getId(), snippet);
            if (msg != null) {
                try { wsPushService.pushNotification(post.getUserId(), "REPLY", Map.of("type", "REPLY", "fromUserId", comment.getUserId(), "postId", post.getId(), "commentId", comment.getId())); }
                catch (Exception e) { logger.warn("推送通知失败: {}", e.getMessage()); }
            }
        }

        // Notify mentioned user (MENTION notification)
        if (comment.getReplyToUserId() != null
                && !comment.getReplyToUserId().equals(post != null ? post.getUserId() : null)) {
            Message msg2 = createMessage(comment.getReplyToUserId(), comment.getUserId(), -1, MessageType.MENTION,
                    post != null ? post.getId() : null, comment.getId(), comment.getContent());
            if (msg2 != null) {
                try {
                    var pushData = new java.util.HashMap<String, Object>();
                    pushData.put("type", "MENTION");
                    pushData.put("fromUserId", comment.getUserId());
                    if (post != null) pushData.put("postId", post.getId());
                    pushData.put("commentId", comment.getId());
                    wsPushService.pushNotification(comment.getReplyToUserId(), "MENTION", pushData);
                }
                catch (Exception e) { logger.warn("推送通知失败: {}", e.getMessage()); }
            }
        }

        return comment;
    }

    @DeleteMapping("/comments/{id}")
    public Map<String, Object> deleteComment(@PathVariable Integer id, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Comment comment = commentRepository.findById(id).orElse(null);
        if (comment == null) return Map.of("ok", false, "msg", "评论不存在");
        if (!userId.equals(comment.getUserId())) return Map.of("ok", false, "msg", "无权删除");
        commentRepository.delete(comment);
        Post post = postRepository.findById(comment.getPostId()).orElse(null);
        if (post != null) {
            post.setCommentCount(commentRepository.countByPostId(comment.getPostId()));
            postRepository.save(post);
        }
        String username = getUserName(userId);
        if (username != null) logService.logUser(username, ActionType.DELETE, OperationTargetType.COMMENT, id, "删除评论，帖子ID: " + comment.getPostId(), request);
        return Map.of("ok", true);
    }


    /** 点赞/踩评论，voteType=UP/DOWN，同一目标再次发送同类型则取消，不同类型则切换 */
    @Transactional
    @PostMapping("/comments/{id}/vote")
    public Map<String, Object> voteComment(@PathVariable Integer id, @RequestBody Map<String, String> body, HttpServletRequest request) {
        Integer userId = requireLogin(request);
        Map<String, Object> result = new HashMap<>();
        Comment comment = commentRepository.findById(id).orElse(null);
        if (comment == null) { result.put("error", "评论不存在"); return result; }

        String voteStr = body.getOrDefault("voteType", "UP");
        VoteType voteType;
        try { voteType = VoteType.valueOf(voteStr.toUpperCase()); } catch (IllegalArgumentException e) { voteType = VoteType.UP; }

        UserLike existingLike = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(userId, TargetType.COMMENT, id);
        if (existingLike != null) {
            if (existingLike.getVoteType() == voteType) {
                // 同类型 -> 取消投票
                if (voteType == VoteType.UP) {
                    commentRepository.decrementLikeCount(id);
                }
                userLikeRepository.delete(existingLike);
            } else {
                // 不同类型 -> 切换投票
                if (voteType == VoteType.UP) {
                    commentRepository.incrementLikeCount(id);
                } else {
                    commentRepository.decrementLikeCount(id);
                }
                existingLike.setVoteType(voteType);
                userLikeRepository.save(existingLike);
            }
        } else {
            UserLike like = new UserLike(); like.setUserId(userId); like.setTargetType(TargetType.COMMENT); like.setTargetId(id); like.setVoteType(voteType);
            try {
                userLikeRepository.save(like);
                if (voteType == VoteType.UP) {
                    commentRepository.incrementLikeCount(id);
                }
            } catch (DataIntegrityViolationException e) {
                // 并发请求已创建，不修改计数
            }
        }
        // 重新获取最新的计数
        comment = commentRepository.findById(id).orElseThrow();
        UserLike afterVote = userLikeRepository.findByUserIdAndTargetTypeAndTargetId(userId, TargetType.COMMENT, id);
        result.put("userVote", afterVote != null ? afterVote.getVoteType().name() : null);
        result.put("liked", afterVote != null && afterVote.getVoteType() == VoteType.UP);
        result.put("upCount", comment.getLikeCount());
        result.put("downCount", userLikeRepository.countByTargetTypeAndTargetIdAndVoteType(TargetType.COMMENT, id, VoteType.DOWN));
        return result;
    }

    /** 向后兼容：点赞评论（等同于 UP vote） */
    @Transactional
    @PostMapping("/comments/{id}/like")
    public Map<String, Object> likeComment(@PathVariable Integer id, HttpServletRequest request) {
        Map<String, String> body = new HashMap<>();
        body.put("voteType", "UP");
        return voteComment(id, body, request);
    }

    private Message createMessage(Integer recipientUserId, Integer senderUserId, int category, MessageType type,
                                Integer postId, Integer commentId, String action) {
        if (senderUserId != null && senderUserId.equals(recipientUserId)) return null;
        // F85: 检查接收者的通知偏好
        User recipient = userRepository.findById(recipientUserId).orElse(null);
        if (recipient != null) {
            if ((type == MessageType.REPLY || type == MessageType.MENTION) && Boolean.FALSE.equals(recipient.getNotifyOnReply())) return null;
            if (type == MessageType.LIKE && Boolean.FALSE.equals(recipient.getNotifyOnLike())) return null;
        }
        String displayName = "用户" + senderUserId;
        if (senderUserId != null) {
            User u = userRepository.findById(senderUserId).orElse(null);
            if (u != null) displayName = u.getAccount();
        }
        Message msg = new Message();
        msg.setRecipientUserId(recipientUserId);
        msg.setSenderUserId(category);
        msg.setType(type);
        msg.setPostId(postId);
        msg.setCommentId(commentId);
        msg.setContent(displayName + " " + action);
        messageRepository.save(msg);
        return msg;
    }

    private static final java.util.Set<String> ALLOWED_EXTENSIONS = java.util.Set.of(".jpg", ".jpeg", ".png", ".gif", ".webp");
    private static final java.util.Set<String> ALLOWED_CONTENT_TYPES = java.util.Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp");
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5MB

    /** 上传图片（需登录） */
    @PostMapping("/upload")
    public Map<String, Object> uploadFile(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        requireLogin(request);
        Map<String, Object> result = new HashMap<>();
        try {
            if (file.isEmpty()) {
                result.put("success", false);
                result.put("message", "文件为空");
                return result;
            }
            if (file.getSize() > MAX_FILE_SIZE) {
                result.put("success", false);
                result.put("message", "文件大小不能超过 5MB");
                return result;
            }
            // Content-Type 白名单校验（防御伪造扩展名绕过）
            String contentType = file.getContentType();
            if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
                result.put("success", false);
                result.put("message", "不支持的文件类型，仅允许图片格式（PNG/JPEG/GIF/WebP）");
                return result;
            }
            String ext = file.getOriginalFilename() != null &&
                    file.getOriginalFilename().contains(".") ?
                    file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf(".")).toLowerCase() : "";
            if (!ALLOWED_EXTENSIONS.contains(ext)) {
                result.put("success", false);
                result.put("message", "不支持的文件类型，仅允许图片格式");
                return result;
            }
            String filename = UUID.randomUUID().toString().substring(0, 8) + ext;
            Path uploadPath = Paths.get(uploadDir, "posts");
            if (!Files.exists(uploadPath)) Files.createDirectories(uploadPath);
            Path filePath = uploadPath.resolve(filename);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
            String url = "/uploads/posts/" + filename;
            result.put("success", true);
            result.put("url", url);
            result.put("filename", file.getOriginalFilename());
            return result;
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "上传失败");
            return result;
        }
    }

    private Integer requireLogin(HttpServletRequest request) {
        Integer userId = (Integer) request.getAttribute("currentUserId");
        if (userId == null)
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录");
        return userId;
    }

    /** 尝试从JWT获取userId，未登录返回null（用于公开查询的投票/屏蔽状态） */
    private Integer tryGetUserId(HttpServletRequest request) {
        try { return (Integer) request.getAttribute("currentUserId"); }
        catch (Exception e) { return null; }
    }
}
