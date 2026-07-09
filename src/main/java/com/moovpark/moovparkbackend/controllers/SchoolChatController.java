package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.SchoolChatResponses.DeptChannel;
import com.moovpark.moovparkbackend.dto.response.SchoolChatResponses.DeskThread;
import com.moovpark.moovparkbackend.dto.response.SchoolChatResponses.ParentContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.SchoolChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Mặt tiền chat của school-web. Path prefix {@code /api/partner/chat} → gated to
 * STAFF_ROLES; phân quyền chi tiết (lễ tân vs chủ trường) nằm trong service.
 *
 * <p>Gửi tin và đọc lịch sử vẫn dùng {@code /api/app/chat/**} chung với mọi client —
 * đây chỉ là các danh sách mà riêng school-web cần.</p>
 */
@RestController
@RequestMapping("/api/partner/chat")
@RequiredArgsConstructor
@Tag(name = "School Chat", description = "Kênh phòng ban, hàng đợi Nhà trường, danh bạ phụ huynh")
public class SchoolChatController {

    private final SchoolChatService service;

    @Operation(summary = "[STAFF] Kênh nội bộ phòng ban (chủ trường thấy mọi phòng)")
    @GetMapping("/dept-rooms")
    public ResponseEntity<List<DeptChannel>> deptRooms(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.deptChannels(user));
    }

    @Operation(summary = "[RECEPTION/OWNER] Hàng đợi 'Nhà trường' — phụ huynh & GV đang chờ trả lời")
    @GetMapping("/desk-rooms")
    public ResponseEntity<List<DeskThread>> deskRooms(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.deskThreads(user));
    }

    @Operation(summary = "[STAFF] Danh bạ phụ huynh — mở hội thoại 1-1 với người chưa từng nhắn")
    @GetMapping("/parents")
    public ResponseEntity<List<ParentContact>> parents(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false, defaultValue = "") String q) {
        return ResponseEntity.ok(service.parentDirectory(user, q));
    }
}
