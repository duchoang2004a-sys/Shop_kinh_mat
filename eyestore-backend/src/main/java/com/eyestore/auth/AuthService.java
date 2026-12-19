package com.eyestore.auth;

import com.eyestore.audit.AppSetting;
import com.eyestore.audit.AppSettingRepository;
import com.eyestore.audit.AuditService;
import com.eyestore.auth.dto.AuthDtos.*;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.config.AppProperties;
import com.eyestore.role.Role;
import com.eyestore.role.RoleRepository;
import com.eyestore.role.UserRole;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.security.JwtService;
import com.eyestore.user.User;
import com.eyestore.user.UserRepository;
import com.eyestore.user.UserStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private static final String DEFAULT_ADMIN_HOTLINE = "0901000001";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final AppSettingRepository appSettingRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final AppProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            AppSettingRepository appSettingRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService,
            AppProperties properties
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.appSettingRepository = appSettingRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.properties = properties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (!req.agreedToTerms()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Bạn cần xác nhận đồng ý điều khoản sử dụng.");
        }
        if (!req.password().equals(req.confirmPassword())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Mật khẩu xác nhận không khớp.");
        }
        if (!req.password().matches(".*[A-Za-z].*") || !req.password().matches(".*[0-9].*")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Mật khẩu phải bao gồm cả chữ cái và chữ số.");
        }
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException(HttpStatus.CONFLICT, ErrorCode.EMAIL_EXISTS,
                    "Email này đã được đăng ký tài khoản EyeStore.");
        }

        User user = new User();
        user.setId("usr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPhone(req.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);
        userRepository.save(user);

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() -> new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR,
                        ErrorCode.INTERNAL_ERROR, "Role CUSTOMER chưa được khởi tạo."));
        userRoleRepository.save(new UserRole(user.getId(), customerRole.getId(), "SYSTEM_REGISTER"));

        return issueTokens(user, List.of("CUSTOMER"));
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        String id = req.identifier().trim();
        User user = (id.contains("@")
                ? userRepository.findByEmailIgnoreCase(id)
                : userRepository.findByPhone(id))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS,
                        "Email/số điện thoại hoặc mật khẩu không chính xác."));

        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            auditService.log(user.getId(), "ANONYMOUS", "LOGIN_FAILED", "USER", user.getId(),
                    null, null, "Sai mật khẩu");
            throw new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS,
                    "Email/số điện thoại hoặc mật khẩu không chính xác.");
        }

        if (user.getStatus() == UserStatus.LOCKED || user.getStatus() == UserStatus.DELETED) {
            String hotline = resolveAdminHotline();
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    user.getStatus() == UserStatus.DELETED ? ErrorCode.ACCOUNT_DELETED : ErrorCode.ACCOUNT_LOCKED,
                    user.getStatus() == UserStatus.DELETED
                            ? "Tài khoản đã bị xóa bởi Quản trị viên. Vui lòng liên hệ hotline: " + hotline
                            : "Tài khoản đã bị khóa. Vui lòng liên hệ Admin hoặc gọi số hotline: " + hotline,
                    Map.of("hotline", hotline)
            );
        }

        if (user.getStatus() == UserStatus.DELETED) {
            String hotline = resolveAdminHotline();
            String reason = user.getDeleteReason() != null ? user.getDeleteReason() : "Tài khoản đang trong danh sách chờ xóa lưu trữ.";
            String purgeInfo = user.getPurgeAt() != null
                    ? "Thời hạn lưu trữ đến: " + user.getPurgeAt().toString()
                    : "Đang trong thời hạn lưu trữ.";
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.ACCOUNT_DELETED,
                    "Tài khoản đã bị xóa bởi Quản trị viên (" + purgeInfo + "). Lý do: " + reason + ". Vui lòng liên hệ hotline " + hotline + " nếu cần khôi phục.",
                    Map.of("hotline", hotline, "purgeAt", user.getPurgeAt() != null ? user.getPurgeAt().toString() : "", "reason", reason)
            );
        }

        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        if (roles.contains("SUPER_ADMIN") || roles.contains("SELLER")) {
            auditService.log(user.getId(), String.join(",", roles), "ADMIN_OR_SELLER_LOGIN",
                    "USER", user.getId(), null, null, "Đăng nhập hệ thống quản trị");
        }
        return issueTokens(user, roles);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest req) {
        String tokenHash = sha256(req.refreshToken());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
                        "Refresh token không hợp lệ."));
        if (stored.getRevokedAt() != null || stored.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
                    "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
        }

        stored.setRevokedAt(Instant.now());
        refreshTokenRepository.save(stored);

        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
                        "Tài khoản không tồn tại."));
        if (user.getStatus() == UserStatus.LOCKED) {
            String hotline = resolveAdminHotline();
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    ErrorCode.ACCOUNT_LOCKED,
                    "Tài khoản đã bị khóa. Vui lòng liên hệ Admin hoặc gọi số hotline: " + hotline,
                    Map.of("hotline", hotline)
            );
        }
        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        return issueTokens(user, roles);
    }

    public String resolveAdminHotline() {
        String configuredHotline = appSettingRepository.findById("store_hotline")
                .map(AppSetting::getSettingValue)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .orElse(null);
        if (configuredHotline != null) {
            return configuredHotline;
        }
        List<String> adminPhones = userRepository.findActivePhonesByRole("SUPER_ADMIN");
        if (adminPhones != null && !adminPhones.isEmpty()) {
            String phone = adminPhones.get(0);
            if (phone != null && !phone.isBlank()) {
                return phone.trim();
            }
        }
        return DEFAULT_ADMIN_HOTLINE;
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokenRepository.findByTokenHash(sha256(rawRefreshToken)).ifPresent(rt -> {
            rt.setRevokedAt(Instant.now());
            refreshTokenRepository.save(rt);
        });
    }

    @Transactional
    public String requestPasswordReset(ForgotPasswordRequest req) {
        return userRepository.findByEmailIgnoreCase(req.email().trim())
                .map(user -> {
                    String code = String.format("%06d", secureRandom.nextInt(1_000_000));
                    PasswordResetToken prt = new PasswordResetToken();
                    prt.setId(UUID.randomUUID().toString());
                    prt.setUserId(user.getId());
                    prt.setCodeHash(sha256(code));
                    prt.setExpiresAt(Instant.now().plus(15, ChronoUnit.MINUTES));
                    passwordResetTokenRepository.save(prt);
                    return code;
                })
                .orElse(null);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                        "Email hoặc mã xác nhận không hợp lệ."));
        PasswordResetToken prt = passwordResetTokenRepository
                .findTopByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(user.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                        "Mã xác nhận không tồn tại hoặc đã được sử dụng."));
        if (prt.getExpiresAt().isBefore(Instant.now()) || !prt.getCodeHash().equals(sha256(req.code().trim()))) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Mã xác nhận không đúng hoặc đã hết hạn.");
        }
        prt.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(prt);
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    @Transactional
    public void changePassword(String userId, ChangePasswordRequest req) {
        if (!req.newPassword().matches(".*[A-Za-z].*") || !req.newPassword().matches(".*[0-9].*")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Mật khẩu mới phải bao gồm cả chữ cái và chữ số.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy người dùng."));
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_CREDENTIALS,
                    "Mật khẩu hiện tại không đúng.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    private AuthResponse issueTokens(User user, List<String> roles) {
        String accessToken = jwtService.generateAccessToken(user.getId(), roles);
        String rawRefresh = UUID.randomUUID() + "." + UUID.randomUUID();
        RefreshToken rt = new RefreshToken();
        rt.setId(UUID.randomUUID().toString());
        rt.setUserId(user.getId());
        rt.setTokenHash(sha256(rawRefresh));
        rt.setExpiresAt(Instant.now().plus(properties.getSecurity().getRefreshTokenTtlDays(), ChronoUnit.DAYS));
        refreshTokenRepository.save(rt);

        return new AuthResponse(
                new UserInfo(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                        user.getStatus().name(), roles, user.getAvatarPresetId(), user.getAvatarUrl(),
                        user.getProfileBgPresetId(), user.getProfileBgUrl()),
                accessToken,
                rawRefresh
        );
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
