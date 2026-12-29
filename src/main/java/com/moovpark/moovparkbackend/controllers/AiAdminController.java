package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.dto.response.AiCreditResponses;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.quota.AiCreditBalanceService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * AiAdminController — tenant quản trị Moov AI qua BE proxy (plan AI_SERVICE §8 B6).
 *
 * WHY partnerId LUÔN = rootId của caller (không nhận từ client)?
 *   → KB/settings/chat AI khoá theo ROOT (zone kế thừa root — plan B5). Ép từ CallerContext
 *     → chi nhánh/zone thấy cùng KB với root, không tamper được sang tenant khác.
 *
 * Quyền: chủ trường (root/branch owner) quản KB + settings; SALES/lễ tân xem lịch sử chat.
 * Route /api/ai/** rơi vào nhóm authenticated chung; kiểm role ở đây.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/ai")
@Tag(name = "AI Admin", description = "Tenant-side management of Moov AI (proxied to moovpark-ai-service)")
public class AiAdminController {

    private final AiServiceClient ai;
    private final CallerContextService callerContextService;
    private final AiCreditBalanceService aiCreditBalanceService;

    private CallerContext ctx(User user) {
        return callerContextService.resolve(user);
    }

    private CallerContext requireOwner(User user) {
        CallerContext ctx = ctx(user);
        if (!ctx.isOwner()) throw new ForbiddenException("Only the school owner can manage the AI assistant.");
        return ctx;
    }

    /**
     * ROLE-AUDIT Đợt F3 (23/09/2026): KB + settings mở thêm cho ACADEMIC — nội
     * dung trợ lý AI (tài liệu KB, tone/hướng dẫn) là việc học vụ, ACADEMIC là
     * role duy nhất ngoài chủ trường có lý do nghiệp vụ để soạn/sửa. Vẫn
     * KHÔNG mở cho RECEPTION/SALES/ACCOUNTANT/HR/GATE_SCANNER — hệ quả của việc
     * siết {@code AI_ADMIN_ROUTES} (khai vội ở Đợt E MỤC 0 lúc vá route "mồ
     * côi" — {@code hasAnyRole(STAFF_ROLES)} cho toàn bộ {@code /api/ai/**} để
     * đóng cửa gấp, chưa phân tách theo nghiệp vụ) xuống đúng phạm vi cho
     * riêng nhóm KB/settings, xem {@link Endpoints#AI_CONTENT_ROUTES}.
     */
    private CallerContext requireOwnerOrAcademic(User user) {
        CallerContext ctx = ctx(user);
        if (!ctx.isOwner() && ctx.role() != StaffRole.ACADEMIC) {
            throw new ForbiddenException("Only the school owner or academic staff can manage the AI assistant's content.");
        }
        return ctx;
    }

    // ── KB ──────────────────────────────────────────────────────────────

    @Operation(summary = "[OWNER+ACADEMIC] Tài liệu KB của trường (root)")
    @GetMapping("/kb/documents")
    public ResponseEntity<JsonNode> listDocs(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ai.listKbDocuments(requireOwnerOrAcademic(user).rootId()));
    }

    @Operation(summary = "[OWNER+ACADEMIC] Upload tài liệu KB (pdf/docx/txt/md ≤ 20MB) → ai-service index")
    @PostMapping(value = "/kb/documents", consumes = "multipart/form-data")
    public ResponseEntity<JsonNode> uploadDoc(@AuthenticationPrincipal User user,
                                              @RequestPart("file") MultipartFile file,
                                              @RequestPart(value = "title", required = false) String title) {
        CallerContext ctx = requireOwnerOrAcademic(user);
        return ResponseEntity.accepted().body(ai.uploadKbDocument(ctx.rootId(), title, user.getUsername(), file));
    }

    @Operation(summary = "[OWNER+ACADEMIC] Xoá tài liệu KB")
    @DeleteMapping("/kb/documents/{id}")
    public ResponseEntity<Void> deleteDoc(@AuthenticationPrincipal User user, @PathVariable String id) {
        ai.deleteKbDocument(requireOwnerOrAcademic(user).rootId(), id);
        return ResponseEntity.noContent().build();
    }

    // ── Settings ────────────────────────────────────────────────────────

    @Operation(summary = "[OWNER+ACADEMIC] Cấu hình trợ lý AI (tone, hướng dẫn thêm, scarcity, handoff keywords)")
    @GetMapping("/settings")
    public ResponseEntity<JsonNode> getSettings(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ai.getSettings(requireOwnerOrAcademic(user).rootId()));
    }

    @Operation(summary = "[OWNER+ACADEMIC] Lưu cấu hình trợ lý AI")
    @PutMapping("/settings")
    public ResponseEntity<JsonNode> putSettings(@AuthenticationPrincipal User user, @RequestBody Map<String, Object> body) {
        CallerContext ctx = requireOwnerOrAcademic(user);
        JsonNode saved = ai.putSettings(ctx.rootId(), body);
        ai.invalidateCacheAsync(ctx.rootId());
        return ResponseEntity.ok(saved);
    }

    // ── Sandbox ─────────────────────────────────────────────────────────

    @Operation(summary = "[OWNER] Token 1 giờ cho tab Chat thử (mode sandbox không tính quota/lead — chỉ owner)")
    @PostMapping("/sandbox-token")
    public ResponseEntity<JsonNode> sandboxToken(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(ai.sandboxToken(requireOwner(user).rootId()));
    }

    // ── Chats ───────────────────────────────────────────────────────────

    @Operation(summary = "[STAFF] Danh sách hội thoại AI của trường. sandbox=true → chat thử của admin")
    @GetMapping("/chats")
    public ResponseEntity<JsonNode> chats(@AuthenticationPrincipal User user,
                                          @RequestParam(defaultValue = "false") boolean sandbox,
                                          @RequestParam(required = false) Integer page,
                                          @RequestParam(required = false) Integer limit) {
        CallerContext ctx = ctx(user);
        if (sandbox && !ctx.isOwner()) throw new ForbiddenException("Sandbox history is owner-only.");
        return ResponseEntity.ok(ai.listChats(ctx.rootId(), sandbox, page, limit));
    }

    @Operation(summary = "[OWNER] Đổi tên hội thoại AI")
    @PatchMapping("/chats/{chatId}")
    public ResponseEntity<JsonNode> renameChat(@AuthenticationPrincipal User user,
                                               @PathVariable String chatId,
                                               @RequestBody Map<String, String> body) {
        Integer rootId = requireOwner(user).rootId();
        String title = body.get("title");
        if (title == null || title.isBlank()) throw new BusinessException("Please enter a conversation title.");
        return ResponseEntity.ok(ai.renameChat(rootId, chatId, title));
    }

    @Operation(summary = "[OWNER] Xoá mềm hội thoại AI")
    @DeleteMapping("/chats/{chatId}")
    public ResponseEntity<Void> deleteChat(@AuthenticationPrincipal User user, @PathVariable String chatId) {
        ai.deleteChat(requireOwner(user).rootId(), chatId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[STAFF] Tin nhắn 1 hội thoại AI")
    @GetMapping("/chats/{chatId}/messages")
    public ResponseEntity<JsonNode> messages(@AuthenticationPrincipal User user, @PathVariable String chatId) {
        return ResponseEntity.ok(ai.chatMessages(ctx(user).rootId(), chatId));
    }

    @Operation(summary = "[OWNER] Thống kê Moov AI: lượt/ngày, token, cost, lead, CSAT, câu chưa trả lời được")
    @GetMapping("/usage")
    public ResponseEntity<JsonNode> usage(@AuthenticationPrincipal User user,
                                          @RequestParam(required = false) String from,
                                          @RequestParam(required = false) String to) {
        return ResponseEntity.ok(ai.usageForRoot(requireOwner(user).rootId(), from, to));
    }

    @Operation(summary = "[OWNER] Số dư credit Moov AI tháng này (hạn mức + đã tiêu)")
    @GetMapping("/credits")
    public ResponseEntity<AiCreditResponses.CreditBalance> credits(@AuthenticationPrincipal User user) {
        // requireOwner giống /usage: số dư là dữ liệu tài chính của trường, không phải
        // thông tin vận hành cho staff chi nhánh.
        return ResponseEntity.ok(aiCreditBalanceService.forRoot(requireOwner(user).rootId()));
    }

    @Operation(summary = "[OWNER] Lịch sử tiêu credit Moov AI, phân trang bằng cursor")
    @GetMapping("/credits/ledger")
    public ResponseEntity<JsonNode> creditLedger(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "30") Integer limit) {
        return ResponseEntity.ok(ai.creditLedger(
                requireOwner(user).rootId(), from, to, cursor, Math.min(100, Math.max(1, limit))));
    }

    @Operation(summary = "[OWNER] Bỏ cache dữ liệu tenant ở ai-service (sau khi sửa FAQ/giá…)")
    @PostMapping("/cache/invalidate")
    public ResponseEntity<Void> invalidate(@AuthenticationPrincipal User user) {
        ai.invalidateCacheAsync(requireOwner(user).rootId());
        return ResponseEntity.accepted().build();
    }
}
