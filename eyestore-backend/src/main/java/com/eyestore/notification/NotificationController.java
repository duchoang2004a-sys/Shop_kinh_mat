package com.eyestore.notification;

import com.eyestore.common.ApiResponse;
import com.eyestore.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<Notification>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(notificationService.listForUser(principal.getUserId()));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(Map.of("unreadCount", notificationService.countUnread(principal.getUserId())));
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<Map<String, Boolean>> markRead(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String id
    ) {
        notificationService.markRead(principal.getUserId(), id);
        return ApiResponse.ok(Map.of("read", true));
    }

    @PatchMapping("/read-all")
    public ApiResponse<Map<String, Integer>> markAllRead(@AuthenticationPrincipal UserPrincipal principal) {
        int updated = notificationService.markAllRead(principal.getUserId());
        return ApiResponse.ok(Map.of("updated", updated));
    }
}
