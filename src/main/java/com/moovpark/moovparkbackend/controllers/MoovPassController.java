package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.MoovPassResponses;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.MoovPassService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * MoovPassController — MoovPass key lookup (web list + mobile card list).
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "MoovPass", description = "MoovPass key management — [APP] parent cards, [WEB] partner keys")
public class MoovPassController {

    private final MoovPassKeyRepository moovPassKeyRepository;
    private final MoovPassService moovPassService;
    private final CallerContextService callerContextService;
    private final ParentRepository parentRepository;

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] Get MoovPass keys for partner")
    @GetMapping("/api/moovpass/keys")
    public ResponseEntity<?> getKeys(@RequestParam Integer partnerId,
                                     @AuthenticationPrincipal User user) {
        Integer scopedPartnerId = requirePartnerInScope(user, partnerId);
        var keys = moovPassKeyRepository.findWithScanLogsByPartnerId(scopedPartnerId);

        // Map.of cấm giá trị null: thẻ chưa quét có firstScanAt = null nên trước đây cả danh sách trả 500.
        var dto = keys.stream().map(k -> {
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("keyCode", k.getKeyCode());
            row.put("durationDays", k.getDurationDays());
            row.put("generatedAt", k.getGeneratedAt());
            row.put("firstScanAt", k.getFirstScanAt());
            row.put("status", k.isUsageExpired() ? "expired" : (k.getFirstScanAt() != null ? "used" : "unused"));
            return row;
        }).toList();

        return ResponseEntity.ok(Map.of("keys", dto));
    }

    @Operation(summary = "[WEB] Lookup a MoovPass key")
    @GetMapping("/api/moovpass/keys/lookup")
    public ResponseEntity<?> lookupKey(@RequestParam String keyCode,
                                       @AuthenticationPrincipal User user) {
        return moovPassKeyRepository.findByKeyCode(keyCode)
                .map(k -> {
                    requirePartnerInScope(user, k.getPartnerId());
                    // Không trả thẳng entity: quan hệ lazy (partner, student, scanLogs…) không serialize được → 500.
                    Map<String, Object> row = new java.util.LinkedHashMap<>();
                    row.put("id", k.getId());
                    row.put("keyCode", k.getKeyCode());
                    row.put("partnerId", k.getPartnerId());
                    row.put("studentId", k.getStudentId());
                    row.put("classId", k.getClassId());
                    row.put("passCategory", k.getPassCategory());
                    row.put("passType", k.getPassType());
                    row.put("durationDays", k.getDurationDays());
                    row.put("totalSessions", k.getTotalSessions());
                    row.put("remainingSessions", k.getRemainingSessions());
                    row.put("generatedAt", k.getGeneratedAt());
                    row.put("firstScanAt", k.getFirstScanAt());
                    row.put("revokedAt", k.getRevokedAt());
                    return ResponseEntity.ok((Object) row);
                })
                .orElse(ResponseEntity.status(404).body(Map.of("error", "Key not found.")));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Lấy danh sách thẻ MoovPass thuộc về 1 parent.
     * Thay thế endpoint .NET cũ {@code /api/Kidsmoov/get-card-list}.
     */
    @Operation(summary = "[APP] Get MoovPass cards owned by a parent")
    @GetMapping("/api/app/moovpass/cards")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> getCardsByParent(@RequestParam Integer parentId,
                                              @AuthenticationPrincipal User user) {
        Integer selfParentId = parentRepository.findByUserId(user.getId())
                .map(parent -> parent.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may view MoovPass cards."));
        if (!selfParentId.equals(parentId)) {
            throw new ForbiddenException("Parents may only view their own MoovPass cards.");
        }
        var cards = moovPassKeyRepository.findByParentIdOrderByGeneratedAtDesc(selfParentId);

        // WHY map thủ công: giữ response gọn, tránh leak internal fields của entity.
        var dto = cards.stream().map(k -> {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", k.getId());
            m.put("studentId", k.getStudentId());
            m.put("classId", k.getClassId());
            m.put("keyCode", k.getKeyCode());
            m.put("passCategory", k.getPassCategory());
            m.put("passType", k.getPassType());
            m.put("durationDays", k.getDurationDays());
            // FIX: mobile dung remainingSessions/totalSessions de hien Active vs Locked
            // va hien thi "X/Y buoi con lai". Thieu 2 field nay → UI hien sai Locked.
            m.put("totalSessions", k.getTotalSessions());
            m.put("remainingSessions", k.getRemainingSessions());
            m.put("generatedAt", k.getGeneratedAt());
            m.put("firstScanAt", k.getFirstScanAt());
            m.put("studentName", k.getStudent() != null ? k.getStudent().getFullName() : k.getChildName());
            m.put("parentName", k.getParent() != null ? k.getParent().getFullName() : k.getParentNameSnapshot());
            m.put("className", k.getClassEntity() != null ? k.getClassEntity().getClassName() : null);
            // FIX (2026-05-17): tra keyCode lam QR payload — KHONG tra base64 PNG.
            //
            // WHY tach data vs presentation:
            //   - Cot `qr_code_data` trong DB hien chua base64 PNG (output cua
            //     QRCodeServiceImpl.generateQrCode) — la HINH ANH QR, khong phai
            //     payload van ban. Neu day xuong mobile, qr_flutter encode lai
            //     thanh QR moi chua chuoi base64 dai 6KB -> gate scanner quet
            //     se nhan ra chuoi base64, KHONG lookup duoc keyCode trong DB.
            //   - Tach data (keyCode 10 ky tu) khoi UI (QR image render
            //     client-side): tiet kiem bandwidth, gate scan ra keyCode ngay,
            //     consistency giua admin print PNG va mobile QR.
            //
            // WHY van giu key 'qrCodeData' trong response thay vi doi thanh
            //   'qrPayload': tranh breaking change cho mobile model dang doc field nay.
            m.put("qrCodeData", k.getKeyCode());
            // WHY dung computeStatus() centralized: gom logic revoked > expired > used > unused
            // o entity, controller khong duplicate. Mobile da co status field nay.
            m.put("status", k.computeStatus());
            return m;
        }).toList();

        return ResponseEntity.ok(dto);
    }

    /**
     * [APP - Staff/Gate Scanner] Dashboard tổng hợp cho mobile MoovPass:
     * scanned tickets gần nhất, tổng quét, tổng vé phát hành, usage rate,
     * biểu đồ daily và danh sách staff. Thay thế endpoint .NET cũ
     * {@code GET /api/auth/dashboard}.
     *
     * <p>WHY tách khỏi /api/statistics/partner/dashboard-kpi: endpoint kia phục vụ
     * Partner Admin (Web) — số liệu KPI quản trị (totalKeysGenerated, activeStudents...);
     * endpoint này phục vụ Staff (App) — operational data (ticket vừa quét, staff đang trực).</p>
     */
    /**
     * [APP] Lookup info cua be/phu huynh tu QR pass — KHONG consume pass.
     *
     * <p>Use case: be vao cong da quet, sau do lac. Staff quet QR cua be -> hien thi
     * thong tin lien lac phu huynh + class de doi don. Endpoint nay tach hoan toan
     * khoi /checkin (POST, write) — lookup la read-only, khong sua state, khong
     * ghi scanLog.</p>
     *
     * <p><b>Authorization:</b> Tat ca staff role (Reception/Academic/Sales/GateScanner)
     * cua tenant deu duoc lookup. Re-use isAuthorized() logic — pass phai thuoc
     * tenant cua staff (hoac thuoc Complex cha cua Zone staff).</p>
     */
    @Operation(summary = "[APP] Lookup pass info (read-only, no consume)")
    @GetMapping("/api/moovpass/lookup")
    public ResponseEntity<MoovPassResponses.MoovPassLookupResponse> lookupKey(
            @org.springframework.web.bind.annotation.RequestParam String keyCode,
            @org.springframework.web.bind.annotation.RequestParam Integer staffId,
            @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        if (context.staffId() == null || !context.staffId().equals(staffId)) {
            throw new ForbiddenException("Scanner identity must match the signed-in staff account.");
        }
        return ResponseEntity.ok(moovPassService.lookupByKeyCode(keyCode, context.staffId()));
    }

    @Operation(summary = "[APP] Scan dashboard for MoovPass mobile (Staff/Gate Scanner)")
    @GetMapping("/api/moovpass/scan-dashboard")
    public ResponseEntity<MoovPassResponses.ScanDashboardResponse> getScanDashboard(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer staffId,
            @AuthenticationPrincipal User user) {

        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Cannot view another tenant's scan dashboard.");
        }
        // ROLE-AUDIT P1-13 (Đợt E MỤC 4, 23/09/2026): trước đây chỉ chặn cross-tenant —
        // GATE_SCANNER bỏ trống staffId (hoặc truyền staffId đồng nghiệp) vẫn thấy dashboard
        // TỔNG cả trung tâm, gồm danh sách vé quét gần đây kèm TÊN nhân viên khác đã quét
        // (ScannedTicketDto.staffName). Ép staffId = chính mình cho GATE_SCANNER, bỏ qua
        // tham số client gửi lên — vai trò khác (RECEPTION/chủ trường) không đổi, vẫn xem
        // được dashboard tổng hoặc lọc theo bất kỳ staffId nào trong phạm vi tenant.
        if (context.role() == StaffRole.GATE_SCANNER) {
            staffId = context.staffId();
        } else if (staffId != null && !callerContextService.staffInScope(context, staffId)) {
            throw new ForbiddenException("Staff filter is outside your tenant scope.");
        }

        return ResponseEntity.ok(
                moovPassService.getScanDashboard(partnerId, fromDate, toDate, staffId));
    }

    /**
     * [WEB ADMIN] Scan history (MoovPass tab) — paginated.
     *
     * <p>WHY tách khỏi /scan-dashboard: dashboard fix 30 ngày cho mobile UX;
     * history page cần pagination + filter staff/passType cho admin audit.</p>
     */
    @Operation(summary = "[WEB] Paginated scan history for admin")
    @GetMapping("/api/moovpass/scan-history")
    public ResponseEntity<Page<MoovPassResponses.ScanHistoryRow>> getScanHistory(
            @AuthenticationPrincipal User user,
            @RequestParam Integer partnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer staffId,
            @RequestParam(required = false) Integer passType,
            @PageableDefault(size = 20) Pageable pageable) {

        return ResponseEntity.ok(moovPassService.getScanHistory(
                user, partnerId, fromDate, toDate, staffId, passType, pageable));
    }

    private Integer requirePartnerInScope(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Cannot access another tenant's MoovPass data.");
        }
        return partnerId != null ? partnerId : context.partnerId();
    }
}
