package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.ProblemVersion;
import java.util.List;

public interface ProblemService {
    String createProblem(Problem problem);
    List<Problem> findAll();
    String delete(Integer id);
    String updateProblem(Problem problem);
    Problem findByid(Integer id);
    List<Problem> findByUserId(Integer userId);
    List<String> findAllTags();
    int passrate(Integer problemId);
    List<Problem> search(String keyword);

    // 版本管理
    ProblemVersion createVersion(Problem problem);
    List<ProblemVersion> getVersions(Integer problemId, int limit);
    ProblemVersion getVersion(Integer versionId, Integer problemId);
    Problem restoreVersion(Integer versionId, Integer problemId);
}
