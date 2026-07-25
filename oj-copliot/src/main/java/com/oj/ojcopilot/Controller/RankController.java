package com.oj.ojcopilot.Controller;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/rank")
public class RankController {
    @PersistenceContext
    private EntityManager entityManager;

    private static final Logger logger = LoggerFactory.getLogger(RankController.class);

    @GetMapping("/list")
    @Cacheable("rankList")
    public Map<String, Object> getRankings(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        boolean hasKeyword = keyword != null && !keyword.trim().isEmpty();
        boolean isNumericId = false;
        int numericId = 0;
        if (hasKeyword) {
            try {
                numericId = Integer.parseInt(keyword.trim());
                isNumericId = true;
            } catch (NumberFormatException e) { logger.debug("Keyword is not numeric ID: {}", keyword); }
        }

        // 构建参数化 WHERE 子句
        String where;
        String rankFilter = " WHERE u.hide_from_rank = 0";
        if (isNumericId) {
            where = rankFilter + " AND (u.id = ?1 OR u.account LIKE ?2)";
        } else if (hasKeyword) {
            where = rankFilter + " AND u.account LIKE ?1";
        } else {
            where = rankFilter;
        }

        // 总人数
        String countSql = "SELECT COUNT(*) FROM user u" + where;
        Query countQuery = entityManager.createNativeQuery(countSql);
        if (isNumericId) {
            countQuery.setParameter(1, numericId);
            countQuery.setParameter(2, "%" + keyword.trim() + "%");
        } else if (hasKeyword) {
            countQuery.setParameter(1, "%" + keyword.trim() + "%");
        }
        long total = ((Number) countQuery.getSingleResult()).longValue();

        // 分页查询
        String sql = "SELECT u.id, u.account, u.avatar, " +
                     "COALESCE(SUM(CASE WHEN s.status = 'AC' THEN 1 ELSE 0 END), 0) as acCount, " +
                     "COUNT(s.id) as totalSubs " +
                     "FROM user u " +
                     "LEFT JOIN submission s ON u.id = s.user_id " +
                     where +
                     " GROUP BY u.id, u.account, u.avatar " +
                     "ORDER BY acCount DESC, totalSubs ASC";
        Query query = entityManager.createNativeQuery(sql);
        if (isNumericId) {
            query.setParameter(1, numericId);
            query.setParameter(2, "%" + keyword.trim() + "%");
        } else if (hasKeyword) {
            query.setParameter(1, "%" + keyword.trim() + "%");
        }
        query.setFirstResult((page - 1) * size);
        query.setMaxResults(size);
        List<Object[]> rows = query.getResultList();
        List<Map<String, Object>> list = new ArrayList<>();
        int startRank = (page - 1) * size + 1;
        for (int i = 0; i < rows.size(); i++) {
            Object[] row = rows.get(i);
            Map<String, Object> item = new HashMap<>();
            item.put("rank", startRank + i);
            item.put("userId", row[0]);
            item.put("account", row[1]);
            item.put("avatar", row[2]);
            item.put("acCount", row[3]);
            item.put("totalSubmissions", row[4]);
            Integer ac = ((Number) row[3]).intValue();
            Integer totalSubs = ((Number) row[4]).intValue();
            item.put("passRate", totalSubs > 0 ? Math.round((double) ac / totalSubs * 100) : 0);
            list.add(item);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("page", page);
        result.put("size", size);
        return result;
    }
}
