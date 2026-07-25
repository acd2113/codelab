package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Admin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdminRepository extends JpaRepository<Admin, Integer> {
    Admin findByAccount(String account);
}
