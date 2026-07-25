package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ContestAnnouncement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface ContestAnnouncementRepository extends JpaRepository<ContestAnnouncement, Integer> {
    List<ContestAnnouncement> findByContestIdOrderByCreateTimeDesc(Integer contestId);
    @Modifying
    @Transactional
    void deleteByContestId(Integer contestId);
}
