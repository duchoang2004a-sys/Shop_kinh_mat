package com.eyestore.chat;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, String> {
    Optional<Conversation> findByGuestAccessToken(String guestAccessToken);
    Optional<Conversation> findByGuestSessionId(String guestSessionId);
    List<Conversation> findByUserIdOrderByUpdatedAtDesc(String userId);
    List<Conversation> findByAssignedSellerIdOrderByUpdatedAtDesc(String sellerId);
    List<Conversation> findByConversationTypeOrderByUpdatedAtDesc(String conversationType);
    Optional<Conversation> findByConversationTypeAndUserId(String conversationType, String userId);
}
