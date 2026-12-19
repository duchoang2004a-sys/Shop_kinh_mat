package com.eyestore.auth;

import com.eyestore.auth.dto.AuthDtos.*;
import com.eyestore.common.ApiResponse;
import com.eyestore.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(authService.register(request)));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Map<String, Boolean>> logout(@RequestBody(required = false) LogoutRequest request) {
        authService.logout(request != null ? request.refreshToken() : null);
        return ApiResponse.ok(Map.of("loggedOut", true));
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        String devCode = authService.requestPasswordReset(request);
        if (devCode != null) {
            return ApiResponse.ok("Nếu email tồn tại, mã xác nhận đã được tạo.",
                    Map.of("sandboxResetCode", devCode));
        }
        return ApiResponse.ok("Nếu email tồn tại, mã xác nhận đã được gửi.", Map.of());
    }

    @PostMapping("/reset-password")
    public ApiResponse<Map<String, Boolean>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok(Map.of("reset", true));
    }

    @PostMapping("/change-password")
    @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Boolean>> changePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        authService.changePassword(principal.getUserId(), request);
        return ApiResponse.ok("Đổi mật khẩu thành công.", Map.of("changed", true));
    }

    @GetMapping("/me")
    public ApiResponse<UserInfo> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new UserInfo(
                principal.getUserId(),
                principal.getFullName(),
                principal.getEmail(),
                "",
                principal.getStatus().name(),
                principal.getRoles()
        ));
    }
}
