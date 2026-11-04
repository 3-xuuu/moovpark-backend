package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.ApproveQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.CreateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.RejectQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.UpdateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.UpsertDiscountPolicy;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.DiscountPolicyView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.PlanOptionView;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteDetail;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuotePage;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteSendResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmQuotePdfService;
import com.moovpark.moovparkbackend.services.crm.CrmQuoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Báo giá và khung chiết khấu (Phase D).
 *
 * <p>Cổng {@code /api/admin/crm/**} đã giới hạn 3 role nội bộ; ở đây {@code @PreAuthorize} thu hẹp thêm: đọc cho mọi
 * nhân viên CRM, ghi báo giá cho sales/admin, sửa khung chiết khấu chỉ admin. Mọi route có id đi qua
 * {@link CrmAccessGuard}: báo giá ngoài phạm vi trả 404 như báo giá không tồn tại.</p>
 */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM quotes", description = "Báo giá, duyệt chiết khấu và khung chiết khấu — nội bộ Moov")
public class AdminCrmQuoteController {

    private final CrmQuoteService quoteService;
    private final CrmQuotePdfService quotePdfService;
    private final CrmAccessGuard guard;

    @Operation(summary = "Danh sách báo giá trong phạm vi (lọc trạng thái/deal/nước/người tạo/q)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/quotes")
    public ResponseEntity<QuotePage> list(@AuthenticationPrincipal User user,
                                          @RequestParam(required = false) CrmQuoteStatus status,
                                          @RequestParam(required = false) Integer dealId,
                                          @RequestParam(required = false) String country,
                                          @RequestParam(required = false) Integer createdBy,
                                          @RequestParam(required = false) String q,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(quoteService.list(guard.scopeOf(user), status, dealId, country, createdBy, q, page, size));
    }

    @Operation(summary = "[CRM] Catalog gói cho form báo giá: giá THÁNG/NĂM theo tiền tệ của nước")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/quotes/plan-options")
    public ResponseEntity<List<PlanOptionView>> planOptions(@RequestParam(defaultValue = "VN") String country) {
        return ResponseEntity.ok(quoteService.planOptions(country));
    }

    @Operation(summary = "[SALES] Tạo báo giá nháp, chụp giá hiện hành")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/quotes")
    public ResponseEntity<QuoteDetail> create(@AuthenticationPrincipal User user,
                                              @Valid @RequestBody CreateQuote request) {
        var deal = guard.requireDeal(request.dealId(), user);
        var result = quoteService.createOrReplay(deal, request, user.getId());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.detail());
    }

    @Operation(summary = "Chi tiết báo giá, dòng và lịch sử duyệt")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/quotes/{id}")
    public ResponseEntity<QuoteDetail> detail(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(quoteService.detail(guard.requireQuote(id, user), guard.scopeOf(user)));
    }

    @Operation(summary = "[SALES] Sửa báo giá nháp (báo giá đã duyệt sẽ về nháp)")
    @PreAuthorize(CrmAccess.SALES)
    @PutMapping("/quotes/{id}")
    public ResponseEntity<QuoteDetail> update(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                              @Valid @RequestBody UpdateQuote request) {
        guard.requireQuote(id, user);
        return ResponseEntity.ok(quoteService.update(id, request, user.getId(), guard.scopeOf(user)));
    }

    @Operation(summary = "[SALES] Gửi duyệt: tự duyệt nếu trong khung rep, còn lại vào PENDING_L1")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/quotes/{id}/submit")
    public ResponseEntity<QuoteDetail> submit(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireQuote(id, user);
        return ResponseEntity.ok(quoteService.submit(id, user));
    }

    @Operation(summary = "Duyệt cấp hiện tại (L1: giám đốc nước, L2: HQ). Không tự duyệt báo giá của mình")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/quotes/{id}/approve")
    public ResponseEntity<QuoteDetail> approve(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                               @Valid @RequestBody(required = false) ApproveQuote request) {
        guard.requireQuote(id, user);
        String reason = request == null ? null : request.reason();
        return ResponseEntity.ok(quoteService.approve(id, user, guard.scopeOf(user), reason));
    }

    @Operation(summary = "Từ chối báo giá đang chờ duyệt")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/quotes/{id}/reject")
    public ResponseEntity<QuoteDetail> reject(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                              @Valid @RequestBody RejectQuote request) {
        guard.requireQuote(id, user);
        return ResponseEntity.ok(quoteService.reject(id, user, guard.scopeOf(user), request.reason()));
    }

    @Operation(summary = "[SALES] Gửi khách: chuyển SENT và trả link ký (chưa gửi email thật)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/quotes/{id}/send")
    public ResponseEntity<QuoteSendResult> send(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireQuote(id, user);
        return ResponseEntity.ok(quoteService.send(id, user));
    }

    @Operation(summary = "PDF báo giá (vi/en). Thiếu pháp nhân của nước thì dùng APP_CRM_SENDER_IDENTITY")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping(value = "/quotes/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                      @RequestParam(required = false) String lang) {
        var quote = guard.requireQuote(id, user);
        byte[] body = quotePdfService.render(quote, lang);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + quote.getQuoteNo() + ".pdf\"")
                .body(body);
    }

    @Operation(summary = "[ADMIN] Danh sách khung chiết khấu")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/discount-policies")
    public ResponseEntity<List<DiscountPolicyView>> policies() {
        return ResponseEntity.ok(quoteService.policies());
    }

    @Operation(summary = "[ADMIN] Đặt/sửa khung chiết khấu (country/planId null = toàn cầu/mọi gói)")
    @PreAuthorize(CrmAccess.ADMIN)
    @PutMapping("/discount-policies")
    public ResponseEntity<DiscountPolicyView> upsertPolicy(@AuthenticationPrincipal User user,
                                                          @Valid @RequestBody UpsertDiscountPolicy request) {
        return ResponseEntity.ok(quoteService.upsertPolicy(request, user.getId()));
    }
}
