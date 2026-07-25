package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Submission;

import java.util.List;

public interface SubmissionService {
    public Object submit(Submission submission);
    public Submission findByid(Integer id);

    public List<Submission> findmyAll(Integer userId);
}
