package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Report;
import com.oj.ojcopilot.pojo.ReportStatus;
import com.oj.ojcopilot.pojo.TargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ReportRepository extends JpaRepository<Report, Integer> {
    Page<Report> findAllByOrderByCreateTimeDesc(Pageable pageable);
    Page<Report> findByStatusOrderByCreateTimeDesc(ReportStatus status, Pageable pageable);
    Page<Report> findByReporterUserIdOrderByCreateTimeDesc(Integer reporterUserId, Pageable pageable);
    Report findTopByReporterUserIdAndTargetTypeAndTargetIdOrderByCreateTimeDesc(
            Integer reporterUserId, TargetType targetType, Integer targetId);
}
