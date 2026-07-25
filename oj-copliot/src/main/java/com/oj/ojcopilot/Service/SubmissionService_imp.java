package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.repository.ProblemRepository;
import com.oj.ojcopilot.repository.SubmissionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SubmissionService_imp implements SubmissionService {
    @Autowired
    private SubmissionRepository submissionRepository;
    @Autowired
    private ProblemRepository problemRepository;

    @Override
    @org.springframework.transaction.annotation.Transactional
    public Object submit(Submission submission) {
        // H15: 输入验证 — 代码长度上限 + 语言白名单
        if (submission.getCode() == null || submission.getCode().isBlank()) {
            return java.util.Map.of("code", 400, "message", "代码不能为空");
        }
        if (submission.getCode().length() > 65536) {
            return java.util.Map.of("code", 400, "message", "代码长度超过限制（最大 65536 字符）");
        }
        if (submission.getLanguage() == null) {
            return java.util.Map.of("code", 400, "message", "请选择编程语言");
        }
        Problem problem = problemRepository.findById(submission.getProblemId()).orElse(null);
        if (problem == null) {
            return "Problem not found";
        }
        Submission saved = submissionRepository.save(submission);
        // 判题统一由 RabbitMQ Consumer 异步执行，不在 HTTP 线程中同步调用
        return saved;
    }

    @Override
    public Submission findByid(Integer id) {
        return submissionRepository.findById(id).orElse(null);
    }

    @Override
    public List<Submission> findmyAll(Integer userId) {
        return submissionRepository.findByUserIdOrderBySubmitTimeDesc(userId);
    }
}
