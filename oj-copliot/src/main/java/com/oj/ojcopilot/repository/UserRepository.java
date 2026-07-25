package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User, Integer> {
    User findByAccount(String account);
    User findByEmail(String email);
    User findByPhone(String phone);
    List<User> findByAccountContainingOrEmailContaining(String account, String email);
    Page<User> findByAccountContainingOrEmailContaining(String account, String email, Pageable pageable);
    long countByCreateTimeAfter(LocalDateTime dateTime);
    User findByApiKey(String apiKey);
}
