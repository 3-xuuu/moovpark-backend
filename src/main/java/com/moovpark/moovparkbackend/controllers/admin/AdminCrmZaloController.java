package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmMessageService;
import com.moovpark.moovparkbackend.services.crm.CrmZaloService;
import com.moovpark.moovparkbackend.services.crm.ZaloTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Zalo OA (Phase Z): nhắn khách, gắn id Zalo, trạng thái và token. CHƯA kiểm với Zalo thật. */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Zalo OA")
public class AdminCrmZaloController {

    private final CrmMessageService messageService;
    private final CrmZaloService zaloService;
    private final CrmAccessGuard guard;

    public record ZaloMessageRequest(@NotBlank @Size(max = 2000) String text, @Size(max = 64) String clientRequestId, Integer replyToMessageId) {
    }

    public record LinkRequest(@Size(max = 40) String zaloUserId) {
    }

    public record TokenRequest(@NotBlank @Size(max = 4000) String accessToken, @NotBlank @Size(max = 4000) String refreshToken, long expiresInSeconds) {
    }

    @Operation(summary = "[SALES] Nhắn Zalo cho khách (trong cửa sổ trả lời sau tin cuối của khách)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/zalo-messages")
    public ResponseEntity<MessageQueued> send(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                              @Valid @RequestBody ZaloMessageRequest request) {
        guard.requireWritable(id, user);
        try {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(messageService.queueZalo(id, request.text(), request.clientRequestId(), request.replyToMessageId(), user.getId()));
        } catch (DataIntegrityViolationException race) {
            // Hai yêu cầu cùng clientRequestId tới gần như cùng lúc: gọi lại để nhận tin đã xếp hàng.
            if (request.clientRequestId() == null) throw race;
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(messageService.queueZalo(id, request.text(), request.clientRequestId(), request.replyToMessageId(), user.getId()));
        }
    }

    @Operation(summary = "[SALES] Gắn hoặc gỡ id Zalo của khách (trống = gỡ)")
    @PreAuthorize(CrmAccess.SALES)
    @PutMapping("/contacts/{id}/zalo-user")
    public ResponseEntity<Void> link(@AuthenticationPrincipal User user, @PathVariable Integer id, @Valid @RequestBody LinkRequest request) {
        guard.requireWritable(id, user);
        zaloService.link(id, request.zaloUserId(), user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[ADMIN] Trạng thái kết nối Zalo OA (không trả token)")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/zalo/status")
    public CrmZaloService.Status status() {
        return zaloService.status();
    }

    @Operation(summary = "[ADMIN] Đặt cặp token OA ban đầu (dán từ Zalo); sau đó hệ thống tự làm mới")
    @PreAuthorize(CrmAccess.ADMIN)
    @PutMapping("/zalo/tokens")
    public ZaloTokenService.Status setTokens(@AuthenticationPrincipal User user, @Valid @RequestBody TokenRequest request) {
        return zaloService.setTokens(request.accessToken(), request.refreshToken(), request.expiresInSeconds(), user.getId());
    }
}
