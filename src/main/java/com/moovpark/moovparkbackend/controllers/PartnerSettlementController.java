package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.RoyaltyReport;
import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementReport;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.SettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/**
 * P3 — đối soát công nợ nội bộ root ↔ chi nhánh, và bản chỉ-xem kỳ royalty MoovPark ↔ root.
 *
 * <p><b>WHY controller riêng (không nhập vào {@link PartnerRevenueController}):</b> doanh thu
 * xem theo khoảng ngày tuỳ ý, đối soát luôn theo THÁNG và có thêm khái niệm chiều chuyển
 * tiền — hai contract khác nhau, ghép chung sẽ phải nhồi tham số loại trừ nhau.</p>
 *
 * <p>Không nhận tenantId/branchId từ client: phạm vi suy từ người đăng nhập
 * ({@code CallerContextService}) — root thấy mọi chi nhánh, chi nhánh chỉ thấy dòng của
 * mình. Phân quyền role gom về {@code SecurityConfig} ({@code Endpoints.SETTLEMENT_ROUTES}).</p>
 */
@RestController
@RequestMapping("/api/partner/settlements")
@RequiredArgsConstructor
@Tag(name = "Partner - Settlements", description = "Đối soát root ↔ chi nhánh và royalty MoovPark")
public class PartnerSettlementController {

    private final SettlementService settlementService;

    @Operation(summary = "Đối soát root ↔ chi nhánh của một kỳ (YYYY-MM)")
    @GetMapping
    public ResponseEntity<SettlementReport> getBranchSettlement(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Kỳ đối soát, định dạng YYYY-MM. Bỏ trống = tháng này")
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(settlementService.getBranchSettlement(user, orCurrentMonth(period)));
    }

    @Operation(summary = "Kỳ royalty MoovPark ↔ root — CHỈ XEM (kỳ do MoovPark chốt)")
    @GetMapping("/royalty")
    public ResponseEntity<RoyaltyReport> getRoyaltySettlement(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Kỳ đối soát, định dạng YYYY-MM. Bỏ trống = tháng này")
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(settlementService.getRoyaltySettlement(user, orCurrentMonth(period)));
    }

    @Operation(summary = "Chốt kỳ đối soát của một chi nhánh — đóng băng số để chuyển tiền")
    @PostMapping("/branches/{branchId}/close")
    public ResponseEntity<SettlementReport> closePeriod(
            @AuthenticationPrincipal User user,
            @PathVariable Integer branchId,
            @Parameter(description = "Kỳ đối soát, định dạng YYYY-MM. Bỏ trống = tháng này")
            @RequestParam(required = false) String period
    ) {
        return ResponseEntity.ok(settlementService.closePeriod(user, branchId, orCurrentMonth(period)));
    }

    @Operation(summary = "Đánh dấu đã chuyển tiền cho một kỳ đã chốt (CLOSED → SETTLED)")
    @PostMapping("/{periodId}/settle")
    public ResponseEntity<SettlementReport> markSettled(
            @AuthenticationPrincipal User user,
            @PathVariable Long periodId,
            @RequestBody(required = false) MarkSettledRequest request
    ) {
        return ResponseEntity.ok(settlementService.markSettled(
                user, periodId, request == null ? null : request.proofUrl()));
    }

    /**
     * @param proofUrl ảnh/biên lai chuyển tiền — KHÔNG bắt buộc: nhiều chuỗi cấn trừ nội bộ
     *                 bằng bút toán, không có chứng từ ngân hàng để đính.
     */
    public record MarkSettledRequest(String proofUrl) {}

    /** Mặc định tháng hiện tại — FE mở trang không cần tự tính kỳ. */
    private String orCurrentMonth(String period) {
        return period == null || period.isBlank() ? YearMonth.now().toString() : period;
    }
}
