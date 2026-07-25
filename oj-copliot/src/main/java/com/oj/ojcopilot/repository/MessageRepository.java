package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Message;
import com.oj.ojcopilot.pojo.MessageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Integer> {

    Page<Message> findByRecipientUserIdAndSenderUserIdOrderByCreateTimeDesc(
            Integer recipientUserId, Integer senderUserId, Pageable pageable);

    Page<Message> findByRecipientUserIdOrderByCreateTimeDesc(
            Integer recipientUserId, Pageable pageable);

    int countByRecipientUserIdAndIsReadAndSenderUserId(Integer recipientUserId, Boolean isRead, Integer senderUserId);

    int countByRecipientUserIdAndIsRead(Integer recipientUserId, Boolean isRead);

    @Modifying
    @Transactional
    @Query("UPDATE Message m SET m.isRead = true WHERE m.recipientUserId = :userId AND m.senderUserId = :senderUserId")
    int markAllReadBySender(@Param("userId") Integer userId, @Param("senderUserId") Integer senderUserId);

    @Modifying
    @Transactional
    @Query("UPDATE Message m SET m.isRead = true WHERE m.recipientUserId = :userId AND m.type = :type")
    int markAllPrivateRead(@Param("userId") Integer userId, @Param("type") MessageType type);

    // Private messages to a recipient from real users (senderUserId > 0)
    Page<Message> findByRecipientUserIdAndSenderUserIdGreaterThanOrderByCreateTimeDesc(
            Integer recipientUserId, Integer senderUserIdGreaterThan, Pageable pageable);

    // Private messages sent by a user to real users (recipientUserId > 0)
    Page<Message> findBySenderUserIdAndRecipientUserIdGreaterThanOrderByCreateTimeDesc(
            Integer senderUserId, Integer recipientUserIdGreaterThan, Pageable pageable);

    // Bidirectional conversation between two users (no pagination — legacy, for small chats)
    @Query("SELECT m FROM Message m WHERE " +
           "(m.recipientUserId = :userId1 AND m.senderUserId = :userId2) OR " +
           "(m.recipientUserId = :userId2 AND m.senderUserId = :userId1) " +
           "ORDER BY m.createTime ASC")
    List<Message> findConversation(@Param("userId1") Integer userId1, @Param("userId2") Integer userId2);

    // Bidirectional conversation with pagination (DESC for newest-first)
    @Query("SELECT m FROM Message m WHERE " +
           "(m.recipientUserId = :userId1 AND m.senderUserId = :userId2) OR " +
           "(m.recipientUserId = :userId2 AND m.senderUserId = :userId1) " +
           "ORDER BY m.createTime DESC")
    Page<Message> findConversationPaged(@Param("userId1") Integer userId1, @Param("userId2") Integer userId2,
                                        Pageable pageable);

    // Latest message per PRIVATE_MSG conversation pair, with pagination.
    // Uses native SQL with LEAST/GREATEST to normalize unordered user-id pairs,
    // then GROUP BY + MAX(id) to pick the latest message for each pair.
    @Query(value =
        "SELECT * FROM message m INNER JOIN (" +
        "  SELECT LEAST(sender_user_id, recipient_user_id) AS u1," +
        "         GREATEST(sender_user_id, recipient_user_id) AS u2," +
        "         MAX(id) AS max_id" +
        "  FROM message" +
        "  WHERE type = 'PRIVATE_MSG' AND (sender_user_id = :userId OR recipient_user_id = :userId)" +
        "  GROUP BY u1, u2" +
        ") latest ON m.id = latest.max_id " +
        "ORDER BY m.create_time DESC",
        countQuery =
        "SELECT COUNT(*) FROM (" +
        "  SELECT 1 FROM message" +
        "  WHERE type = 'PRIVATE_MSG' AND (sender_user_id = :userId OR recipient_user_id = :userId)" +
        "  GROUP BY LEAST(sender_user_id, recipient_user_id), GREATEST(sender_user_id, recipient_user_id)" +
        ") AS conv_count",
        nativeQuery = true)
    Page<Message> findLatestPerConversation(@Param("userId") Integer userId, Pageable pageable);
}
