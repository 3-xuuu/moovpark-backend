package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.MessageRequests.SendMessageRequest;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.MessageSummary;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.UnreadCount;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.services.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    @Transactional(readOnly = true)
    public List<MessageSummary> getMessagesByPartner(Integer partnerId) {
        return messageRepository.findWithUsersByPartnerId(partnerId).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MessageSummary> getThread(Integer userId1, Integer userId2) {
        return messageRepository.findThreadBetween(userId1, userId2).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional
    public MessageSummary sendMessage(SendMessageRequest request, Integer senderId, Integer partnerId) {
        assertSafeAttachment(request.attachmentUrl());
        Message message = Message.builder()
                .senderId(senderId)
                .receiverId(request.receiverId())
                .messageText(request.messageText())
                .attachmentUrl(request.attachmentUrl())
                .attachmentType(request.attachmentType())
                .attachmentName(request.attachmentName())
                .attachmentSizeBytes(request.attachmentSizeBytes())
                .partnerId(partnerId)
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .build();

        MessageSummary saved = toSummary(messageRepository.save(message));
        // Realtime bump badge unread cho người nhận (REST fallback path).
        if (request.receiverId() != null) {
            messagingTemplate.convertAndSend("/topic/chat/unread-" + request.receiverId(), Map.of("bump", true));
        }
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCount getUnreadCount(Integer userId) {
        return new UnreadCount(messageRepository.countByReceiverIdAndIsReadFalse(userId));
    }

    /**
     * TC-I-02: an attachment URL is rendered as a link/image, but it must never point at
     * loopback, link-local or private network addresses. Relative upload paths are generated
     * by this backend and stay allowed.
     */
    static void assertSafeAttachment(String raw) {
        if (raw == null || raw.isBlank()) return;
        String url = raw.trim();
        if (url.startsWith("/")) return;
        java.net.URI uri;
        try {
            uri = java.net.URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("ATTACHMENT_URL_INVALID",
                    "Attachment URL is invalid.");
        }
        String scheme = uri.getScheme();
        String host = hostOf(uri);
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) || host == null) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("ATTACHMENT_URL_INVALID",
                    "Attachment URL must be http(s) or a relative upload path.");
        }
        // One shared check (also used for custom domains) that understands decimal/hex/octal IPv4, IPv6 and mapped forms.
        if (com.moovpark.moovparkbackend.utils.NetworkAddressGuard.isInternalHost(host)) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("ATTACHMENT_URL_PRIVATE",
                    "Attachment URL must not point at an internal or loopback address.");
        }
    }

    /** URI.getHost() is null for authorities such as a bare decimal IP; fall back to the raw authority minus userinfo and port. */
    private static String hostOf(java.net.URI uri) {
        if (uri.getHost() != null) return uri.getHost();
        String authority = uri.getRawAuthority();
        if (authority == null) return null;
        int at = authority.lastIndexOf('@');
        if (at >= 0) authority = authority.substring(at + 1);
        if (authority.startsWith("[")) {
            int end = authority.indexOf(']');
            return end < 0 ? authority : authority.substring(0, end + 1);
        }
        int colon = authority.lastIndexOf(':');
        return colon >= 0 ? authority.substring(0, colon) : authority;
    }

    private MessageSummary toSummary(Message m) {
        String senderName = m.getSender() != null ? m.getSender().getFullName() : null;
        String receiverName = m.getReceiver() != null ? m.getReceiver().getFullName() : null;
        return new MessageSummary(
                m.getId(), m.getSenderId(), senderName,
                m.getReceiverId(), receiverName,
                m.getMessageText(), m.getSentAt(), m.getIsRead(),
                m.getAttachmentUrl(), m.getAttachmentType(), m.getAttachmentName()
        );
    }
}
