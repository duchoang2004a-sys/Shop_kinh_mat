package com.eyestore.announcement;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "announcement_recipients", uniqueConstraints = {
        @UniqueConstraint(name = "uq_announcement_user", columnNames = {"announcement_id", "user_id"})
})
public class AnnouncementRecipient {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "announcement_id", nullable = false, length = 64)
    private String announcementId;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public AnnouncementRecipient() {}

    public AnnouncementRecipient(String id, String announcementId, String userId) {
        this.id = id;
        this.announcementId = announcementId;
        this.userId = userId;
        this.isRead = false;
        this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAnnouncementId() { return announcementId; }
    public void setAnnouncementId(String announcementId) { this.announcementId = announcementId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
