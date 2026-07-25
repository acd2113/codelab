package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.SysConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface SysConfigRepository extends JpaRepository<SysConfig, Integer> {
    Optional<SysConfig> findByConfigKey(String configKey);
}
