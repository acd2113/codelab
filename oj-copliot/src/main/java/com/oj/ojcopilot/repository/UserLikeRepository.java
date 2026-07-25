package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.TargetType;
import com.oj.ojcopilot.pojo.UserLike;
import com.oj.ojcopilot.pojo.VoteType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface UserLikeRepository extends JpaRepository<UserLike, Integer> {
    UserLike findByUserIdAndTargetTypeAndTargetId(Integer userId, TargetType targetType, Integer targetId);
    boolean existsByUserIdAndTargetTypeAndTargetId(Integer userId, TargetType targetType, Integer targetId);
    UserLike findByUserIdAndTargetTypeAndTargetIdAndVoteType(Integer userId, TargetType targetType, Integer targetId, VoteType voteType);
    boolean existsByUserIdAndTargetTypeAndTargetIdAndVoteType(Integer userId, TargetType targetType, Integer targetId, VoteType voteType);
    @Modifying
    @Transactional
    void deleteByUserIdAndTargetTypeAndTargetId(Integer userId, TargetType targetType, Integer targetId);
    int countByTargetTypeAndTargetId(TargetType targetType, Integer targetId);
    int countByTargetTypeAndTargetIdAndVoteType(TargetType targetType, Integer targetId, VoteType voteType);
    @Modifying
    @Transactional
    void deleteByTargetTypeAndTargetId(TargetType targetType, Integer targetId);
}
