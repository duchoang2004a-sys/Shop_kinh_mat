package com.eyestore.chat;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "conversations")
public class Conversation {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "conversation_type", nullable = false, length = 40)
    private String conversationType;

    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Column(name = "assigned_seller_id", length = 64)
    private String assignedSellerId;

    @Column(name = "user_id", length = 64)
    private String userId;

    @Column(name = "guest_session_id", length = 128)
    private String guestSessionId;

    @Column(name = "guest_access_token", length = 128)
    private String guestAccessToken;

    @Column(name = "last_message_text", columnDefinition = "TEXT")
    private String lastMessageText;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getConversationType() { return conversationType; }
    public void setConversationType(String conversationType) { this.conversationType = conversationType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAssignedSellerId() { return assignedSellerId; }
    public void setAssignedSellerId(String assignedSellerId) { this.assignedSellerId = assignedSellerId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getGuestSessionId() { return guestSessionId; }
    public void setGuestSessionId(String guestSessionId) { this.guestSessionId = guestSessionId; }
    public String getGuestAccessToken() { return guestAccessToken; }
    public void setGuestAccessToken(String guestAccessToken) { this.guestAccessToken = guestAccessToken; }
    public String getLastMessageText() { return lastMessageText; }
    public void setLastMessageText(String lastMessageText) { this.lastMessageText = lastMessageText; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
