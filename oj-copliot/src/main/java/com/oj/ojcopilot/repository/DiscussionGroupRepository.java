package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.DiscussionGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface DiscussionGroupRepository extends JpaRepository<DiscussionGroup, Integer> {

    /** 查用户所属所有组（通过 group_member 关联） */
    @Query("SELECT g FROM DiscussionGroup g WHERE g.id IN " +
           "(SELECT gm.groupId FROM GroupMember gm WHERE gm.userId = :userId) " +
           "ORDER BY g.createTime DESC")
    List<DiscussionGroup> findByUserId(@Param("userId") Integer userId);

    /** 查用户创建的所有组 */
    List<DiscussionGroup> findByOwnerUserIdOrderByCreateTimeDesc(Integer ownerUserId);
}
