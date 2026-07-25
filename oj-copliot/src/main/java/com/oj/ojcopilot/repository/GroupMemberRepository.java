package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.GroupMember;
import com.oj.ojcopilot.pojo.GroupMemberRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMember, Integer> {

    /** 查组成员 */
    List<GroupMember> findByGroupIdOrderByCreateTimeAsc(Integer groupId);

    /** 查用户在某组的成员记录 */
    Optional<GroupMember> findByGroupIdAndUserId(Integer groupId, Integer userId);

    /** 判断用户是否在某组 */
    boolean existsByGroupIdAndUserId(Integer groupId, Integer userId);

    /** 删除某组所有成员 */
    @org.springframework.transaction.annotation.Transactional
    void deleteByGroupId(Integer groupId);

    /** 获取组成员的所有userId */
    @Query("SELECT gm.userId FROM GroupMember gm WHERE gm.groupId = :groupId")
    List<Integer> findUserIdsByGroupId(@Param("groupId") Integer groupId);

    /** 获取用户所属的组ID列表 */
    @Query("SELECT gm.groupId FROM GroupMember gm WHERE gm.userId = :userId")
    List<Integer> findGroupIdsByUserId(@Param("userId") Integer userId);
}
