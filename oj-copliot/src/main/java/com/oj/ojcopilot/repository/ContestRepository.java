package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Contest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContestRepository extends JpaRepository<Contest, Integer> {
    Page<Contest> findAllByOrderByStartTimeDesc(Pageable pageable);
}
