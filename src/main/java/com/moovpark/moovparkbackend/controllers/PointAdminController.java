package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.AdjustWalletRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.WalletReasonRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.CustomerView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.OrderPage;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PointsSummaryView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupPage;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.WalletDetailView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.services.points.PointAdminService;
import com.moovpark.moovparkbackend.services.points.PointCloseOutService;
import com.moovpark.moovparkbackend.services.points.PointCloseOutService.CloseOutPreview;
import com.moovpark.moovparkbackend.services.points.PointCloseOutService.CloseOutResult;
import com.moovpark.moovparkbackend.services.points.PointStaffAllowanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Quản lý ví điểm của tổ hợp (docs/WALLET_POINTS_PLAN.md W4, §5.1 — tab Tổng quan, Ví khách, Giao dịch).
 * Cửa ngoài ở URL mở cho chủ, lễ tân, kế toán; ai thấy / sửa gì do {@link PointAdminService} quyết.
 *
 * <p>Kỳ mặc định = tháng hiện tại, để màn hình mở ra luôn có số mà không phải chọn ngày.</p>
 */
@RestController
@RequestMapping("/api/partner/points")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT')")
@Tag(name = "Partner - Points admin", description = "Customer wallets, orders, top-ups, summary, order statement")
public class PointAdminController {

    private final CallerContextService callerContextService;
    private final PointAdminService adminService;
    private final PointCloseOutService closeOutService;
    private final PointStaffAllowanceService staffAllowanceService;
    private final TenantClock tenantClock;

    @Operation(summary = "Find parents / teachers of the complex by name, phone or email, with their balance")
    @GetMapping("/customers")
    public List<CustomerView> customers(@RequestParam(required = false) String q, @AuthenticationPrincipal User user) {
        return adminService.searchCustomers(callerContextService.resolve(user), q);
    }

    @Operation(summary = "Wallet detail: latest movements and orders (owner / accountant)")
    @GetMapping("/wallets/{walletId}")
    public WalletDetailView wallet(@PathVariable Integer walletId, @AuthenticationPrincipal User user) {
        return adminService.walletDetail(callerContextService.resolve(user), walletId);
    }

    @Operation(summary = "Lock a wallet: no new QR, no charge, no top-up")
    @PostMapping("/wallets/{walletId}/lock")
    public CustomerView lock(@PathVariable Integer walletId, @Valid @RequestBody WalletReasonRequest request,
                             @AuthenticationPrincipal User user) {
        return adminService.setLocked(callerContextService.resolve(user), user.getId(), walletId, true, request.reason());
    }

    @Operation(summary = "Unlock a wallet")
    @PostMapping("/wallets/{walletId}/unlock")
    public CustomerView unlock(@PathVariable Integer walletId, @Valid @RequestBody WalletReasonRequest request,
                               @AuthenticationPrincipal User user) {
        return adminService.setLocked(callerContextService.resolve(user), user.getId(), walletId, false, request.reason());
    }

    @Operation(summary = "Adjust paid points (±) or grant bonus points (owner only)")
    @PostMapping("/wallets/{walletId}/adjustments")
    public CustomerView adjust(@PathVariable Integer walletId, @Valid @RequestBody AdjustWalletRequest request,
                               @AuthenticationPrincipal User user) {
        return adminService.adjust(callerContextService.resolve(user), user.getId(), walletId, request);
    }

    @Operation(summary = "Point orders in a period (zone owners see their own zone only)")
    @GetMapping("/orders")
    public OrderPage orders(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                            @RequestParam(required = false) Integer sellerNodeId,
                            @RequestParam(required = false) PointOrderStatus status,
                            @RequestParam(required = false) Integer staffUserId,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size,
                            @AuthenticationPrincipal User user) {
        return adminService.orders(callerContextService.resolve(user), fromOrMonthStart(from, user), toOrToday(to, user),
                sellerNodeId, status, staffUserId, page, size);
    }

    /** Bảng kê đơn tiêu điểm — CSV, mỗi dòng một món (đối soát khu, §7.17). */
    @Operation(summary = "Order statement as CSV for unit settlement (one row per item)")
    @GetMapping("/orders/export")
    public ResponseEntity<byte[]> exportOrders(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer sellerNodeId,
            @AuthenticationPrincipal User user) {
        LocalDate f = fromOrMonthStart(from, user);
        LocalDate t = toOrToday(to, user);
        byte[] csv = adminService.exportOrdersCsv(callerContextService.resolve(user), f, t, sellerNodeId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"point-orders_" + f + "_" + t + ".csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv);
    }

    /** Bảng kê quà đổi bằng điểm thưởng; không phải hoá đơn. */
    @Operation(summary = "Reward gift statement as CSV")
    @GetMapping("/gifts/export")
    public ResponseEntity<byte[]> exportGifts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer sellerNodeId,
            @AuthenticationPrincipal User user) {
        LocalDate f = fromOrMonthStart(from, user);
        LocalDate t = toOrToday(to, user);
        byte[] csv = adminService.exportGiftsCsv(callerContextService.resolve(user), f, t, sellerNodeId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"point-gifts_" + f + "_" + t + ".csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv);
    }

    @Operation(summary = "Sales report: by day, by item, by staff (owner / accountant; zone owners see their zone)")
    @GetMapping("/reports/sales")
    public com.moovpark.moovparkbackend.dto.response.PointResponses.SalesReportView salesReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer sellerNodeId,
            @AuthenticationPrincipal User user) {
        return adminService.salesReport(callerContextService.resolve(user), fromOrMonthStart(from, user), toOrToday(to, user),
                sellerNodeId);
    }

    @Operation(summary = "One staff member's sales: by day, by item and orders (owner / accountant; zone owners see their zone)")
    @GetMapping("/reports/staff/{userId}")
    public com.moovpark.moovparkbackend.dto.response.PointResponses.StaffReportView staffReport(
            @PathVariable Integer userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer sellerNodeId,
            @AuthenticationPrincipal User user) {
        return adminService.staffReport(callerContextService.resolve(user), userId, fromOrMonthStart(from, user),
                toOrToday(to, user), sellerNodeId);
    }

    @Operation(summary = "Paid top-ups in a period (owner / accountant)")
    @GetMapping("/topups")
    public TopupPage topups(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size,
                            @AuthenticationPrincipal User user) {
        return adminService.topups(callerContextService.resolve(user), fromOrMonthStart(from, user), toOrToday(to, user), page, size);
    }

    /** §7.17: sửa sai của nhân viên, không phải hoàn tiền cho khách. */
    @Operation(summary = "Void a top-up made by mistake: take its points back and cancel its invoice (owner / accountant)")
    @PostMapping("/topups/{topupId}/void")
    public TopupView voidTopup(@PathVariable Integer topupId, @Valid @RequestBody WalletReasonRequest request,
                               @AuthenticationPrincipal User user) {
        return adminService.voidTopup(callerContextService.resolve(user), user.getId(), topupId, request.reason());
    }

    /** §7.17: hoá đơn VAT lập lúc nạp — kế toán xuất theo bảng này. */
    @Operation(summary = "Top-up statement as CSV for invoicing (owner / accountant)")
    @GetMapping("/topups/export")
    public ResponseEntity<byte[]> exportTopups(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        LocalDate f = fromOrMonthStart(from, user);
        LocalDate t = toOrToday(to, user);
        byte[] csv = adminService.exportTopupsCsv(callerContextService.resolve(user), f, t);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"point-topups_" + f + "_" + t + ".csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv);
    }

    @Operation(summary = "Points overview: outstanding points, top-ups, spending by seller (owner / accountant)")
    @GetMapping("/reports/summary")
    public PointsSummaryView summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                     @AuthenticationPrincipal User user) {
        return adminService.summary(callerContextService.resolve(user), fromOrMonthStart(from, user), toOrToday(to, user));
    }

    @Operation(summary = "Close-out preview: points still to refund and what blocks closing (owner)")
    @GetMapping("/close-out")
    public CloseOutPreview closeOutPreview(@AuthenticationPrincipal User user) {
        return closeOutService.preview(callerContextService.resolve(user));
    }

    /** §7.15: chương trình phải tắt trước; hoàn mọi ví, huỷ lần nạp chờ. Chi tiền ngoài hệ thống theo bảng kê hoàn. */
    @Operation(summary = "Close the points wallets: refund every wallet and cancel pending top-ups (owner)")
    @PostMapping("/close-out")
    public CloseOutResult closeOut(@Valid @RequestBody WalletReasonRequest request, @AuthenticationPrincipal User user) {
        return closeOutService.closeOut(callerContextService.resolve(user), user.getId(), request.reason());
    }

    @Operation(summary = "Refund statement as CSV: every refund in the period, with the amount to pay back")
    @GetMapping("/refunds/export")
    public ResponseEntity<byte[]> exportRefunds(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        LocalDate f = fromOrMonthStart(from, user);
        LocalDate t = toOrToday(to, user);
        byte[] csv = closeOutService.refundsCsv(callerContextService.resolve(user), f, t);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"point-refunds_" + f + "_" + t + ".csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv);
    }

    /** §7.17: phát ngay điểm phúc lợi tháng này cho giáo viên chưa nhận (chạy lại an toàn). */
    @Operation(summary = "Grant this month's staff points now to teachers who have not received them (owner)")
    @PostMapping("/staff-allowance/run")
    public PointStaffAllowanceService.RunResult runStaffAllowance(@AuthenticationPrincipal User user) {
        return staffAllowanceService.runNow(callerContextService.resolve(user));
    }

    /** §7.17: bảng kê điểm phúc lợi một tháng — kế toán kê khai thuế TNCN. */
    @Operation(summary = "Staff points statement for a month as CSV (owner / accountant)")
    @GetMapping("/staff-allowance/export")
    public ResponseEntity<byte[]> exportStaffAllowance(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") java.time.YearMonth month,
            @AuthenticationPrincipal User user) {
        byte[] csv = staffAllowanceService.exportCsv(callerContextService.resolve(user), month);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"staff-points_"
                        + (month != null ? month : "current") + ".csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body(csv);
    }

    private LocalDate fromOrMonthStart(LocalDate from, User user) {
        return from != null ? from : tenantClock.today(callerContextService.resolve(user).rootId()).withDayOfMonth(1);
    }

    private LocalDate toOrToday(LocalDate to, User user) {
        return to != null ? to : tenantClock.today(callerContextService.resolve(user).rootId());
    }
}
