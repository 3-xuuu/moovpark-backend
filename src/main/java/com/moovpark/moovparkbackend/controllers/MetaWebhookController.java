package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.social.MetaWebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Webhook GLOBAL của Meta (Facebook + Instagram) — một endpoint cho MỌI Page của App.
 *
 * <p>Public ở tầng Security (Meta gọi server-to-server, không kèm JWT). Bảo mật bằng
 * hai lớp trong service: (1) GET verify challenge khớp verify-token; (2) POST kiểm
 * chữ ký {@code X-Hub-Signature-256} bằng App Secret trên body thô.</p>
 *
 * <p>Định tuyến "mỗi trung tâm mỗi phần" nằm ở payload: {@code entry[].id} = pageId
 * → tra ngược trung tâm. KHÔNG có URL riêng mỗi trường.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/public/meta/webhook")
@RequiredArgsConstructor
@Tag(name = "Meta Webhook", description = "Nhận lead từ Facebook/Instagram")
public class MetaWebhookController {

    private final MetaWebhookService service;

    /** Meta gọi GET một lần khi đăng ký webhook để xác minh endpoint. */
    @Operation(summary = "[PUBLIC] Verify challenge của Meta")
    @GetMapping
    public ResponseEntity<String> verify(
            @RequestParam("hub.mode") String mode,
            @RequestParam("hub.verify_token") String token,
            @RequestParam("hub.challenge") String challenge) {
        String echo = service.verifyChallenge(mode, token, challenge);
        if (echo == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(echo);
    }

    /**
     * Event thật. Nhận body THÔ để kiểm chữ ký đúng byte đã truyền.
     * Trả 200 khi chữ ký hợp lệ (kể cả có entry lỗi — Meta tắt webhook nếu nhận non-200);
     * 403 khi chữ ký sai.
     */
    @Operation(summary = "[PUBLIC] Event webhook — cần chữ ký X-Hub-Signature-256")
    @PostMapping
    public ResponseEntity<String> receive(
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody(required = false) String rawBody) {
        MetaWebhookService.Result result = service.handleEventResult(rawBody == null ? "" : rawBody, signature);
        if (!result.signatureValid()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (result.failedLeads() > 0) {
            // Meta chỉ retry khi non-2xx. Event đã xử lý xong vẫn được giữ; replay bỏ qua nhờ svix_id.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("RETRY_LATER");
        }
        return ResponseEntity.ok("EVENT_RECEIVED");
    }
}
