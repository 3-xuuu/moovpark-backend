package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.MessageRequests.*;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.*;
import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * ChatController — Unified controller cho messaging & real-time chat.
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY gộp {@code MessageController} + {@code AppChatController}: cùng domain
 * "messaging", cùng {@link MessageService} + {@link MessageRepository}, chỉ khác
 * audience. Tách 2 controller sẽ:
 * <ul>
 *   <li>Duplicate dependency injection ({@link SimpMessagingTemplate},
 *       {@link TeacherRepository}, {@link ParentRepository}).</li>
 *   <li>Gây confusion khi debug conversation flow.</li>
 * </ul>
 * Gộp vào đây + tag audience rõ ràng là clean nhất.</p>
 *
 * <p>WHY method-level absolute path: web dùng {@code /api/messages/*}
 * và app dùng {@code /api/app/chat/*} — không thể gộp chung class-level mapping.</p>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Chat & Messages", description = "Messaging & real-time chat — [APP] mobile, [WEB] web portal")
public class ChatController {

    private final MessageService messageService;
    private final MessageRepository messageRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final SimpMessagingTemplate messagingTemplate;

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] List messages for a partner")
    @GetMapping("/api/messages")
    public ResponseEntity<List<MessageSummary>> listMessages(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(messageService.getMessagesByPartner(partnerId));
    }

    @Operation(summary = "[WEB] Get conversation thread between two users")
    @GetMapping("/api/messages/thread")
    public ResponseEntity<List<MessageSummary>> getThread(
            @RequestParam Integer userId1,
            @RequestParam Integer userId2) {
        return ResponseEntity.ok(messageService.getThread(userId1, userId2));
    }

    @Operation(summary = "[WEB] Send a message")
    @PostMapping("/api/messages")
    public ResponseEntity<MessageSummary> sendWebMessage(
            @Valid @RequestBody SendMessageRequest request,
            @RequestParam Integer senderId,
            @RequestParam Integer partnerId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendMessage(request, senderId, partnerId));
    }

    @Operation(summary = "[WEB] Get unread message count for a user")
    @GetMapping("/api/messages/unread-count")
    public ResponseEntity<UnreadCount> getUnreadCount(@RequestParam Integer userId) {
        return ResponseEntity.ok(messageService.getUnreadCount(userId));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] Lấy/tạo thông tin chat room giữa Teacher và Parent.
     * <p>Thay thế {@code /api/Chat/room/{senderId}/{parentId}/{teacherId}} .NET cũ.</p>
     */
    @Operation(summary = "[APP] Get or create chat room info between Teacher and Parent")
    @GetMapping("/api/app/chat/room/{senderId}/{parentId}/{teacherId}")
    public ResponseEntity<?> getChatRoom(@PathVariable Integer senderId,
                                         @PathVariable Integer parentId,
                                         @PathVariable Integer teacherId) {

        var teacher = teacherRepository.findById(teacherId).orElse(null);
        var parent = parentRepository.findById(parentId).orElse(null);

        if (teacher == null || parent == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Profile not found."));
        }

        Integer receiverId = senderId.equals(teacher.getUserId()) ? parent.getUserId() : teacher.getUserId();

        // WHY sort id rồi ghép roomName: đảm bảo 1 cặp (A,B) và (B,A) đều ra cùng roomName.
        Integer[] ids = {senderId, receiverId};
        java.util.Arrays.sort(ids);
        String roomName = "teacher_" + ids[0] + "_" + ids[1];

        return ResponseEntity.ok(Map.of(
                "roomName", roomName,
                "senderId", senderId,
                "receiverId", receiverId
        ));
    }

    /**
     * [APP] Lấy lịch sử message trong 1 chat room.
     * <p>Thay thế {@code /api/chat/rooms/{r}/history} .NET cũ.</p>
     */
    @Operation(summary = "[APP] Get message history in a chat room")
    @GetMapping("/api/app/chat/rooms/{roomName}/history")
    public ResponseEntity<?> getHistory(@PathVariable String roomName) {
        String[] parts = roomName.split("_", 3);
        if (parts.length != 3 || !"teacher".equals(parts[0])) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid format."));
        }

        try {
            Integer userId1 = Integer.parseInt(parts[1]);
            Integer userId2 = Integer.parseInt(parts[2]);

            List<Message> messages = messageRepository.findThreadBetween(userId1, userId2);

            var result = messages.stream().map(m -> Map.<String, Object>of(
                    "id", m.getId(),
                    "senderId", m.getSenderId(),
                    "receiverId", m.getReceiverId(),
                    "messageText", m.getMessageText() != null ? m.getMessageText() : "",
                    "sentAt", m.getSentAt(),
                    "isRead", m.getIsRead() != null ? m.getIsRead() : false
            )).toList();

            return ResponseEntity.ok(result);
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid room IDs."));
        }
    }

    /**
     * [APP] Danh sách conversation của 1 user — màn hình "Tin nhắn" trong app.
     * <p>Thay thế {@code /api/Chat/conversations/{id}} .NET cũ.</p>
     */
    @Operation(summary = "[APP] Get conversation list for a user")
    @GetMapping("/api/app/chat/conversations/{userId}")
    public ResponseEntity<?> getConversations(@PathVariable Integer userId) {
        List<Message> allMsgs = messageRepository.findConversationByUserId(userId);

        // WHY group by "đối phương" rồi lấy message mới nhất: mobile UI hiển thị
        //      1 row / conversation với nội dung + thời gian của tin mới nhất.
        var latestByOther = allMsgs.stream()
                .filter(m -> m.getSenderId() != null && m.getReceiverId() != null)
                .collect(Collectors.toMap(
                        m -> m.getSenderId().equals(userId) ? m.getReceiverId() : m.getSenderId(),
                        m -> m,
                        (existing, replacement) -> replacement.getSentAt().isAfter(existing.getSentAt()) ? replacement : existing
                ));

        var parents = parentRepository.findAll();
        var teachers = teacherRepository.findAll();

        var convos = latestByOther.entrySet().stream()
                .map(entry -> {
                    Integer otherId = entry.getKey();
                    Message msg = entry.getValue();

                    var parentOpt = parents.stream().filter(p -> otherId.equals(p.getUserId())).findFirst();
                    if (parentOpt.isPresent()) {
                        return Map.<String, Object>of(
                                "partnerType", "Parent",
                                "partnerId", parentOpt.get().getId(),
                                "partnerUserId", otherId,
                                "partnerName", parentOpt.get().getFullName(),
                                "lastMessage", msg.getMessageText(),
                                "lastAt", msg.getSentAt()
                        );
                    }
                    var teacherOpt = teachers.stream().filter(t -> otherId.equals(t.getUserId())).findFirst();
                    return Map.<String, Object>of(
                            "partnerType", "Teacher",
                            "partnerId", teacherOpt.map(t -> (Object) t.getId()).orElse(0),
                            "partnerUserId", otherId,
                            "partnerName", teacherOpt.map(t -> t.getFullName()).orElse("Unknown"),
                            "lastMessage", msg.getMessageText(),
                            "lastAt", msg.getSentAt()
                    );
                })
                .sorted((a, b) -> ((LocalDateTime) b.get("lastAt")).compareTo((LocalDateTime) a.get("lastAt")))
                .toList();

        return ResponseEntity.ok(convos);
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] WebSocket handler
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP] STOMP WebSocket handler — client Flutter gửi message real-time
     * qua endpoint {@code /chat/send}, server broadcast về topic
     * {@code /topic/chat/{roomName}} cho các subscriber của room đó.
     *
     * <p>WHY không qua REST: cần realtime push + avoid polling overhead.
     * SignalR phía Flutter (signalr_netcore) map sang STOMP qua adapter.</p>
     */
    @MessageMapping("/chat/send")
    public void sendMessageOverWebSocket(@Payload ChatMessageRequest request) {
        String[] parts = request.roomName().split("_");
        Integer u1 = Integer.parseInt(parts[1]);
        Integer u2 = Integer.parseInt(parts[2]);
        Integer receiverId = request.senderId().equals(u1) ? u2 : u1;

        Message message = Message.builder()
                .senderId(request.senderId())
                .receiverId(receiverId)
                .messageText(request.messageText())
                .sentAt(LocalDateTime.now())
                .isRead(false)
                .partnerId(request.partnerId())
                .build();

        messageRepository.save(message);

        messagingTemplate.convertAndSend("/topic/chat/" + request.roomName(), Map.of(
                "senderId", request.senderId(),
                "messageText", request.messageText(),
                "sentAt", message.getSentAt().toString()
        ));
    }

    /** Inline DTO cho WebSocket payload — không dùng ở REST nên co-locate ở đây. */
    public record ChatMessageRequest(String roomName, Integer senderId, String messageText, Integer partnerId) {}
}
