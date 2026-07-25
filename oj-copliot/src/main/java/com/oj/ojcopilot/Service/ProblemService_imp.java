package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.ProblemVersion;
import com.oj.ojcopilot.pojo.Submission;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.pojo.Tag;
import com.oj.ojcopilot.repository.ProblemRepository;
import com.oj.ojcopilot.repository.ProblemVersionRepository;
import com.oj.ojcopilot.repository.TagRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import com.oj.ojcopilot.repository.SubmissionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProblemService_imp implements ProblemService {
    @Autowired private ProblemRepository problemRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private ProblemVersionRepository problemVersionRepository;
    @Autowired private TagRepository tagRepository;

    @Override
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    @org.springframework.transaction.annotation.Transactional
    public String createProblem(Problem problem) {
        Problem p = problemRepository.findByTitle(problem.getTitle());
        if (p != null) {
            return "题目标题重复";
        }
        problemRepository.save(problem);
        return "题目创建成功";
    }

    @Override
    @Cacheable("problemList")
    public List<Problem> findAll() {
        return problemRepository.findAll();
    }

    @Override
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    @org.springframework.transaction.annotation.Transactional
    public String delete(Integer id) {
        Problem p = problemRepository.findById(id).orElse(null);
        if (p != null) {
            problemRepository.delete(p);
            return "删除成功";
        }
        return "该题目不存在";
    }

    @Override
    @CacheEvict(value = {"problemList", "problemTags"}, allEntries = true)
    @org.springframework.transaction.annotation.Transactional
    public String updateProblem(Problem problem) {
        Problem existing = problemRepository.findById(problem.getId()).orElse(null);
        if (existing == null) return "没有这道题目";
        if (problem.getTitle() != null) existing.setTitle(problem.getTitle());
        if (problem.getDescription() != null) existing.setDescription(problem.getDescription());
        if (problem.getInputDesc() != null) existing.setInputDesc(problem.getInputDesc());
        if (problem.getOutputDesc() != null) existing.setOutputDesc(problem.getOutputDesc());
        if (problem.getTimeLimit() != null) existing.setTimeLimit(problem.getTimeLimit());
        if (problem.getMemoryLimit() != null) existing.setMemoryLimit(problem.getMemoryLimit());
        if (problem.getDifficulty() != null) existing.setDifficulty(problem.getDifficulty());
        if (problem.getTags() != null) existing.setTags(problem.getTags());
        problemRepository.save(existing);
        return "更新成功";
    }

    @Override
    public Problem findByid(Integer id) {
        return problemRepository.findById(id).orElse(null);
    }

    @Override
    public List<Problem> findByUserId(Integer userId) {
        return problemRepository.findByUserIdOrderByCreateTimeDesc(userId);
    }

    @Override
    @Cacheable("problemTags")
    public List<String> findAllTags() {
        // 优先从Tag表获取（F41：标签体系）
        List<Tag> tagEntities = tagRepository.findAllByOrderByCategoryAscNameAsc();
        Set<String> tagSet = new LinkedHashSet<>();
        for (Tag t : tagEntities) {
            tagSet.add(t.getName());
        }
        // C5: 从Problem表提取去重标签（替代全表加载）
        List<String> distinctTags = problemRepository.findDistinctTags();
        tagSet.addAll(distinctTags);
        return new ArrayList<>(tagSet);
    }

    @Override
    public int passrate(Integer problemId) {
        // C5: 使用 DISTINCT COUNT 替代全表加载
        long total = submissionRepository.countDistinctUserByProblemId(problemId);
        if (total == 0) return 0;
        long ac = submissionRepository.countDistinctUserByProblemIdAndStatus(problemId, SubmissionStatus.AC);
        return (int) ((ac * 100) / total);
    }

    @Override
    public List<Problem> search(String keyword) {
        if (keyword == null || keyword.isBlank()) return problemRepository.findAll();
        return problemRepository.searchFulltext(keyword);
    }

    // ==================== 版本管理 ====================

    @Override
    @Transactional
    public ProblemVersion createVersion(Problem problem) {
        ProblemVersion v = new ProblemVersion();
        v.setProblemId(problem.getId());
        v.setTitle(problem.getTitle());
        v.setDescription(problem.getDescription());
        v.setInputDesc(problem.getInputDesc());
        v.setOutputDesc(problem.getOutputDesc());
        v.setTimeLimit(problem.getTimeLimit());
        v.setMemoryLimit(problem.getMemoryLimit());
        v.setDifficulty(problem.getDifficulty());
        v.setTags(problem.getTags());
        v.setConstraints(problem.getConstraints());
        var pageable = PageRequest.of(0, 1);
        var versions = problemVersionRepository.findByProblemIdOrderByVersionDesc(problem.getId(), pageable);
        int nextVersion = versions.isEmpty() ? 1 : versions.getContent().get(0).getVersion() + 1;
        v.setVersion(nextVersion);
        ProblemVersion saved = problemVersionRepository.save(v);
        // 保留最近 5 个版本
        var allVersions = problemVersionRepository.findByProblemIdOrderByVersionDesc(
            problem.getId(), PageRequest.of(0, 5));
        if (allVersions.getNumberOfElements() >= 5) {
            List<Integer> keepIds = allVersions.getContent().stream()
                .map(ProblemVersion::getId).collect(Collectors.toList());
            problemVersionRepository.deleteOldVersions(problem.getId(), keepIds);
        }
        return saved;
    }

    @Override
    public List<ProblemVersion> getVersions(Integer problemId, int limit) {
        return problemVersionRepository.findByProblemIdOrderByVersionDesc(
            problemId, PageRequest.of(0, limit)).getContent();
    }

    @Override
    public ProblemVersion getVersion(Integer versionId, Integer problemId) {
        return problemVersionRepository.findById(versionId).orElse(null);
    }

    @Override
    @Transactional
    public Problem restoreVersion(Integer versionId, Integer problemId) {
        ProblemVersion v = getVersion(versionId, problemId);
        if (v == null) return null;
        Problem p = problemRepository.findById(problemId).orElse(null);
        if (p == null) return null;
        p.setTitle(v.getTitle());
        p.setDescription(v.getDescription());
        p.setInputDesc(v.getInputDesc());
        p.setOutputDesc(v.getOutputDesc());
        p.setTimeLimit(v.getTimeLimit());
        p.setMemoryLimit(v.getMemoryLimit());
        p.setDifficulty(v.getDifficulty());
        p.setTags(v.getTags());
        p.setConstraints(v.getConstraints());
        return problemRepository.save(p);
    }
}
