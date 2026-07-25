package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Feedback;
import com.oj.ojcopilot.pojo.FeedbackStatus;
import com.oj.ojcopilot.pojo.FeedbackVisibility;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FeedbackRepository extends JpaRepository<Feedback, Integer> {
    Page<Feedback> findByStatusOrderByCreateTimeDesc(FeedbackStatus status, Pageable pageable);
    Page<Feedback> findAllByOrderByCreateTimeDesc(Pageable pageable);
    Page<Feedback> findByVisibilityOrderByCreateTimeDesc(FeedbackVisibility visibility, Pageable pageable);
}
