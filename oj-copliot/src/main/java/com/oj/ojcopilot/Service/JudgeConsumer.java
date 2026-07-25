package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.config.RabbitMQConfig;
import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.repository.ProblemRepository;
import com.oj.ojcopilot.repository.SubmissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Component;

@Component
public class JudgeConsumer {

    private static final Logger logger = LoggerFactory.getLogger(JudgeConsumer.class);

    @Autowired
    private SubmissionRepository submissionRepository;

    @Autowired
    private ProblemRepository problemRepository;

    @Autowired
    private JudgeService judgeService;

    @Autowired
    private WsPushService wsPushService;

    @RabbitListener(queues = RabbitMQConfig.JUDGE_QUEUE)
    @CacheEvict(value = {"homeStats", "rankList"}, allEntries = true)
    public void handleJudge(String submissionIdStr) {
        doJudge(submissionIdStr);
    }

    @RabbitListener(queues = RabbitMQConfig.JUDGE_PRIORITY_QUEUE)
    @CacheEvict(value = {"homeStats", "rankList"}, allEntries = true)
    public void handlePriorityJudge(String submissionIdStr) {
        logger.info("JudgeConsumer 从优先队列获取提交: {}", submissionIdStr);
        doJudge(submissionIdStr);
    }

    private void doJudge(String submissionIdStr) {
        try {
            Integer submissionId = Integer.valueOf(submissionIdStr);

            Submission submission = submissionRepository.findById(submissionId).orElse(null);
            if (submission == null) {
                logger.warn("JudgeConsumer: submissionId={} 对应的提交不存在，消息被丢弃", submissionId);
                return;
            }

            Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
            if (problem == null) {
                logger.warn("JudgeConsumer: submissionId={}, problemId={} 对应的题目不存在", submissionId, submission.getProblemId());
                submission.setStatus(SubmissionStatus.RE);
                submission.setErrorInfo("题目不存在");
                submissionRepository.save(submission);
                wsPushService.pushJudgeResult(submission);
                return;
            }

            judgeService.judge(problem, submission);
            submissionRepository.saveAndFlush(submission);
            wsPushService.pushJudgeResult(submission);
        } catch (Exception e) {
            logger.error("JudgeConsumer 判题异常 submissionId={}: {}", submissionIdStr, e.getMessage(), e);
            try {
                Integer sid = Integer.valueOf(submissionIdStr);
                submissionRepository.findById(sid).ifPresent(s -> {
                    s.setStatus(SubmissionStatus.SYSTEM_ERROR);
                    s.setErrorInfo("判题服务异常");
                    submissionRepository.save(s);
                    wsPushService.pushJudgeResult(s);
                });
            } catch (Exception inner) {
                logger.error("JudgeConsumer 无法更新 submission 状态: {}", submissionIdStr, inner);
            }
        }
    }

    @RabbitListener(queues = RabbitMQConfig.DLQ_QUEUE)
    public void handleDeadLetter(String submissionIdStr) {
        try {
            Integer submissionId = Integer.valueOf(submissionIdStr);
            var submission = submissionRepository.findById(submissionId).orElse(null);
            if (submission != null) {
                submission.setStatus(SubmissionStatus.SYSTEM_ERROR);
                submissionRepository.save(submission);
                wsPushService.pushJudgeResult(submission);
                logger.error("判题消息进入死信队列，submissionId={} 已标记为SYSTEM_ERROR", submissionId);
            } else {
                logger.error("死信队列收到无效submissionId: {}", submissionIdStr);
            }
        } catch (Exception e) {
            logger.error("处理死信消息失败: {}", submissionIdStr, e);
        }
    }
}
