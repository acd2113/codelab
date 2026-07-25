package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.ContestRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

@Repository
public interface ContestRegistrationRepository extends JpaRepository<ContestRegistration, Integer> {
    Optional<ContestRegistration> findByUserIdAndContestId(Integer userId, Integer contestId);
    boolean existsByUserIdAndContestId(Integer userId, Integer contestId);
    long countByContestId(Integer contestId);
    @Transactional
    void deleteByUserIdAndContestId(Integer userId, Integer contestId);
    @Transactional
    void deleteByContestId(Integer contestId);
    java.util.List<ContestRegistration> findByContestId(Integer contestId);
    java.util.List<ContestRegistration> findByUserId(Integer userId);
}
