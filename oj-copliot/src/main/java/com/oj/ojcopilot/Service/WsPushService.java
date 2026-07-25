package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Submission;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class WsPushService {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /** 判题完成 → 推送给提交者（不包含 code / errorInfo 等敏感字段） */
    public void pushJudgeResult(Submission submission) {
        String dest = "/queue/judge-result";
        Map<String, Object> safe = new HashMap<>();
        safe.put("id", submission.getId());
        safe.put("problemId", submission.getProblemId());
        safe.put("contestId", submission.getContestId());
        safe.put("userId", submission.getUserId());
        safe.put("language", submission.getLanguage());
        safe.put("status", submission.getStatus());
        safe.put("judgedCases", submission.getJudgedCases());
        safe.put("totalCases", submission.getTotalCases());
        safe.put("testCaseResult", submission.getTestCaseResult());
        safe.put("totalTime", submission.getTotalTime());
        safe.put("usedMemory", submission.getUsedMemory());
        safe.put("submitTime", submission.getSubmitTime());
        safe.put("score", submission.getScore());
        messagingTemplate.convertAndSendToUser(
                String.valueOf(submission.getUserId()), dest, safe);
    }

    /** 新消息通知 → 推送给接收者 */
    public void pushNotification(Integer userId, String type, Map<String, Object> data) {
        messagingTemplate.convertAndSendToUser(
                String.valueOf(userId), "/queue/notification", data);
    }

    /** 比赛排名更新 → 广播给比赛房间 */
    public void pushContestRanking(Integer contestId, Object rankingData) {
        messagingTemplate.convertAndSend(
                "/topic/contest/" + contestId + "/ranking", rankingData);
    }
}
