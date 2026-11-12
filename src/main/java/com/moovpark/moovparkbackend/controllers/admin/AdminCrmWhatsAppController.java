package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmMessageService;
import com.moovpark.moovparkbackend.services.crm.CrmWhatsAppService;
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

/** WhatsApp Cloud API (Phase E): nhắn khách, gắn số WhatsApp và trạng thái kết nối. */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "WhatsApp Cloud API")
public class AdminCrmWhatsAppController {

    private final CrmMessageService messageService;
    private final CrmWhatsAppService whatsAppService;
    private final CrmAccessGuard guard;

    public record WhatsAppMessageRequest(@NotBlank @Size(max = 4096) String text, @Size(max = 64) String clientRequestId,
                                         Integer replyToMessageId) {
    }

    public record LinkRequest(@Size(max = 40) String whatsappUserId) {
    }

    @Operation(summary = "[SALES] Nhắn WhatsApp cho khách (trong cửa sổ 24 giờ sau tin cuối của khách)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/whatsapp-messages")
    public ResponseEntity<MessageQueued> send(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                              @Valid @RequestBody WhatsAppMessageRequest request) {
        guard.requireWritable(id, user);
        try {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(messageService.queueWhatsApp(id, request.text(), request.clientRequestId(), request.replyToMessageId(), user.getId()));
        } catch (DataIntegrityViolationException race) {
            // Hai yêu cầu cùng clientRequestId tới gần như cùng lúc: gọi lại để nhận tin đã xếp hàng.
            if (request.clientRequestId() == null) throw race;
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(messageService.queueWhatsApp(id, request.text(), request.clientRequestId(), request.replyToMessageId(), user.getId()));
        }
    }

    @Operation(summary = "[SALES] Gắn hoặc gỡ số WhatsApp của khách (trống = gỡ)")
    @PreAuthorize(CrmAccess.SALES)
    @PutMapping("/contacts/{id}/whatsapp-user")
    public ResponseEntity<Void> link(@AuthenticationPrincipal User user, @PathVariable Integer id, @Valid @RequestBody LinkRequest request) {
        guard.requireWritable(id, user);
        whatsAppService.link(id, request.whatsappUserId(), user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[ADMIN] Trạng thái kết nối WhatsApp Cloud API (không trả token)")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/whatsapp/status")
    public CrmWhatsAppService.Status status() {
        return whatsAppService.status();
    }
}
