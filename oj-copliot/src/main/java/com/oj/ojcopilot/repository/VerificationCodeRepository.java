package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.VerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Integer> {
    Optional<VerificationCode> findTopByEmailAndUsedFalseOrderByExpireTimeDesc(String email);
    @Transactional
    void deleteByExpireTimeBefore(LocalDateTime time);
}
