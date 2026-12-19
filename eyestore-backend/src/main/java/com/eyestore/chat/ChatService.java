package com.eyestore.chat;

import com.eyestore.audit.AuditService;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class ChatService {
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public ChatService(
            ConversationRepository conversationRepository,
            MessageRepository messageRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public GuestChatSession startGuestChat(String guestSessionId, String initialMessage, String guestName) {
        String cleanSession = guestSessionId != null && !guestSessionId.isBlank()
                ? guestSessionId.trim()
                : UUID.randomUUID().toString();

        Conversation conv = conversationRepository.findByGuestSessionId(cleanSession)
                .orElseGet(() -> {
                    Conversation c = new Conversation();
                    c.setId("conv_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                    c.setConversationType("GUEST_SELLER");
                    c.setStatus("ACTIVE");
                    c.setGuestSessionId(cleanSession);
                    c.setGuestAccessToken("gst_" + UUID.randomUUID().toString().replace("-", ""));
                    c.setCreatedAt(Instant.now());
                    c.setUpdatedAt(Instant.now());
                    return conversationRepository.save(c);
                });

        if (initialMessage != null && !initialMessage.trim().isBlank()) {
            sendMessageInternal(conv, "GUEST", null,
                    guestName != null && !guestName.isBlank() ? guestName.trim() : "Khách vãng lai",
                    initialMessage.trim());
        }

        List<MessageView> messages = getMessagesInternal(conv.getId());
        return new GuestChatSession(conv.getId(), conv.getGuestAccessToken(), cleanSession, messages);
    }

    @Transactional
    public Conversation startOrGetSellerAdminChat(String sellerId, String sellerName, String initialMessage) {
        Conversation conv = conversationRepository.findByConversationTypeAndUserId("SELLER_ADMIN", sellerId)
                .orElseGet(() -> {
                    Conversation c = new Conversation();
                    c.setId("conv_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                    c.setConversationType("SELLER_ADMIN");
                    c.setStatus("ACTIVE");
                    c.setUserId(sellerId);
                    c.setCreatedAt(Instant.now());
                    c.setUpdatedAt(Instant.now());
                    return conversationRepository.save(c);
                });

        if (initialMessage != null && !initialMessage.trim().isBlank()) {
            sendMessageInternal(conv, "SELLER", sellerId, sellerName, initialMessage.trim());
        }
        return conv;
    }

    @Transactional
    public MessageView sendMessage(String conversationId, String content, String senderType,
                                   String senderId, String senderName, String guestToken) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy cuộc trò chuyện."));

        validateSenderAccess(conv, senderType, senderId, guestToken);

        if (content == null || content.trim().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Nội dung tin nhắn không được để trống.");
        }
        if (content.trim().length() > 2000) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Nội dung tin nhắn tối đa 2000 ký tự.");
        }

        return sendMessageInternal(conv, senderType, senderId, senderName, content.trim());
    }

    private MessageView sendMessageInternal(Conversation conv, String senderType, String senderId, String senderName, String text) {
        Message msg = new Message();
        msg.setId("msg_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        msg.setConversationId(conv.getId());
        msg.setSenderType(senderType);
        msg.setSenderId(senderId);
        msg.setSenderName(senderName);
        msg.setContent(text);
        msg.setCreatedAt(Instant.now());
        messageRepository.save(msg);

        conv.setLastMessageText(text);
        conv.setLastMessageAt(msg.getCreatedAt());
        conv.setUpdatedAt(Instant.now());
        conversationRepository.save(conv);

        return toMessageView(msg);
    }

    @Transactional
    public List<MessageView> getMessages(String conversationId, String actorType, String actorId, String guestToken) {
        Conversation conv = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Không tìm thấy cuộc trò chuyện."));

        validateSenderAccess(conv, actorType, actorId, guestToken);

        List<Message> msgs = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
        for (Message m : msgs) {
            if (!actorType.equalsIgnoreCase(m.getSenderType()) && !m.isRead()) {
                m.setRead(true);
                messageRepository.save(m);
            }
        }
        return msgs.stream().map(this::toMessageView).toList();
    }

    private List<MessageView> getMessagesInternal(String conversationId) {
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId).stream()
                .map(this::toMessageView)
                .toList();
    }

    public List<ConversationSummary> getConversationsForActor(String actorId, List<String> roles) {
        List<Conversation> list;
        if (roles.contains("SUPER_ADMIN")) {
            list = conversationRepository.findAll();
        } else if (roles.contains("SELLER")) {
            Set<Conversation> set = new LinkedHashSet<>();
            set.addAll(conversationRepository.findByConversationTypeOrderByUpdatedAtDesc("GUEST_SELLER"));
            set.addAll(conversationRepository.findByConversationTypeOrderByUpdatedAtDesc("CUSTOMER_SELLER"));
            set.addAll(conversationRepository.findByUserIdOrderByUpdatedAtDesc(actorId));
            list = new ArrayList<>(set);
        } else {
            list = conversationRepository.findByUserIdOrderByUpdatedAtDesc(actorId);
        }

        return list.stream().map(c -> {
            long unread = messageRepository.countByConversationIdAndIsReadFalse(c.getId());
            return new ConversationSummary(
                    c.getId(), c.getConversationType(), c.getStatus(),
                    c.getUserId(), c.getAssignedSellerId(),
                    c.getLastMessageText(), c.getLastMessageAt(), unread, c.getCreatedAt()
            );
        }).toList();
    }

    private void validateSenderAccess(Conversation conv, String senderType, String senderId, String guestToken) {
        if ("GUEST".equalsIgnoreCase(senderType)) {
            if (guestToken == null || !guestToken.equals(conv.getGuestAccessToken())) {
                throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                        "Token truy cập cuộc trò chuyện khách không hợp lệ.");
            }
            return;
        }
        if ("SUPER_ADMIN".equalsIgnoreCase(senderType)) {
            return; // Admin can participate in any conversation
        }
        if ("SELLER".equalsIgnoreCase(senderType)) {
            return; // Seller can chat with Guest, Customer, or Admin
        }
        if ("CUSTOMER".equalsIgnoreCase(senderType)) {
            if (conv.getUserId() != null && !conv.getUserId().equals(senderId)) {
                throw new BusinessException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                        "Bạn không có quyền truy cập vào cuộc hội thoại này.");
            }
        }
    }

    private MessageView toMessageView(Message m) {
        return new MessageView(
                m.getId(), m.getConversationId(), m.getSenderType(),
                m.getSenderId(), m.getSenderName(), m.getContent(),
                m.getMessageType(), m.isRead(), m.getCreatedAt()
        );
    }

    public record GuestChatSession(
            String conversationId, String guestAccessToken, String guestSessionId, List<MessageView> messages
    ) {}

    public record MessageView(
            String id, String conversationId, String senderType,
            String senderId, String senderName, String content,
            String messageType, boolean isRead, Instant createdAt
    ) {}

    public record ConversationSummary(
            String id, String conversationType, String status,
            String userId, String assignedSellerId,
            String lastMessageText, Instant lastMessageAt, long unreadCount, Instant createdAt
    ) {}
}
