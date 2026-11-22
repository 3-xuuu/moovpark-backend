package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ResolveUnappliedPaymentRequest;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.ReceivablePage;
import com.moovpark.moovparkbackend.dto.response.CollectionHubResponses.TransactionPage;
import com.moovpark.moovparkbackend.dto.response.UnappliedPaymentResponses;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.CollectionHubService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.UnappliedPaymentService;
import com.moovpark.moovparkbackend.services.TuitionReminderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Hub "Thu tiền" — docs/COLLECTION_HUB_PLAN.md đợt C. Route: {@code Endpoints.COLLECTION_ROUTES}
 * (CENTER/COMPLEX/PARTNER/RECEPTION/ACCOUNTANT — cùng nhóm với hàng chờ chuyển khoản).
 *
 * <p>Scope: mặc định caller + zone con (root nhìn cả cây); truyền {@code partnerId} (zone
 * đang chọn ở header) để xem đúng 1 chi nhánh — kiểm tra ownsNode như PartnerInvoiceController.</p>
 */
@RestController
@RequestMapping("/api/partner/collection")
@RequiredArgsConstructor
@Tag(name = "Partner - Collection Hub", description = "Receivables and payment attempts")
public class CollectionHubController {

    private final CollectionHubService collectionHubService;
    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;
    private final UnappliedPaymentService unappliedPaymentService;
    private final FinanceSettingsService financeSettingsService;
    private final TuitionReminderService tuitionReminderService;

    @Operation(summary = "Tiền đã vào cổng nhưng chưa áp được vào đơn — status OPEN|RESOLVED|ALL")
    @GetMapping("/unapplied-payments")
    public ResponseEntity<Page<UnappliedPaymentResponses.Row>> unappliedPayments(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false, defaultValue = "OPEN") String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(unappliedPaymentService.list(
                scope(user, partnerId), normalize(status),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))));
    }

    @Operation(summary = "Số khoản tiền chưa áp được đang mở — badge menu")
    @GetMapping("/unapplied-payments/open-count")
    public ResponseEntity<Map<String, Long>> unappliedOpenCount(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(Map.of("count", unappliedPaymentService.countOpen(scope(user, partnerId))));
    }

    /**
     * Đóng một khoản — chỉ người được phép xác nhận tiền ({@code finance_settings.confirmRoles}), cùng cửa với
     * {@code confirm-invoice}: đóng khoản này là quyết định về tiền (đã xử lý / đã hoàn), không phải thao tác xem.
     */
    @Operation(summary = "Đóng một khoản tiền chưa áp được (đã xử lý tay / đã hoàn ngoài hệ thống), ghi chú bắt buộc")
    @PatchMapping("/unapplied-payments/{id}/resolve")
    public ResponseEntity<UnappliedPaymentResponses.Row> resolveUnappliedPayment(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @Valid @RequestBody ResolveUnappliedPaymentRequest request,
            @AuthenticationPrincipal User user) {
        financeSettingsService.assertCanConfirmPayments(user);
        return ResponseEntity.ok(unappliedPaymentService.resolve(
                id, scope(user, partnerId), request.resolution(), request.note(), user.getId()));
    }

    @Operation(summary = "Khoản phải thu (tuition_charges) — status DRAFT|DUE|OVERDUE|PAID|CANCELLED|ALL")
    @GetMapping("/receivables")
    public ResponseEntity<ReceivablePage> receivables(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(collectionHubService.listReceivables(
                scope(user, partnerId), normalize(status), q, page, size));
    }

    public record RemindRequest(List<Integer> chargeIds) {}

    @Operation(summary = "Gửi nhắc thanh toán cho các khoản phải thu đang DUE")
    @PostMapping("/receivables/remind")
    public Map<String, Object> remind(@RequestParam(required = false) Integer partnerId,
                                      @RequestBody RemindRequest request,
                                      @AuthenticationPrincipal User user) {
        var result = tuitionReminderService.remind(scope(user, partnerId), request.chargeIds());
        return Map.of("sent", result.sent(), "skippedRecent", result.skippedRecent());
    }

    /** TC-E-04: receivables export for the accountant's collection workbook. */
    @Operation(summary = "Xuất CSV khoản phải thu theo bộ lọc hiện tại")
    @GetMapping(value = "/receivables/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<byte[]> exportReceivables(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @AuthenticationPrincipal User user) {
        var page = collectionHubService.listReceivables(scope(user, partnerId), normalize(status), q, 0, 100_000);
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("id,student,parent,class,plan,amount,currency,dueDate,status,overdue,agingDays,agingBucket\n");
        for (var r : page.items()) {
            csv.append(r.id()).append(',')
                    .append(csv(r.studentName())).append(',')
                    .append(csv(r.parentName())).append(',')
                    .append(csv(r.className())).append(',')
                    .append(csv(r.planName())).append(',')
                    .append(r.totalAmount() == null ? "" : r.totalAmount().toPlainString()).append(',')
                    .append(csv(r.currencyCode())).append(',')
                    .append(r.dueDate() == null ? "" : r.dueDate()).append(',')
                    .append(csv(r.status())).append(',')
                    .append(r.overdue()).append(',')
                    .append(r.agingDays()).append(',')
                    .append(csv(r.agingBucket())).append('\n');
        }
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"receivables-" + java.time.LocalDate.now() + ".csv\"")
                .body(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String csv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\"" : escaped;
    }

    @Operation(summary = "Giao dịch = link online + ảnh chuyển khoản — kind ONLINE|MANUAL, status PENDING|SUCCEEDED|FAILED|EXPIRED|CANCELLED|REJECTED")
    @GetMapping("/transactions")
    public ResponseEntity<TransactionPage> transactions(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(collectionHubService.listTransactions(
                scope(user, partnerId), normalize(kind), normalize(status), q, page, size));
    }

    private List<Integer> scope(User user, Integer partnerId) {
        CallerContext ctx = callerContextService.resolve(user);
        if (partnerId != null) {
            if (!callerContextService.ownsNode(ctx, partnerId)) {
                throw new ForbiddenException("Selected branch is outside your tenant scope.");
            }
            return List.of(partnerId);
        }
        List<Integer> ids = new ArrayList<>();
        ids.add(ctx.partnerId());
        ids.addAll(partnerRepository.findIdsByParentId(ctx.partnerId()));
        return ids;
    }

    /** "ALL"/rỗng → null (không lọc). */
    private static String normalize(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() || "ALL".equalsIgnoreCase(t) ? null : t;
    }
}
