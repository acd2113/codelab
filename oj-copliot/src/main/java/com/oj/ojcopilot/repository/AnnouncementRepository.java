package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AnnouncementRepository extends JpaRepository<Announcement, Integer> {
    Optional<Announcement> findTopByOrderByUpdatedAtDesc();

    /** 查询到达发布时间的定时公告 */
    List<Announcement> findByStatusAndScheduledPublishTimeBefore(String status, LocalDateTime now);
}
