package com.moovpark.moovparkbackend.controllers.app;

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
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AppChatController — Mobile app chat between Teacher and Parent.
 * WHY tách: Chat là chức năng 100% mobile app, không liên quan web dashboard.
 */
@RestController
@RequestMapping("/api/app/chat")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Chat", description = "Teacher-Parent messaging (mobile app)")
public class AppChatController {

    private final MessageRepository messageRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Operation(summary = "Get or create chat room info between Teacher and Parent")
    @GetMapping("/room/{senderId}/{parentId}/{teacherId}")
    public ResponseEntity<?> getChatRoom(@PathVariable Integer senderId,
                                          @PathVariable Integer parentId,
                                          @PathVariable Integer teacherId) {

        var teacher = teacherRepository.findById(teacherId).orElse(null);
        var parent = parentRepository.findById(parentId).orElse(null);

        if (teacher == null || parent == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Profile not found."));
        }

        Integer receiverId = senderId.equals(teacher.getUserId()) ? parent.getUserId() : teacher.getUserId();

        Integer[] ids = {senderId, receiverId};
        java.util.Arrays.sort(ids);
        String roomName = "teacher_" + ids[0] + "_" + ids[1];

        return ResponseEntity.ok(Map.of(
                "roomName", roomName,
                "senderId", senderId,
                "receiverId", receiverId
        ));
    }

    @Operation(summary = "Get message history in a chat room")
    @GetMapping("/rooms/{roomName}/history")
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

    @Operation(summary = "Get conversation list for a user")
    @GetMapping("/conversations/{userId}")
    public ResponseEntity<?> getConversations(@PathVariable Integer userId) {
        List<Message> allMsgs = messageRepository.findConversationByUserId(userId);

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

    @MessageMapping("/chat/send")
    public void sendMessage(@Payload ChatMessageRequest request) {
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

    public record ChatMessageRequest(String roomName, Integer senderId, String messageText, Integer partnerId) {}
}
