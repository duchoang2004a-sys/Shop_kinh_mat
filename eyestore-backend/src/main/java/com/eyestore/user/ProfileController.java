package com.eyestore.user;

import com.eyestore.auth.dto.AuthDtos.UserInfo;
import com.eyestore.common.ApiResponse;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.role.UserRoleRepository;
import com.eyestore.security.UserPrincipal;
import com.eyestore.shipping.VietnamGeoCatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/profile")
@PreAuthorize("isAuthenticated()")
public class ProfileController {
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserAddressRepository addressRepository;
    private final VietnamGeoCatalogService geoCatalogService;

    public ProfileController(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            UserAddressRepository addressRepository,
            VietnamGeoCatalogService geoCatalogService
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.addressRepository = addressRepository;
        this.geoCatalogService = geoCatalogService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy hồ sơ người dùng."));
        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        List<UserAddress> addresses = addressRepository.findByUserIdOrderByIsDefaultDescUpdatedAtDesc(user.getId());
        return ApiResponse.ok(Map.of(
                "user", new UserInfo(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(),
                        user.getStatus().name(), roles, user.getAvatarPresetId(), user.getAvatarUrl(),
                        user.getProfileBgPresetId(), user.getProfileBgUrl()),
                "addresses", addresses
        ));
    }

    @PatchMapping("/avatar")
    @Transactional
    public ApiResponse<UserInfo> updateAvatar(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, String> body
    ) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        user.setAvatarPresetId(body.get("presetId"));
        user.setAvatarUrl(body.get("url"));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        return ApiResponse.ok(new UserInfo(user.getId(), user.getFullName(), user.getEmail(),
                user.getPhone(), user.getStatus().name(), roles, user.getAvatarPresetId(),
                user.getAvatarUrl(), user.getProfileBgPresetId(), user.getProfileBgUrl()));
    }

    @PatchMapping("/background")
    @Transactional
    public ApiResponse<UserInfo> updateBackground(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestBody Map<String, String> body
    ) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy người dùng."));
        user.setProfileBgPresetId(body.get("presetId"));
        user.setProfileBgUrl(body.get("url"));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        return ApiResponse.ok(new UserInfo(user.getId(), user.getFullName(), user.getEmail(),
                user.getPhone(), user.getStatus().name(), roles, user.getAvatarPresetId(),
                user.getAvatarUrl(), user.getProfileBgPresetId(), user.getProfileBgUrl()));
    }

    @PatchMapping
    @Transactional
    public ApiResponse<UserInfo> updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest req
    ) {
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy người dùng."));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone().trim());
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        List<String> roles = userRoleRepository.findRoleNamesByUserId(user.getId());
        return ApiResponse.ok(new UserInfo(user.getId(), user.getFullName(), user.getEmail(),
                user.getPhone(), user.getStatus().name(), roles));
    }

    @GetMapping("/addresses")
    public ApiResponse<List<UserAddress>> listAddresses(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(addressRepository.findByUserIdOrderByIsDefaultDescUpdatedAtDesc(principal.getUserId()));
    }

    @PostMapping("/addresses")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> addAddress(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddressUpsertRequest req
    ) {
        validateCoordinatesIfPresent(req.latitude(), req.longitude());
        geoCatalogService.validateServiceableDivision(req.provinceCode(), req.province());

        if (req.isDefault()) {
            clearExistingDefault(principal.getUserId());
        }

        UserAddress entity = new UserAddress();
        entity.setId("addr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        entity.setUserId(principal.getUserId());
        applyAddressFields(entity, req, principal.getEmail());
        entity.setDefault(req.isDefault());
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        addressRepository.save(entity);

        List<UserAddress> all = addressRepository
                .findByUserIdOrderByIsDefaultDescUpdatedAtDesc(principal.getUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(Map.of(
                "id", entity.getId(),
                "address", entity,
                "addresses", all
        )));
    }

    @PutMapping("/addresses/{id}")
    @Transactional
    public ApiResponse<Map<String, Object>> updateAddress(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody AddressUpsertRequest req
    ) {
        UserAddress entity = addressRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy địa chỉ."));
        if (!entity.getUserId().equals(principal.getUserId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Bạn không có quyền chỉnh sửa địa chỉ của người dùng khác.");
        }
        validateCoordinatesIfPresent(req.latitude(), req.longitude());
        geoCatalogService.validateServiceableDivision(req.provinceCode(), req.province());

        if (req.isDefault() && !entity.isDefault()) {
            clearExistingDefault(principal.getUserId());
        }
        applyAddressFields(entity, req, principal.getEmail());
        entity.setDefault(req.isDefault());
        entity.setUpdatedAt(Instant.now());
        addressRepository.save(entity);

        List<UserAddress> all = addressRepository
                .findByUserIdOrderByIsDefaultDescUpdatedAtDesc(principal.getUserId());
        return ApiResponse.ok(Map.of(
                "id", entity.getId(),
                "address", entity,
                "addresses", all
        ));
    }

    @PatchMapping("/addresses/{id}/default")
    @Transactional
    public ApiResponse<List<UserAddress>> setDefaultAddress(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserAddress entity = addressRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy địa chỉ."));
        if (!entity.getUserId().equals(principal.getUserId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Bạn không có quyền thao tác trên địa chỉ của người dùng khác.");
        }
        clearExistingDefault(principal.getUserId());
        entity.setDefault(true);
        entity.setUpdatedAt(Instant.now());
        addressRepository.save(entity);
        return ApiResponse.ok(addressRepository.findByUserIdOrderByIsDefaultDescUpdatedAtDesc(principal.getUserId()));
    }

    @DeleteMapping("/addresses/{id}")
    @Transactional
    public ApiResponse<List<UserAddress>> deleteAddress(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UserAddress entity = addressRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy địa chỉ."));
        if (!entity.getUserId().equals(principal.getUserId())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                    "Bạn không có quyền xóa địa chỉ của người dùng khác.");
        }
        boolean wasDefault = entity.isDefault();
        addressRepository.delete(entity);

        List<UserAddress> remaining = addressRepository
                .findByUserIdOrderByIsDefaultDescUpdatedAtDesc(principal.getUserId());
        if (wasDefault && !remaining.isEmpty()) {
            UserAddress first = remaining.get(0);
            first.setDefault(true);
            first.setUpdatedAt(Instant.now());
            addressRepository.save(first);
        }
        return ApiResponse.ok(addressRepository.findByUserIdOrderByIsDefaultDescUpdatedAtDesc(principal.getUserId()));
    }

    private void clearExistingDefault(String userId) {
        List<UserAddress> existing = addressRepository.findByUserIdOrderByIsDefaultDescUpdatedAtDesc(userId);
        for (UserAddress addr : existing) {
            if (addr.isDefault()) {
                addr.setDefault(false);
                addr.setUpdatedAt(Instant.now());
                addressRepository.save(addr);
            }
        }
    }

    private void validateCoordinatesIfPresent(BigDecimal lat, BigDecimal lng) {
        if (lat == null && lng == null) return;
        if (lat == null || lng == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_COORDINATES,
                    "Cần cung cấp đầy đủ cả vĩ độ và kinh độ.");
        }
        double dLat = lat.doubleValue();
        double dLng = lng.doubleValue();
        if (!VietnamGeoCatalogService.isValidGeographicCoordinate(dLat, dLng)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_COORDINATES,
                    "Tọa độ địa lý không hợp lệ.");
        }
        if (!VietnamGeoCatalogService.isWithinVietnamServiceArea(dLat, dLng)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.OUTSIDE_DELIVERY_AREA,
                    "Vị trí đã chọn nằm ngoài phạm vi giao hàng tại Việt Nam.");
        }
    }

    private void applyAddressFields(UserAddress entity, AddressUpsertRequest req, String fallbackEmail) {
        entity.setRecipientName(req.recipientName().trim());
        entity.setRecipientPhone(req.recipientPhone().trim());
        entity.setRecipientEmail(req.recipientEmail() != null && !req.recipientEmail().isBlank()
                ? req.recipientEmail().trim()
                : fallbackEmail);
        entity.setCountry(req.country() != null && !req.country().isBlank() ? req.country().trim() : "Vietnam");
        entity.setProvinceCode(req.provinceCode() != null && !req.provinceCode().isBlank()
                ? req.provinceCode().trim() : null);
        entity.setProvince(req.province().trim());
        entity.setDistrict(req.district() != null ? req.district().trim() : "");
        entity.setWardCode(req.wardCode() != null && !req.wardCode().isBlank()
                ? req.wardCode().trim() : null);
        entity.setWard(req.ward().trim());
        entity.setStreetAddress(req.streetAddress().trim());
        entity.setLatitude(req.latitude());
        entity.setLongitude(req.longitude());
        entity.setDeliveryNote(req.deliveryNote() != null ? req.deliveryNote().trim() : "");
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Họ tên không được trống.") String fullName,
            @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{9,15}$", message = "Số điện thoại không hợp lệ.") String phone
    ) {}

    public record AddressUpsertRequest(
            @NotBlank String recipientName,
            @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{9,15}$") String recipientPhone,
            String recipientEmail,
            String country,
            String provinceCode,
            @NotBlank String province,
            String district,
            String wardCode,
            @NotBlank String ward,
            @NotBlank String streetAddress,
            BigDecimal latitude,
            BigDecimal longitude,
            String deliveryNote,
            boolean isDefault
    ) {}
}
