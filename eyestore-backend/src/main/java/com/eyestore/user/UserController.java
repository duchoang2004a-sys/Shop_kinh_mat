package com.eyestore.user;

import com.eyestore.common.ApiResponse;
import com.eyestore.security.UserPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ApiResponse<List<UserService.UserSummary>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(userService.searchUsers(q, role, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserService.UserDetail> detail(@PathVariable String id) {
        return ApiResponse.ok(userService.getUserDetail(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserService.UserSummary> updateInfo(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(userService.updateUserInfo(
                id, body.get("fullName"), body.get("phone"),
                actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PostMapping("/{id}/roles")
    public ApiResponse<UserService.UserSummary> grantRole(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(userService.grantRole(id, body.get("role"), actor.getUserId(),
                String.join(",", actor.getRoles())));
    }

    @DeleteMapping("/{id}/roles/{role}")
    public ApiResponse<UserService.UserSummary> revokeRole(
            @PathVariable String id,
            @PathVariable String role,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(userService.revokeRole(id, role, actor.getUserId(),
                String.join(",", actor.getRoles())));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<UserService.UserSummary> updateStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        UserStatus status = UserStatus.valueOf(body.get("status").toUpperCase());
        return ApiResponse.ok(userService.updateStatus(id, status, actor.getUserId(),
                String.join(",", actor.getRoles())));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<UserService.UserSummary> deleteUser(
            @PathVariable String id,
            @RequestParam(required = false, defaultValue = "30") int retentionDays,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(userService.softDeleteUser(
                id, reason, retentionDays, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @PatchMapping("/{id}/restore")
    public ApiResponse<UserService.UserSummary> restoreUser(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(userService.restoreUser(
                id, actor.getUserId(), String.join(",", actor.getRoles())));
    }

    @GetMapping("/deleted")
    public ApiResponse<List<UserService.DeletedUserSummary>> listDeleted() {
        return ApiResponse.ok(userService.getDeletedUsers());
    }
}
