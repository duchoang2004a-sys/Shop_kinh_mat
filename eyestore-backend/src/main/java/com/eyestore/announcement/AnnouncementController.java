package com.eyestore.announcement;

import com.eyestore.common.ApiResponse;
import com.eyestore.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class AnnouncementController {
    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @PostMapping("/api/admin/announcements")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Announcement>> create(
            @RequestBody AnnouncementService.CreateAnnouncementRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
                announcementService.createAndBroadcast(request, actor.getUserId(), String.join(",", actor.getRoles()))
        ));
    }

    @GetMapping("/api/admin/announcements")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<AnnouncementService.AdminAnnouncementView>> listAdmin() {
        return ApiResponse.ok(announcementService.getAdminCampaigns());
    }

    @GetMapping("/api/announcements")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<AnnouncementService.UserAnnouncementView>> listUser(
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok(announcementService.getUserAnnouncements(actor.getUserId()));
    }

    @PatchMapping("/api/announcements/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Boolean>> markRead(
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        announcementService.markAsRead(id, actor.getUserId());
        return ApiResponse.ok(Map.of("read", true));
    }
}
