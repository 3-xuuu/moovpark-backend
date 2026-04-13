package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Push notification management via OneSignal")
public class NotificationController {

    private final NotificationService notificationService;
    private final CourseRepository courseRepository;
    private final ClassRepository classRepository;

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

    /**
     * WHY separate dropdown endpoints instead of reusing course/class controllers?
     * -> These return minimal data (id + name) for <select> dropdowns only.
     *    Full course/class APIs return heavy payloads with relationships.
     *    Keeping them here avoids cross-controller coupling.
     */
    @Operation(summary = "List courses for dropdown (id + title)")
    @GetMapping("/courses")
    public ResponseEntity<List<Map<String, Object>>> listCourses(@RequestParam Integer partnerId) {
        List<Map<String, Object>> result = courseRepository.findByPartnerId(partnerId)
                .stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "title", c.getTitle()))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "List classes for dropdown (id + className)")
    @GetMapping("/classes")
    public ResponseEntity<List<Map<String, Object>>> listClasses(@RequestParam Integer partnerId) {
        List<Map<String, Object>> result = classRepository.findByPartnerId(partnerId)
                .stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "className", c.getClassName()))
                .toList();
        return ResponseEntity.ok(result);
    }
}
