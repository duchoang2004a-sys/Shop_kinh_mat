package com.eyestore.announcement;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface AnnouncementRecipientRepository extends JpaRepository<AnnouncementRecipient, String> {
    List<AnnouncementRecipient> findByUserIdOrderByCreatedAtDesc(String userId);
    Optional<AnnouncementRecipient> findByAnnouncementIdAndUserId(String announcementId, String userId);
    long countByAnnouncementId(String announcementId);
    long countByAnnouncementIdAndIsReadTrue(String announcementId);
    boolean existsByAnnouncementIdAndUserId(String announcementId, String userId);
}
