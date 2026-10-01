package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.AttachPlanToClassRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.SaveTuitionPlanRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.ClassTuitionPlanSummary;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.TuitionPlanDefaults;
import com.moovpark.moovparkbackend.dto.response.TuitionPlanResponses.TuitionPlanSummary;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.TuitionPlanService;
import com.moovpark.moovparkbackend.services.ZoneScopeResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * TuitionPlanController — center tự quản bảng giá học phí (docs/TUITION_PLAN.md
 * Pha 1). Khác {@code KeyConfigController} (System Admin, catalog MoovPass
 * Entry/Day/Session toàn nền tảng): đây là giá RIÊNG của từng center, center
 * tự tạo/sửa, không cần MoovPark duyệt.
 *
 * <p>Zone scope: mirror {@code ClassController} — mọi endpoint nhận optional
 * {@code ?zoneId=}. PARTNER caller (zone) tự resolve về zone của mình; root
 * caller (CENTER/COMPLEX) đọc không truyền zoneId = cross-zone (đúng bảng giá
 * của root), truyền zoneId = xem/sửa bảng giá RIÊNG của zone đó. Cần thiết vì
 * TuitionPlanServiceImpl bắt buộc lớp và gói phải CÙNG partnerId — nếu root
 * đang quản lý lớp của zone (qua header zone-selector) mà không resolve đúng
 * zoneId thì sẽ không bao giờ thấy đúng gói để gắn.</p>
 *
 * <p>Đọc mở cho mọi role xử lý đăng ký (RECEPTION/SALES cần thấy gói để chọn
 * lúc duyệt đơn — xem PartnerRegistrationController) — nhưng SỬA giá thì
 * chặn RECEPTION/SALES: đặt giá là quyết định tài chính của chủ trường/quản
 * lý chi nhánh, không phải người xử lý đơn hàng ngày.</p>
 */
@RestController
@RequestMapping("/api/partner/tuition-plans")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES')")
@Tag(name = "Partner - Tuition Plans", description = "Center-managed tuition pricing (Pha 1)")
public class TuitionPlanController {

    private final TuitionPlanService tuitionPlanService;
    private final ZoneScopeResolver zoneScopeResolver;

    @Operation(summary = "List gói đang áp dụng của center (zoneId đọc chính lớp thuộc root)")
    @GetMapping
    public ResponseEntity<List<TuitionPlanSummary>> listActive(
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(tuitionPlanService.listActive(zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Giá trị mặc định cho form tạo gói (đồng tiền theo country của center)")
    @GetMapping("/defaults")
    public ResponseEntity<TuitionPlanDefaults> getDefaults(
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(tuitionPlanService.getDefaults(zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Lịch sử mọi version giá (active + đã đóng)")
    @GetMapping("/history")
    public ResponseEntity<List<TuitionPlanSummary>> listHistory(
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(tuitionPlanService.listHistory(zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Chi tiết 1 gói")
    @GetMapping("/{id}")
    public ResponseEntity<TuitionPlanSummary> getById(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(tuitionPlanService.getById(id, zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Tạo hoặc sửa gói (sửa = đóng version cũ + tạo version mới, yêu cầu zoneId cho root caller)")
    @PostMapping
    public ResponseEntity<TuitionPlanSummary> save(
            @RequestBody SaveTuitionPlanRequest request,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        assertCanManagePricing(user);
        return ResponseEntity.ok(
                tuitionPlanService.save(request, zoneScopeResolver.resolveForWrite(user, zoneId)));
    }

    @Operation(summary = "Đóng gói đang áp dụng (không thay bằng version mới)")
    @PostMapping("/{id}/close")
    public ResponseEntity<Void> close(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        assertCanManagePricing(user);
        tuitionPlanService.close(id, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Bật/tắt 'Hiện trên website' (mục Học phí của website trung tâm) — sửa tại chỗ")
    @PostMapping("/{id}/website")
    public ResponseEntity<TuitionPlanSummary> setShowOnWebsite(
            @PathVariable Integer id,
            @RequestParam boolean show,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        assertCanManagePricing(user);
        return ResponseEntity.ok(
                tuitionPlanService.setShowOnWebsite(id, show, zoneScopeResolver.resolveForWrite(user, zoneId)));
    }

    @Operation(summary = "Gói đã gắn vào 1 lớp, kèm giá thật sẽ thu")
    @GetMapping("/for-class/{classId}")
    public ResponseEntity<List<ClassTuitionPlanSummary>> listForClass(
            @PathVariable Integer classId,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                tuitionPlanService.listForClass(classId, zoneScopeResolver.resolveForRead(user, zoneId)));
    }

    @Operation(summary = "Gắn 1 gói vào 1 lớp (gắn lại = cập nhật price override)")
    @PostMapping("/{planId}/classes/{classId}")
    public ResponseEntity<Void> attachToClass(
            @PathVariable Integer planId, @PathVariable Integer classId,
            @RequestBody(required = false) AttachPlanToClassRequest request,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        assertCanManagePricing(user);
        tuitionPlanService.attachToClass(classId, planId, request, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Gỡ 1 gói khỏi 1 lớp")
    @DeleteMapping("/{planId}/classes/{classId}")
    public ResponseEntity<Void> detachFromClass(
            @PathVariable Integer planId, @PathVariable Integer classId,
            @RequestParam(required = false) Integer zoneId, @AuthenticationPrincipal User user) {
        assertCanManagePricing(user);
        tuitionPlanService.detachFromClass(classId, planId, zoneScopeResolver.resolveForWrite(user, zoneId));
        return ResponseEntity.noContent().build();
    }

    /**
     * Đặt giá là hành vi tài chính rộng hơn "duyệt 1 đơn" (nó áp dụng cho MỌI
     * đơn tương lai chọn gói này) — chặn cả RECEPTION lẫn SALES, không chỉ
     * SALES như {@code PartnerRegistrationController.assertCanSettlePayments}.
     */
    private void assertCanManagePricing(User user) {
        boolean restricted = user.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .anyMatch(a -> "ROLE_RECEPTION".equals(a) || "ROLE_SALES".equals(a));
        if (restricted) {
            throw new ForbiddenException("Only the school owner/branch manager can edit the tuition price list.");
        }
    }
}
