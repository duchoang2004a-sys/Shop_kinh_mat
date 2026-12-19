package com.eyestore.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, String> {
    List<Notification> findTop30ByUserIdOrderByCreatedAtDesc(String userId);
    long countByUserIdAndIsReadFalse(String userId);
    List<Notification> findByUserIdAndIsReadFalse(String userId);
    boolean existsByUserIdAndTypeAndRelatedOrderIdAndTitleAndBody(
            String userId, String type, String relatedOrderId, String title, String body);
}
