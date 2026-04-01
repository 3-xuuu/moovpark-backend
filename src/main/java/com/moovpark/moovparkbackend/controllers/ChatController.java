package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;

/**
 * ChatController — API tin nhắn 1-1 giữa Teacher và Parent.
 * ChatController — quản lý lịch sử chat và phòng chat giữa Teacher và Parent.
 *
 * Tích hợp từ KidsmoovController (Chat, Histories, Room, ListTeacher).
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Chat", description = "Messaging history and chat rooms between Teacher and Parent")
public class ChatController {

    private final MessageRepository messageRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * GET /api/chat/room/{senderId}/{parentId}/{teacherId}
     * Tương đương ChatController.GetChatRoom()
     *
     * Trả về thông tin phòng chat (roomName, senderId, receiverId)
     * để client kết nối WebSocket đúng channel.
     */
    @Operation(summary = "Get or create chat room info between Teacher and Parent")
    @GetMapping("/room/{senderId}/{parentId}/{teacherId}")
    public ResponseEntity<?> getChatRoom(@PathVariable String senderId,
                                          @PathVariable Integer parentId,
                                          @PathVariable Integer teacherId) {

        var teacher = teacherRepository.findById(teacherId).orElse(null);
        var parent = parentRepository.findById(parentId).orElse(null);

        if (teacher == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Teacher not found."));
        }
        if (parent == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Parent not found."));
        }

        // Xác định receiverId dựa trên senderId là teacher hay parent
        String receiverId = senderId.equals(teacher.getUserId())
                ? parent.getUserId()
                : teacher.getUserId();

        // Tạo roomName nhất quán bằng cách sort 2 userId
        String[] ids = {senderId, receiverId};
        java.util.Arrays.sort(ids);
        String roomName = "teacher_" + ids[0] + "_" + ids[1];

        return ResponseEntity.ok(Map.of(
                "roomName", roomName,
                "senderId", senderId,
                "receiverId", receiverId
        ));
    }

    /**
     * GET /api/chat/rooms/{roomName}/history
     * Tương đương ChatController.GetHistory()
     *
     * roomName format: "teacher_{userId1}_{userId2}" (sorted)
     */
    @Operation(summary = "Get message history in a chat room")
    @GetMapping("/rooms/{roomName}/history")
    public ResponseEntity<?> getHistory(@PathVariable String roomName) {
        String[] parts = roomName.split("_", 3);
        if (parts.length != 3 || !"teacher".equals(parts[0])) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid room name format."));
        }

        String userId1 = parts[1];
        String userId2 = parts[2];

        List<Message> messages = messageRepository.findThreadBetween(userId1, userId2);

        var result = messages.stream().map(m -> Map.<String, Object>of(
                "id",          m.getId(),
                "senderId",    m.getSenderId(),
                "receiverId",  m.getReceiverId(),
                "messageText", m.getMessageText() != null ? m.getMessageText() : "",
                "sentAt",      m.getSentAt() != null ? m.getSentAt() : LocalDateTime.now(),
                "isRead",      m.getIsRead() != null ? m.getIsRead() : false,
                "partnerId",   m.getPartnerId() != null ? m.getPartnerId() : 0
        )).toList();

        return ResponseEntity.ok(result);
    }

    /**
     * GET /api/chat/conversations/{userId}
     * Tương đương ChatController.GetConversations()
     *
     * Lấy danh sách cuộc trò chuyện, group theo đối phương, lấy tin nhắn cuối.
     */
    @Operation(summary = "Get conversation list for a user")
    @GetMapping("/conversations/{userId}")
    public ResponseEntity<?> getConversations(@PathVariable String userId) {

        // 1. Lấy tất cả messages liên quan đến userId
        List<Message> allMsgs = messageRepository.findConversationByUserId(userId);

        // 2. Group theo đối phương và lấy tin cuối
        var latestByOther = allMsgs.stream()
                .filter(m -> m.getSenderId() != null && m.getReceiverId() != null)
                .collect(Collectors.toMap(
                        m -> m.getSenderId().equals(userId) ? m.getReceiverId() : m.getSenderId(),
                        m -> m,
                        (existing, replacement) ->
                                replacement.getSentAt().isAfter(existing.getSentAt()) ? replacement : existing
                ));

        List<String> otherUserIds = java.util.List.copyOf(latestByOther.keySet());

        // 3. Lookup Parent và Teacher metadata
        var parents = parentRepository.findAll().stream()
                .filter(p -> p.getUserId() != null && otherUserIds.contains(p.getUserId()))
                .toList();
        var teachers = teacherRepository.findAll().stream()
                .filter(t -> t.getUserId() != null && otherUserIds.contains(t.getUserId()))
                .toList();

        // 4. Build conversation DTOs — tương đương C# anonymous ConversationDto
        var convos = latestByOther.entrySet().stream()
                .map(entry -> {
                    String otherId = entry.getKey();
                    Message msg = entry.getValue();

                    // Kiểm tra là Parent hay Teacher
                    var parent = parents.stream().filter(p -> otherId.equals(p.getUserId())).findFirst();
                    if (parent.isPresent()) {
                        return Map.<String, Object>of(
                                "partnerType", "Parent",
                                "partnerId", parent.get().getId(),
                                "partnerUserId", otherId,
                                "partnerName", parent.get().getFullName() != null ? parent.get().getFullName() : "",
                                "lastMessage", msg.getMessageText() != null ? msg.getMessageText() : "",
                                "lastAt", msg.getSentAt() != null ? msg.getSentAt() : LocalDateTime.now()
                        );
                    }
                    var teacher = teachers.stream().filter(t -> otherId.equals(t.getUserId())).findFirst();
                    return Map.<String, Object>of(
                            "partnerType", "Teacher",
                            "partnerId", teacher.map(t -> (Object) t.getId()).orElse(0),
                            "partnerUserId", otherId,
                            "partnerName", teacher.map(t -> t.getFullName() != null ? t.getFullName() : "Unknown").orElse("Unknown"),
                            "lastMessage", msg.getMessageText() != null ? msg.getMessageText() : "",
                            "lastAt", msg.getSentAt() != null ? msg.getSentAt() : LocalDateTime.now()
                    );
                })
                .sorted((a, b) -> ((LocalDateTime) b.get("lastAt")).compareTo((LocalDateTime) a.get("lastAt")))
                .toList();

        return ResponseEntity.ok(convos);
    }

    // ──────────────────── STOMP WebSocket (SignalR substitution) ────────────────────

    /**
     * Tương đương ChatHub.SendMessage trong C#
     * @param request The chat request submitted by client via WebSocket
     */
    @MessageMapping("/chat/send")
    public void sendMessage(@Payload ChatMessageRequest request) {
        String roomName = request.roomName();
        String[] parts = roomName.split("_");
        if (parts.length != 3 || !"teacher".equals(parts[0])) {
            throw new IllegalArgumentException("Invalid room name format");
        }

        String user1Id = parts[1];
        String user2Id = parts[2];
        String receiverId = request.senderId().equals(user1Id) ? user2Id : user1Id;

        Message message = Message.builder()
                .senderId(request.senderId())
                .receiverId(receiverId)
                .messageText(request.messageText())
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .partnerId(request.partnerId())
                .build();

        messageRepository.save(message);

        // Phát sóng cho tất cả Clients đăng ký theo dõi room này
        messagingTemplate.convertAndSend("/topic/chat/" + roomName, Map.of(
            "senderId", request.senderId(),
            "messageText", request.messageText(),
            "sentAt", message.getSentAt().toString()
        ));
    }

    public record ChatMessageRequest(
            String roomName,
            String senderId,
            String messageText,
            Integer partnerId
    ) {}
}
