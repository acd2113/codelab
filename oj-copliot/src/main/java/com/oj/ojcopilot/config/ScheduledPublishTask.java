package com.oj.ojcopilot.config;

import com.oj.ojcopilot.pojo.Announcement;
import com.oj.ojcopilot.pojo.Article;
import com.oj.ojcopilot.pojo.ArticleStatus;
import com.oj.ojcopilot.repository.AnnouncementRepository;
import com.oj.ojcopilot.repository.ArticleRepository;
import com.oj.ojcopilot.repository.OperationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时发布任务
 * 每分钟扫描一次，将到达发布时间的定时文章和定时公告改为已发布状态
 */
@Component
@EnableScheduling
public class ScheduledPublishTask {

    private static final Logger logger = LoggerFactory.getLogger(ScheduledPublishTask.class);

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private OperationLogRepository operationLogRepository;

    /** 每分钟检查一次，将到期定时文章改为已发布 */
    @Scheduled(fixedRate = 60000)
    public void publishScheduledArticles() {
        try {
            List<Article> scheduled = articleRepository
                .findByStatusAndScheduledPublishTimeBefore(ArticleStatus.SCHEDULED, LocalDateTime.now());
            if (!scheduled.isEmpty()) {
                for (Article a : scheduled) {
                    a.setStatus(ArticleStatus.PUBLISHED);
                    articleRepository.save(a);
                    logger.info("定时发布文章: id={}, title={}", a.getId(), a.getTitle());
                }
            }
        } catch (Exception e) {
            logger.error("定时发布文章任务执行失败", e);
        }
    }

    /** 每分钟检查一次，将到期定时公告改为已发布 */
    @Scheduled(fixedRate = 60000)
    public void publishScheduledAnnouncements() {
        try {
            List<Announcement> scheduled = announcementRepository
                .findByStatusAndScheduledPublishTimeBefore("SCHEDULED", LocalDateTime.now());
            if (scheduled.isEmpty()) return;
            for (Announcement a : scheduled) {
                a.setStatus("PUBLISHED");
                announcementRepository.save(a);
                logger.info("定时发布公告: id={}, title={}", a.getId(), a.getTitle());
            }
        } catch (Exception e) {
            logger.error("定时发布公告任务执行失败", e);
        }
    }

    /** 每天凌晨3点清理7天前的操作日志 */
    @Scheduled(cron = "0 0 3 * * *")
    public void cleanOldOperationLogs() {
        try {
            LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
            operationLogRepository.deleteByCreateTimeBefore(sevenDaysAgo);
            logger.info("已清理 {} 之前的操作日志", sevenDaysAgo.toLocalDate());
        } catch (Exception e) {
            logger.error("清理操作日志失败", e);
        }
    }
}
