package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.MessageTemplateRequests.SaveTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.MessageTemplateResponses.TemplateResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.MessageTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Kịch bản trả lời (school-web). Staff-gated ở {@code Endpoints.STAFF_ROUTES}; bên
 * trong service, chỉ chủ trường sửa được — staff chỉ đọc và ghi nhận lượt dùng.
 */
@RestController
@RequestMapping("/api/partner/message-templates")
@RequiredArgsConstructor
@Tag(name = "Message Templates", description = "Kịch bản trả lời soạn sẵn")
public class MessageTemplateController {

    private final MessageTemplateService service;

    @Operation(summary = "[STAFF] Kịch bản đang bật — dùng lúc soạn tin")
    @GetMapping
    public ResponseEntity<List<TemplateResponse>> listActive(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listActive(user));
    }

    @Operation(summary = "[OWNER] Toàn bộ kịch bản, kể cả đã tắt")
    @GetMapping("/all")
    public ResponseEntity<List<TemplateResponse>> listAll(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listAll(user));
    }

    @Operation(summary = "[OWNER] Tạo kịch bản")
    @PostMapping
    public ResponseEntity<TemplateResponse> create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SaveTemplateRequest request) {
        return ResponseEntity.ok(service.create(user, request));
    }

    @Operation(summary = "[OWNER] Sửa kịch bản")
    @PutMapping("/{id}")
    public ResponseEntity<TemplateResponse> update(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody SaveTemplateRequest request) {
        return ResponseEntity.ok(service.update(user, id, request));
    }

    @Operation(summary = "[OWNER] Xoá kịch bản")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        service.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[STAFF] Ghi nhận một lần chèn kịch bản")
    @PostMapping("/{id}/use")
    public ResponseEntity<Void> markUsed(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        service.markUsed(user, id);
        return ResponseEntity.noContent().build();
    }
}
