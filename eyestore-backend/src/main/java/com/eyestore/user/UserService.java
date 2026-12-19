package com.eyestore.user;

import com.eyestore.audit.AuditLog;
import com.eyestore.audit.AuditLogRepository;
import com.eyestore.audit.AuditService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.order.Order;
import com.eyestore.order.OrderRepository;
import com.eyestore.role.Role;
import com.eyestore.role.RoleRepository;
import com.eyestore.role.UserRole;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.shipping.VietnamGeoCatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final OrderRepository orderRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            OrderRepository orderRepository,
            AuditLogRepository auditLogRepository,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.orderRepository = orderRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditService = auditService;
    }

    public List<UserSummary> searchUsers(String query) {
        return searchUsers(query, null, null);
    }

    public List<UserSummary> searchUsers(String query, String roleFilter, String statusFilter) {
        List<User> users = (query == null || query.isBlank())
                ? userRepository.findAll()
                : userRepository.searchUsers(query.trim());

        String normQuery = VietnamGeoCatalogService.normalizeText(query);
        if (users.isEmpty() && normQuery != null && !normQuery.isEmpty()) {
            users = userRepository.findAll().stream()
                    .filter(u -> VietnamGeoCatalogService.normalizeText(u.getFullName()).contains(normQuery)
                            || VietnamGeoCatalogService.normalizeText(u.getEmail()).contains(normQuery)
                            || (u.getPhone() != null && u.getPhone().contains(query.trim()))
                            || u.getId().toLowerCase().contains(query.trim().toLowerCase()))
                    .toList();
        }

        String normRole = roleFilter != null && !roleFilter.isBlank() ? roleFilter.trim().toUpperCase() : null;
        String normStatus = statusFilter != null && !statusFilter.isBlank() ? statusFilter.trim().toUpperCase() : null;

        return users.stream()
                .map(u -> new UserSummary(
                        u.getId(), u.getFullName(), u.getEmail(), u.getPhone(),
                        u.getStatus().name(), userRoleRepository.findRoleNamesByUserId(u.getId()),
                        u.isEmailVerified(), u.getCreatedAt()
                ))
                .filter(s -> normRole == null || "ALL".equals(normRole) || s.roles().contains(normRole))
                .filter(s -> normStatus == null || "ALL".equals(normStatus) || normStatus.equals(s.status()))
                .toList();
    }

    public UserDetail getUserDetail(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy người dùng."));
        List<String> roles = userRoleRepository.findRoleNamesByUserId(id);
        List<Order> userOrders = orderRepository.findByUserIdOrderByCreatedAtDesc(id);
        List<UserOrderBrief> recentOrders = userOrders.stream()
                .limit(10)
                .map(o -> new UserOrderBrief(o.getId(), o.getOrderCode(), o.getOrderStatus().name(),
                        o.getPaymentStatus().name(), o.getTotalAmount(), o.getCreatedAt()))
                .toList();
        List<AuditLog> recentLogs = auditLogRepository.findTop100ByOrderByCreatedAtDesc().stream()
                .filter(a -> id.equals(a.getTargetId()) || id.equals(a.getActorId()))
                .limit(15)
                .toList();

        return new UserDetail(
                user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), user.isEmailVerified(),
                user.getCreatedAt(), user.getUpdatedAt(), roles,
                userOrders.size(), recentOrders, recentLogs
        );
    }

    @Transactional
    public UserSummary updateUserInfo(String targetUserId, String fullName, String phone,
                                      String actorId, String actorRole) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy người dùng."));
        if (fullName == null || fullName.trim().length() < 2) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Họ tên phải có ít nhất 2 ký tự.");
        }
        if (phone == null || !phone.trim().matches("^0\\d{8,11}$")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Số điện thoại không hợp lệ.");
        }
        String oldSummary = user.getFullName() + " / " + user.getPhone();
        user.setFullName(fullName.trim());
        user.setPhone(phone.trim());
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        auditService.log(actorId, actorRole, "UPDATE_USER_INFO", "USER", targetUserId,
                oldSummary, user.getFullName() + " / " + user.getPhone(),
                "Admin cập nhật thông tin tài khoản");

        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), userRoleRepository.findRoleNamesByUserId(targetUserId),
                user.isEmailVerified(), user.getCreatedAt());
    }

    @Transactional
    public UserSummary grantRole(String targetUserId, String roleName, String actorId, String actorRole) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        Role role = roleRepository.findByName(roleName.trim().toUpperCase())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Vai trò không hợp lệ."));

        List<String> oldRoles = userRoleRepository.findRoleNamesByUserId(targetUserId);
        if (!oldRoles.contains(role.getName())) {
            userRoleRepository.save(new UserRole(targetUserId, role.getId(), actorId));
        }
        List<String> newRoles = userRoleRepository.findRoleNamesByUserId(targetUserId);
        auditService.log(actorId, actorRole, "GRANT_ROLE", "USER", targetUserId,
                String.join(",", oldRoles), String.join(",", newRoles), "Cấp quyền " + role.getName());

        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), newRoles, user.isEmailVerified(), user.getCreatedAt());
    }

    @Transactional
    public UserSummary revokeRole(String targetUserId, String roleName, String actorId, String actorRole) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        Role role = roleRepository.findByName(roleName.trim().toUpperCase())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Vai trò không hợp lệ."));

        if ("SUPER_ADMIN".equals(role.getName()) && targetUserId.equals(actorId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Không thể tự thu hồi quyền SUPER_ADMIN của chính mình.");
        }
        if ("SUPER_ADMIN".equals(role.getName()) && user.getStatus() == UserStatus.ACTIVE
                && countActiveSuperAdmins() <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Không thể thu hồi quyền của quản trị viên SUPER_ADMIN hoạt động cuối cùng.");
        }

        List<String> oldRoles = userRoleRepository.findRoleNamesByUserId(targetUserId);
        userRoleRepository.deleteByUserIdAndRoleId(targetUserId, role.getId());
        List<String> newRoles = userRoleRepository.findRoleNamesByUserId(targetUserId);

        auditService.log(actorId, actorRole, "REVOKE_ROLE", "USER", targetUserId,
                String.join(",", oldRoles), String.join(",", newRoles), "Thu hồi quyền " + role.getName());

        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), newRoles, user.isEmailVerified(), user.getCreatedAt());
    }

    @Transactional
    public UserSummary updateStatus(String targetUserId, UserStatus status, String actorId, String actorRole) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        if (status == UserStatus.LOCKED) {
            if (targetUserId.equals(actorId)) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                        "Không thể tự khóa tài khoản quản trị của chính mình.");
            }
            List<String> targetRoles = userRoleRepository.findRoleNamesByUserId(targetUserId);
            if (targetRoles.contains("SUPER_ADMIN") && user.getStatus() == UserStatus.ACTIVE
                    && countActiveSuperAdmins() <= 1) {
                throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                        "Không thể khóa tài khoản SUPER_ADMIN hoạt động cuối cùng của hệ thống.");
            }
        }
        String oldStatus = user.getStatus().name();
        user.setStatus(status);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        auditService.log(actorId, actorRole, "UPDATE_USER_STATUS", "USER", targetUserId,
                oldStatus, status.name(), "Cập nhật trạng thái tài khoản");
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), userRoleRepository.findRoleNamesByUserId(targetUserId),
                user.isEmailVerified(), user.getCreatedAt());
    }

    @Transactional
    public UserSummary softDeleteUser(String targetUserId, String reason, int retentionDays,
                                      String actorId, String actorRole) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        if (targetUserId.equals(actorId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Không thể tự xóa tài khoản quản trị của chính mình.");
        }
        List<String> targetRoles = userRoleRepository.findRoleNamesByUserId(targetUserId);
        if (targetRoles.contains("SUPER_ADMIN") && user.getStatus() == UserStatus.ACTIVE
                && countActiveSuperAdmins() <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.VALIDATION_ERROR,
                    "Không thể xóa tài khoản SUPER_ADMIN hoạt động cuối cùng của hệ thống.");
        }

        int validDays = retentionDays > 0 ? retentionDays : 30;
        Instant now = Instant.now();
        Instant purgeAt = now.plus(java.time.Duration.ofDays(validDays));

        user.setStatus(UserStatus.DELETED);
        user.setDeletedAt(now);
        user.setPurgeAt(purgeAt);
        user.setDeletedBy(actorId);
        user.setDeleteReason(reason != null && !reason.isBlank() ? reason.trim() : "Quản trị viên xóa mềm tài khoản");
        user.setUpdatedAt(now);
        userRepository.save(user);

        auditService.log(actorId, actorRole, "SOFT_DELETE_USER", "USER", targetUserId,
                "ACTIVE", "DELETED", "Xóa mềm tài khoản. Lưu trữ " + validDays + " ngày");

        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), targetRoles, user.isEmailVerified(), user.getCreatedAt());
    }

    @Transactional
    public UserSummary restoreUser(String targetUserId, String actorId, String actorRole) {
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        if (user.getStatus() != UserStatus.DELETED) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Tài khoản không ở trạng thái đã xóa.");
        }

        user.setStatus(UserStatus.ACTIVE);
        user.setDeletedAt(null);
        user.setPurgeAt(null);
        user.setDeletedBy(null);
        user.setDeleteReason(null);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        List<String> roles = userRoleRepository.findRoleNamesByUserId(targetUserId);
        auditService.log(actorId, actorRole, "RESTORE_USER", "USER", targetUserId,
                "DELETED", "ACTIVE", "Khôi phục tài khoản người dùng");

        return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                user.getStatus().name(), roles, user.isEmailVerified(), user.getCreatedAt());
    }

    public List<DeletedUserSummary> getDeletedUsers() {
        return userRepository.findAll().stream()
                .filter(u -> u.getStatus() == UserStatus.DELETED)
                .map(u -> {
                    long remainingDays = 0;
                    if (u.getPurgeAt() != null) {
                        remainingDays = Math.max(0, java.time.Duration.between(Instant.now(), u.getPurgeAt()).toDays());
                    }
                    return new DeletedUserSummary(
                            u.getId(), u.getFullName(), u.getEmail(), u.getPhone(),
                            userRoleRepository.findRoleNamesByUserId(u.getId()),
                            u.getDeletedAt(), u.getPurgeAt(), remainingDays,
                            u.getDeletedBy(), u.getDeleteReason()
                    );
                })
                .toList();
    }

    @Transactional
    public UserDetail updateAvatar(String userId, String presetId, String url) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        user.setAvatarPresetId(presetId != null && !presetId.isBlank() ? presetId.trim() : null);
        user.setAvatarUrl(url != null && !url.isBlank() ? url.trim() : null);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        return getUserDetail(userId);
    }

    @Transactional
    public UserDetail updateBackground(String userId, String presetId, String url) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        user.setProfileBgPresetId(presetId != null && !presetId.isBlank() ? presetId.trim() : null);
        user.setProfileBgUrl(url != null && !url.isBlank() ? url.trim() : null);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        return getUserDetail(userId);
    }

    private long countActiveSuperAdmins() {
        return userRepository.findAll().stream()
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .filter(u -> userRoleRepository.findRoleNamesByUserId(u.getId()).contains("SUPER_ADMIN"))
                .count();
    }

    public record UserSummary(
            String id, String fullName, String email, String phone,
            String status, List<String> roles, boolean emailVerified, Instant createdAt
    ) {}

    public record DeletedUserSummary(
            String id, String fullName, String email, String phone,
            List<String> roles, Instant deletedAt, Instant purgeAt, long daysRemaining,
            String deletedBy, String deleteReason
    ) {}

    public record UserOrderBrief(
            String id, String orderCode, String orderStatus, String paymentStatus,
            BigDecimal totalAmount, Instant createdAt
    ) {}

    public record UserDetail(
            String id, String fullName, String email, String phone,
            String status, boolean emailVerified, Instant createdAt, Instant updatedAt,
            List<String> roles, int orderCount,
            List<UserOrderBrief> recentOrders, List<AuditLog> recentAuditLogs,
            String avatarPresetId, String avatarUrl,
            String profileBgPresetId, String profileBgUrl,
            Instant deletedAt, Instant purgeAt, String deleteReason
    ) {
        public UserDetail(
                String id, String fullName, String email, String phone,
                String status, boolean emailVerified, Instant createdAt, Instant updatedAt,
                List<String> roles, int orderCount,
                List<UserOrderBrief> recentOrders, List<AuditLog> recentAuditLogs
        ) {
            this(id, fullName, email, phone, status, emailVerified, createdAt, updatedAt, roles,
                    orderCount, recentOrders, recentAuditLogs, null, null, null, null, null, null, null);
        }
    }
}
