package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.enums.ActionType;
import com.oj.ojcopilot.enums.OperationTargetType;
import com.oj.ojcopilot.pojo.OperationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OperationLogRepository extends JpaRepository<OperationLog, Long> {
    Page<OperationLog> findAllByOrderByCreateTimeDesc(Pageable pageable);
    Page<OperationLog> findByAdminAccountContainingIgnoreCaseOrderByCreateTimeDesc(String account, Pageable pageable);
    Page<OperationLog> findByTargetTypeOrderByCreateTimeDesc(OperationTargetType targetType, Pageable pageable);
    Page<OperationLog> findByAdminAccountContainingIgnoreCaseAndTargetTypeOrderByCreateTimeDesc(String account, OperationTargetType targetType, Pageable pageable);
    Page<OperationLog> findByUserAccountContainingIgnoreCaseOrderByCreateTimeDesc(String account, Pageable pageable);
    Page<OperationLog> findByUserAccountContainingIgnoreCaseAndTargetTypeOrderByCreateTimeDesc(String account, OperationTargetType targetType, Pageable pageable);

    /** F89: 按action和时间范围查询日志 */
    List<OperationLog> findByActionAndCreateTimeAfterOrderByCreateTimeDesc(ActionType action, LocalDateTime since);

    /** F89: 按action、targetType和时间范围查询日志 */
    List<OperationLog> findByActionAndTargetTypeAndCreateTimeAfterOrderByCreateTimeDesc(ActionType action, OperationTargetType targetType, LocalDateTime since);

    /** 统计指定时间后的独立访客数（按IP去重） */
    @Query("SELECT COUNT(DISTINCT l.ipAddress) FROM OperationLog l WHERE l.action = :action AND l.createTime >= :since")
    long countDistinctIpByActionAndCreateTimeAfter(@Param("action") ActionType action, @Param("since") LocalDateTime since);

    /** 统计指定action的全部独立访客数（按IP去重） */
    @Query("SELECT COUNT(DISTINCT l.ipAddress) FROM OperationLog l WHERE l.action = :action")
    long countDistinctIpByAction(@Param("action") ActionType action);

    /** 统计指定action的记录总数 */
    long countByAction(ActionType action);

    /** 删除指定时间之前的操作日志 */
    void deleteByCreateTimeBefore(LocalDateTime before);
}
