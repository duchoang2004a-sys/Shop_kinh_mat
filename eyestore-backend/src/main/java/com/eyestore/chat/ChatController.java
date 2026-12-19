package com.eyestore.chat;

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
@RequestMapping("/api/chats")
public class ChatController {
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/conversations")
    public ApiResponse<List<ChatService.ConversationSummary>> listConversations(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String userId = principal != null ? principal.getUserId() : "guest";
        List<String> roles = principal != null ? principal.getRoles() : List.of("CUSTOMER");
        return ApiResponse.ok(chatService.getConversationsForActor(userId, roles));
    }

    @GetMapping("/conversations/{id}/messages")
    public ApiResponse<List<ChatService.MessageView>> getMessages(
            @PathVariable String id,
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) String guestToken,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String type = principal != null ? (principal.getRoles().contains("SUPER_ADMIN") ? "SUPER_ADMIN" : (principal.getRoles().contains("SELLER") ? "SELLER" : "CUSTOMER")) : (actorType != null ? actorType : "GUEST");
        String uid = principal != null ? principal.getUserId() : (actorId != null ? actorId : "guest");
        return ApiResponse.ok(chatService.getMessages(id, type, uid, guestToken));
    }

    @PostMapping("/conversations/{id}/messages")
    public ApiResponse<ChatService.MessageView> sendMessage(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String content = body.get("content");
        String senderType = principal != null ? (principal.getRoles().contains("SUPER_ADMIN") ? "SUPER_ADMIN" : (principal.getRoles().contains("SELLER") ? "SELLER" : "CUSTOMER")) : body.getOrDefault("senderType", "GUEST");
        String senderId = principal != null ? principal.getUserId() : body.getOrDefault("senderId", "guest");
        String senderName = principal != null ? principal.getFullName() : body.getOrDefault("senderName", "Khách hàng");
        String guestToken = body.get("guestToken");

        return ApiResponse.ok(chatService.sendMessage(id, content, senderType, senderId, senderName, guestToken));
    }

    @PostMapping("/guest/start")
    public ApiResponse<ChatService.GuestChatSession> startGuestChat(
            @RequestBody Map<String, String> body
    ) {
        return ApiResponse.ok(chatService.startGuestChat(
                body.get("guestSessionId"),
                body.get("initialMessage"),
                body.get("guestName")
        ));
    }
}
