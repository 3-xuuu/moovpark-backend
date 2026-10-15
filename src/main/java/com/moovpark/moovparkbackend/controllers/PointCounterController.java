package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.ChargeRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.CounterTopupRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.ResolvePayTokenRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.VoidOrderRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.OrderView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PayTokenPreview;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ShiftDayRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ShiftSummaryView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.services.points.PointRedemptionService;
import com.moovpark.moovparkbackend.services.points.PointTopupService;
import com.moovpark.moovparkbackend.services.points.PointReceiptService;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Quầy thu điểm (docs/WALLET_POINTS_PLAN.md §4.1, §4.2, §5.2): nạp tại quầy (W2); quét QR, trừ điểm,
 * huỷ đơn, chốt ca (W3).
 *
 * <p>Cửa ngoài ở URL ({@code Endpoints.POINTS_POS_ROUTES}) mở cho chủ, lễ tân, kế toán; ai được nạp
 * (chủ tổ hợp, lễ tân và kế toán GẮN TỔ HỢP) do {@link PointTopupService#counterTopup} quyết; ai trừ điểm ở
 * quầy nào (chủ tổ hợp / lễ tân gắn tổ hợp: mọi quầy; chủ khu / lễ tân gắn khu: quầy của khu) do
 * {@link PointRedemptionService} quyết.</p>
 */
@RestController
@RequestMapping("/api/partner/points/pos")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT','CASHIER')")
@Tag(name = "Partner - Points counter", description = "Points counter: top up at the desk")
public class PointCounterController {

    private final CallerContextService callerContextService;
    private final PointTopupService topupService;
    private final PointRedemptionService redemptionService;
    private final TenantClock tenantClock;
    private final PointReceiptService receiptService;

    @Operation(summary = "Top up a parent / teacher wallet at the counter after collecting cash or a transfer")
    @PostMapping("/topups")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT')")
    public TopupView counterTopup(@Valid @RequestBody CounterTopupRequest request,
                                  @AuthenticationPrincipal User user) {
        return topupService.counterTopup(callerContextService.resolve(user), user.getId(), request);
    }

    @Operation(summary = "Scan a customer's QR: who pays and how many points are usable at this counter")
    @PostMapping("/resolve")
    public PayTokenPreview resolve(@Valid @RequestBody ResolvePayTokenRequest request,
                                   @AuthenticationPrincipal User user) {
        return redemptionService.resolve(callerContextService.resolve(user), request.token(), request.sellerNodeId());
    }

    /**
     * WHY khoá chống bấm 2 lần ở header {@code Idempotency-Key}: mạng quầy chập chờn thì máy gửi lại
     * nguyên request — cùng khoá trả lại đơn cũ, không trừ lần hai.
     */
    @Operation(summary = "Take points for an order (header Idempotency-Key required)")
    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderView charge(@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                            @Valid @RequestBody ChargeRequest request,
                            @AuthenticationPrincipal User user) {
        return redemptionService.charge(callerContextService.resolve(user), user.getId(), idempotencyKey, request);
    }

    @Operation(summary = "Void an order: points back to the wallet, revenue reversed")
    @PostMapping("/orders/{orderId}/void")
    public OrderView voidOrder(@PathVariable Integer orderId, @Valid @RequestBody VoidOrderRequest request,
                               @AuthenticationPrincipal User user) {
        return redemptionService.voidOrder(callerContextService.resolve(user), user.getId(), orderId, request.reason());
    }

    @Operation(summary = "Shift summary of the caller for a day (orders taken, counter top-ups by method)")
    @GetMapping("/shift-summary")
    public ShiftSummaryView shiftSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal User user) {
        var ctx = callerContextService.resolve(user);
        return redemptionService.shiftSummary(ctx, user.getId(),
                date != null ? date : tenantClock.today(ctx.rootId()));
    }

    @Operation(summary = "Daily history of the caller's own shifts (last N days, default 30, max 90)")
    @GetMapping("/shift-history")
    public List<ShiftDayRow> shiftHistory(@RequestParam(defaultValue = "30") int days,
                                          @AuthenticationPrincipal User user) {
        return redemptionService.shiftHistory(callerContextService.resolve(user), user.getId(), days);
    }

    @GetMapping("/orders/{orderId}/receipt")
    public PointReceiptService.ReceiptView orderReceipt(@PathVariable Integer orderId,
                                                        @RequestParam(defaultValue = "false") boolean copy,
                                                        @AuthenticationPrincipal User user) {
        return receiptService.staffOrder(callerContextService.resolve(user), user.getId(), orderId, copy);
    }

    @GetMapping("/topups/{topupId}/receipt")
    public PointReceiptService.ReceiptView topupReceipt(@PathVariable Integer topupId,
                                                        @RequestParam(defaultValue = "false") boolean copy,
                                                        @AuthenticationPrincipal User user) {
        return receiptService.staffTopup(callerContextService.resolve(user), user.getId(), topupId, copy);
    }

    @PostMapping("/topups/{topupId}/company-invoice")
    public PointReceiptService.ReceiptView requestCompanyInvoice(
            @PathVariable Integer topupId,
            @RequestBody PointReceiptService.CompanyInvoiceRequest request,
            @AuthenticationPrincipal User user) {
        return receiptService.requestCompanyInvoice(callerContextService.resolve(user), user.getId(), topupId, request);
    }

    @GetMapping("/receipts/search")
    public PointReceiptService.ReceiptView searchReceipt(@RequestParam String receiptNo,
                                                         @RequestParam(defaultValue = "true") boolean copy,
                                                         @AuthenticationPrincipal User user) {
        return receiptService.search(callerContextService.resolve(user), user.getId(), receiptNo, copy);
    }
}
