package com.phananh.e_commerce.chat.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.domain.model.ChatConversation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SpringDataChatConversationRepository extends JpaRepository<ChatConversation, Long> {

    boolean existsByCustomerId(Long customerId);

    @Modifying
    @Query(value = "insert ignore into chat_conversations (uuid, customer_id, last_message_id, customer_last_read_message_id, staff_last_read_message_id) values (:uuid, :customerId, 0, 0, 0)",
            nativeQuery = true)
    void insertIgnore(@Param("uuid") UUID uuid, @Param("customerId") Long customerId);

    Optional<ChatConversation> findByCustomerId(Long customerId);

    Optional<ChatConversation> findByUuid(UUID uuid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ChatConversation c where c.customerId = :customerId")
    Optional<ChatConversation> findByCustomerIdForUpdate(@Param("customerId") Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ChatConversation c where c.uuid = :uuid")
    Optional<ChatConversation> findByUuidForUpdate(@Param("uuid") UUID uuid);

    // Message ids grow over time, so ordering by the last id is ordering by the last activity.
    @Query(value = """
            select new com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse(
                c.uuid, u.uuid, u.credentials.username, u.info.fullName, u.avatarUrl,
                m.content, m.sender, m.createdAt,
                (select count(x) from ChatMessage x
                 where x.conversationId = c.id and x.sender = 'CUSTOMER' and x.id > c.staffLastReadMessageId))
            from ChatConversation c
            join User u on u.id = c.customerId
            join ChatMessage m on m.id = c.lastMessageId
            where (:keyword is null or locate(lower(:keyword), lower(u.credentials.username)) > 0
                   or locate(lower(:keyword), lower(u.info.fullName)) > 0)
              and (:unreadOnly = false or exists (select 1 from ChatMessage y
                   where y.conversationId = c.id and y.sender = 'CUSTOMER' and y.id > c.staffLastReadMessageId))
            order by c.lastMessageId desc
            """,
            countQuery = """
            select count(c) from ChatConversation c
            join User u on u.id = c.customerId
            where c.lastMessageId > 0
              and (:keyword is null or locate(lower(:keyword), lower(u.credentials.username)) > 0
                   or locate(lower(:keyword), lower(u.info.fullName)) > 0)
              and (:unreadOnly = false or exists (select 1 from ChatMessage y
                   where y.conversationId = c.id and y.sender = 'CUSTOMER' and y.id > c.staffLastReadMessageId))
            """)
    Page<ConversationSummaryResponse> search(@Param("keyword") String keyword, @Param("unreadOnly") boolean unreadOnly, Pageable pageable);

    @Query("""
            select count(c) from ChatConversation c
            where c.lastMessageId > c.staffLastReadMessageId
              and exists (select 1 from ChatMessage y
                  where y.conversationId = c.id and y.sender = 'CUSTOMER' and y.id > c.staffLastReadMessageId)
            """)
    long countUnreadByStaff();
}
