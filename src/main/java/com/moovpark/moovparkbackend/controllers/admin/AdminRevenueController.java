package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.AdminRevenueReport;
import com.moovpark.moovparkbackend.services.royalty.AdminRevenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.finance.AccountingScopeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Doanh thu toàn nền tảng — SYSTEM_ADMIN.
 *
 * <p><b>WHY endpoint riêng thay vì mở rộng /api/statistics/admin/dashboard?</b>
 * Dashboard đó là màn vận hành (học sinh/giáo viên/keys) và đã trả về payload
 * lớn; nhồi thêm 3 dòng tiền sẽ làm mọi lần mở dashboard phải quét cả
 * invoice_subscriptions và affiliate_commissions dù người xem chỉ muốn xem số
 * học sinh. Tách endpoint để trang tài chính trả tiền tính toán của chính nó.</p>
 *
 * <p><b>WHY gộp SYSTEM_ACCOUNTANT?</b> Kế toán hệ thống đã quản hoá đơn
 * subscription; báo cáo dòng tiền là đúng phạm vi công việc của họ. Không mở cho
 * SYSTEM_SALES — họ chỉ nên thấy deal của mình, không phải P&L toàn nền tảng.</p>
 */
@RestController
@RequestMapping("/api/admin/revenue")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','SYSTEM_ACCOUNTANT')")
@Tag(name = "Admin · Revenue", description = "Doanh thu toàn nền tảng (SYSTEM_ADMIN)")
public class AdminRevenueController {

    private final AdminRevenueService adminRevenueService;
    private final AccountingScopeService scopeService;
    private final com.moovpark.moovparkbackend.services.RevenueLedgerRowsService ledgerRowsService;

    /** TC-E-13. SYSTEM_ADMIN only (stricter than the class): raw rows are not part of the accountant's country-narrowed report. */
    @Operation(summary = "Ledger rows (paged) of one root partner's tenant tree")
    @GetMapping("/ledger")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.RevenueResponses.LedgerPage> ledger(
            @RequestParam Integer rootPartnerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ledgerRowsService.forRoot(rootPartnerId, from, to, currency, page, size));
    }

    @Operation(summary = "Báo cáo doanh thu nền tảng: phí nền tảng + subscription − hoa hồng")
    @GetMapping
    public ResponseEntity<AdminRevenueReport> getReport(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        // Mặc định 30 ngày gần nhất — khớp default của các endpoint statistics khác.
        if (fromDate == null) fromDate = LocalDate.now().minusDays(30);
        if (toDate == null) toDate = LocalDate.now();

        return ResponseEntity.ok(adminRevenueService.build(fromDate, toDate, scopeService.of(user).narrowedTo(country)));
    }
}
