package com.eyestore.announcement;

import com.eyestore.audit.AuditService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.user.User;
import com.eyestore.user.UserRepository;
import com.eyestore.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class AnnouncementService {
    private final AnnouncementRepository announcementRepository;
    private final AnnouncementRecipientRepository recipientRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final AuditService auditService;

    public AnnouncementService(
            AnnouncementRepository announcementRepository,
            AnnouncementRecipientRepository recipientRepository,
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            AuditService auditService
    ) {
        this.announcementRepository = announcementRepository;
        this.recipientRepository = recipientRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Announcement createAndBroadcast(CreateAnnouncementRequest req, String actorId, String actorRole) {
        if (req.title() == null || req.title().trim().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Tiêu đề không được để trống.");
        }
        if (req.content() == null || req.content().trim().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Nội dung không được để trống.");
        }

        Announcement ann = new Announcement();
        ann.setId("ann_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        ann.setTitle(req.title().trim());
        ann.setContent(req.content().trim());
        ann.setBannerUrl(req.bannerUrl() != null && !req.bannerUrl().isBlank() ? req.bannerUrl().trim() : null);
        ann.setType(req.type() != null && !req.type().isBlank() ? req.type().trim().toUpperCase() : "PROMOTION");
        String targetRole = req.targetRole() != null && !req.targetRole().isBlank() ? req.targetRole().trim().toUpperCase() : "ALL_REGISTERED";
        ann.setTargetRole(targetRole);
        String status = "DRAFT".equalsIgnoreCase(req.status()) ? "DRAFT" : "PUBLISHED";
        ann.setStatus(status);
        ann.setStartsAt(req.startsAt() != null ? req.startsAt() : Instant.now());
        ann.setExpiresAt(req.expiresAt());
        ann.setCreatedBy(actorId);
        ann.setCreatedAt(Instant.now());
        ann.setUpdatedAt(Instant.now());
        announcementRepository.save(ann);

        if ("PUBLISHED".equals(status)) {
            broadcastToRecipients(ann, targetRole);
        }

        auditService.log(actorId, actorRole, "BROADCAST_ANNOUNCEMENT", "ANNOUNCEMENT",
                ann.getId(), null, ann.getTitle(), "Tạo và gửi thông báo chung: " + targetRole);
        return ann;
    }

    private void broadcastToRecipients(Announcement ann, String targetRole) {
        List<User> eligibleUsers = userRepository.findAll().stream()
                .filter(u -> u.getStatus() != UserStatus.DELETED)
                .toList();

        for (User u : eligibleUsers) {
            List<String> roles = userRoleRepository.findRoleNamesByUserId(u.getId());
            boolean matches = switch (targetRole) {
                case "CUSTOMER" -> roles.contains("CUSTOMER");
                case "SELLER" -> roles.contains("SELLER");
                case "SUPER_ADMIN" -> roles.contains("SUPER_ADMIN");
                default -> true; // ALL_REGISTERED
            };
            if (matches && !recipientRepository.existsByAnnouncementIdAndUserId(ann.getId(), u.getId())) {
                recipientRepository.save(new AnnouncementRecipient(
                        UUID.randomUUID().toString(), ann.getId(), u.getId()
                ));
            }
        }
    }

    public List<UserAnnouncementView> getUserAnnouncements(String userId) {
        List<AnnouncementRecipient> records = recipientRepository.findByUserIdOrderByCreatedAtDesc(userId);
        List<UserAnnouncementView> views = new ArrayList<>();
        Instant now = Instant.now();

        for (AnnouncementRecipient r : records) {
            announcementRepository.findById(r.getAnnouncementId()).ifPresent(ann -> {
                if ("PUBLISHED".equals(ann.getStatus())) {
                    if (ann.getExpiresAt() == null || ann.getExpiresAt().isAfter(now)) {
                        views.add(new UserAnnouncementView(
                                ann.getId(), ann.getTitle(), ann.getContent(),
                                ann.getBannerUrl(), ann.getType(), ann.getTargetRole(),
                                r.isRead(), r.getReadAt(), ann.getCreatedAt(), ann.getExpiresAt()
                        ));
                    }
                }
            });
        }
        return views;
    }

    @Transactional
    public void markAsRead(String announcementId, String userId) {
        recipientRepository.findByAnnouncementIdAndUserId(announcementId, userId).ifPresent(r -> {
            r.setRead(true);
            r.setReadAt(Instant.now());
            recipientRepository.save(r);
        });
    }

    public List<AdminAnnouncementView> getAdminCampaigns() {
        return announcementRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(ann -> {
                    long totalRecipients = recipientRepository.countByAnnouncementId(ann.getId());
                    long readCount = recipientRepository.countByAnnouncementIdAndIsReadTrue(ann.getId());
                    return new AdminAnnouncementView(
                            ann.getId(), ann.getTitle(), ann.getContent(), ann.getBannerUrl(),
                            ann.getType(), ann.getTargetRole(), ann.getStatus(),
                            totalRecipients, readCount, ann.getCreatedAt(), ann.getExpiresAt()
                    );
                })
                .toList();
    }

    public record CreateAnnouncementRequest(
            String title, String content, String bannerUrl,
            String type, String targetRole, String status,
            Instant startsAt, Instant expiresAt
    ) {}

    public record UserAnnouncementView(
            String id, String title, String content, String bannerUrl,
            String type, String targetRole, boolean isRead, Instant readAt,
            Instant createdAt, Instant expiresAt
    ) {}

    public record AdminAnnouncementView(
            String id, String title, String content, String bannerUrl,
            String type, String targetRole, String status,
            long recipientCount, long readCount,
            Instant createdAt, Instant expiresAt
    ) {}
}
