package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import com.moovpark.moovparkbackend.services.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * NotificationController — THIN controller, delegate hoàn toàn cho NotificationService.
 * WHY: Refactored từ version cũ — loại bỏ OneSignal logic khỏi Controller,
 * tuân thủ Controller → Service → Repository layer separation.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Push notification management via OneSignal")
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "Send push notification to Teacher or Parent group")
    @PostMapping("/send")
    public ResponseEntity<SendResult> send(
            @Valid @RequestBody SendNotificationRequest request,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(notificationService.send(request, partnerId));
    }

    @Operation(summary = "List notifications for a partner")
    @GetMapping
    public ResponseEntity<List<NotificationSummary>> list(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String type) {
        return ResponseEntity.ok(notificationService.getNotifications(partnerId, type));
    }
}
