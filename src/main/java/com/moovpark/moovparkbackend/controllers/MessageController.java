package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.MessageRequests.*;
import com.moovpark.moovparkbackend.dto.response.MessageResponses.*;
import com.moovpark.moovparkbackend.services.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * MessageController — Tin nhắn nội bộ giữa các user trong hệ thống Partner.
 * WHY: .NET legacy chỉ có read-only list từ PartnerController.
 * Java mở rộng thêm send + thread view + unread count cho UX tốt hơn.
 */
@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
@Tag(name = "Messages", description = "Internal messaging between users")
public class MessageController {

    private final MessageService messageService;

    @Operation(summary = "List messages for a partner")
    @GetMapping
    public ResponseEntity<List<MessageSummary>> list(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(messageService.getMessagesByPartner(partnerId));
    }

    @Operation(summary = "Get conversation thread between two users")
    @GetMapping("/thread")
    public ResponseEntity<List<MessageSummary>> thread(
            @RequestParam Integer userId1,
            @RequestParam Integer userId2) {
        return ResponseEntity.ok(messageService.getThread(userId1, userId2));
    }

    @Operation(summary = "Send a message")
    @PostMapping
    public ResponseEntity<MessageSummary> send(
            @Valid @RequestBody SendMessageRequest request,
            @RequestParam Integer senderId,
            @RequestParam Integer partnerId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendMessage(request, senderId, partnerId));
    }

    @Operation(summary = "Get unread message count for a user")
    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCount> unreadCount(@RequestParam Integer userId) {
        return ResponseEntity.ok(messageService.getUnreadCount(userId));
    }
}
