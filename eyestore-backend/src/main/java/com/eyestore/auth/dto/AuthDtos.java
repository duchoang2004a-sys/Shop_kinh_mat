package com.eyestore.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Họ và tên không được để trống.") String fullName,
            @NotBlank @Email(message = "Định dạng email không hợp lệ.") String email,
            @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{9,15}$", message = "Số điện thoại không hợp lệ.") String phone,
            @NotBlank @Size(min = 8, message = "Mật khẩu phải có ít nhất 8 ký tự.") String password,
            @NotBlank String confirmPassword,
            boolean agreedToTerms
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Vui lòng nhập email hoặc số điện thoại.") String identifier,
            @NotBlank(message = "Vui lòng nhập mật khẩu.") String password
    ) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}
    public record LogoutRequest(String refreshToken) {}
    public record ForgotPasswordRequest(@NotBlank @Email String email) {}
    public record ResetPasswordRequest(
            @NotBlank @Email String email,
            @NotBlank String code,
            @NotBlank @Size(min = 8) String newPassword
    ) {}
    public record ChangePasswordRequest(
            @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại.") String currentPassword,
            @NotBlank @Size(min = 8, message = "Mật khẩu mới phải có ít nhất 8 ký tự.") String newPassword
    ) {}

    public record UserInfo(
            String id,
            String fullName,
            String email,
            String phone,
            String status,
            List<String> roles,
            String avatarPresetId,
            String avatarUrl,
            String profileBgPresetId,
            String profileBgUrl
    ) {
        public UserInfo(String id, String fullName, String email, String phone, String status, List<String> roles) {
            this(id, fullName, email, phone, status, roles, null, null, null, null);
        }
    }

    public record AuthResponse(
            UserInfo user,
            String accessToken,
            String refreshToken
    ) {}
}
