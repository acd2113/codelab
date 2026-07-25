package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.pojo.Announcement;
import com.oj.ojcopilot.pojo.Problem;
import com.oj.ojcopilot.pojo.SubmissionStatus;
import com.oj.ojcopilot.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/home")
public class HomeController {

    @Autowired private UserRepository userRepository;
    @Autowired private ProblemRepository problemRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private AnnouncementRepository announcementRepository;

    @GetMapping("/stats")
    @Cacheable("homeStats")
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userRepository.count());
        stats.put("totalProblems", problemRepository.count());
        stats.put("totalSubmissions", submissionRepository.count());
        stats.put("acceptedCount", submissionRepository.countByStatus(SubmissionStatus.AC));
        return stats;
    }

    @GetMapping("/announcement")
    @Cacheable("announcement")
    public Announcement getAnnouncement() {
        return announcementRepository.findTopByOrderByUpdatedAtDesc().orElse(null);
    }

    @GetMapping("/random")
    public Map<String, Integer> randomProblem() {
        List<Integer> ids = problemRepository.findAllIds();
        if (ids.isEmpty()) return Map.of("id", 0);
        Random rand = new Random();
        return Map.of("id", ids.get(rand.nextInt(ids.size())));
    }

    @GetMapping("/hot-problems")
    @Cacheable("hotProblems")
    public List<Map<String, Object>> hotProblems() {
        // H-RES-3: 单次聚合查询替代 findAll() + N次 findByProblemId（消除N+1全表扫描）
        List<Object[]> stats = submissionRepository.countByProblemAggregated();
        Map<Integer, long[]> statMap = new java.util.HashMap<>();
        for (Object[] row : stats) {
            Integer pid = ((Number) row[0]).intValue();
            long total = ((Number) row[1]).longValue();
            long ac = row[2] != null ? ((Number) row[2]).longValue() : 0;
            statMap.put(pid, new long[]{total, ac});
        }
        // 只加载有提交记录的题目
        List<Integer> problemIds = new java.util.ArrayList<>(statMap.keySet());
        if (problemIds.isEmpty()) return List.of();
        List<Problem> problems = problemRepository.findAllById(problemIds);
        return problems.stream().map(p -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", p.getId());
            m.put("title", p.getTitle());
            m.put("difficulty", p.getDifficulty());
            m.put("tags", p.getTags());
            m.put("timeLimit", p.getTimeLimit());
            m.put("memoryLimit", p.getMemoryLimit());
            long[] s = statMap.get(p.getId());
            long total = s != null ? s[0] : 0;
            long ac = s != null ? s[1] : 0;
            int rate = total > 0 ? (int)(ac * 100 / total) : 0;
            m.put("passRate", rate);
            m.put("totalSubs", total);
            return m;
        })
        .sorted((a, b) -> Integer.compare((int)b.get("passRate"), (int)a.get("passRate")))
        .limit(8)
        .collect(Collectors.toList());
    }
}
