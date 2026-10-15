package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.AppTopupRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.PayTokenRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.SaveCardRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.SetPinRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.AppCatalogItemView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.BonusLotView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.LedgerEntryView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PayTokenView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PinStatusView;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PackageView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.WalletView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointCardService;
import com.moovpark.moovparkbackend.services.points.PointMoovPassPayService;
import com.moovpark.moovparkbackend.services.points.PointNameTranslations;
import com.moovpark.moovparkbackend.services.points.PointRedemptionService;
import com.moovpark.moovparkbackend.services.points.PointRewardService;
import com.moovpark.moovparkbackend.services.points.PointTopupService;
import com.moovpark.moovparkbackend.services.points.PointOwnerResolver;
import com.moovpark.moovparkbackend.services.points.PointOwnerResolver.Owner;
import com.moovpark.moovparkbackend.services.points.PointReceiptService;
import com.moovpark.moovparkbackend.services.points.PointReceiptPdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Ví điểm trên app phụ huynh / giáo viên (docs/WALLET_POINTS_PLAN.md W2: xem ví, gói, nạp).
 *
 * <p><b>WHY không nhận parentId / teacherId như các API app khác:</b> chủ ví suy từ token
 * ({@code CallerContext}) — mỗi người chỉ có đúng một ví ở tổ hợp của mình, không có gì để chọn.
 * Chuyển khoản + ảnh đi qua luồng chung {@code /api/app/manual-payments} với
 * {@code sourceType=POINT_TOPUP}, {@code sourceRefId} = id lần nạp.</p>
 */
@RestController
@RequestMapping("/api/app/points")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('PARENT','TEACHER')")
@Tag(name = "App - Points", description = "Points wallet for parents and teachers: balance, packages, top-ups")
public class AppPointsController {

    private final CallerContextService callerContextService;
    private final PointTopupService topupService;
    private final PointOwnerResolver ownerResolver;
    private final PointRedemptionService redemptionService;
    private final PointCardService cardService;
    private final PointMoovPassPayService moovPassPayService;
    private final PointRewardService rewardService;
    private final PointReceiptService receiptService;
    private final PointReceiptPdfService receiptPdfService;

    @Operation(summary = "Caller's points wallet; available=false when the complex has no points program")
    @GetMapping("/wallet")
    public WalletView wallet(@RequestParam(required = false) String lang, @AuthenticationPrincipal User user) {
        return topupService.wallet(owner(user), PointNameTranslations.lang(lang));
    }

    @Operation(summary = "Active top-up packages of the caller's complex")
    @GetMapping("/packages")
    public List<PackageView> packages(@RequestParam(required = false) String lang, @AuthenticationPrincipal User user) {
        return topupService.packages(owner(user), PointNameTranslations.lang(lang));
    }

    @Operation(summary = "Caller's latest 50 top-ups")
    @GetMapping("/topups")
    public List<TopupView> topups(@AuthenticationPrincipal User user) {
        return topupService.listForOwner(owner(user));
    }

    @Operation(summary = "Start a top-up from a package (PENDING until paid)")
    @PostMapping("/topups")
    @ResponseStatus(HttpStatus.CREATED)
    public TopupView createTopup(@Valid @RequestBody AppTopupRequest request, @AuthenticationPrincipal User user) {
        return topupService.createAppTopup(owner(user), request.packageId());
    }

    @Operation(summary = "Payment link on the complex's gateway for a PENDING top-up")
    @PostMapping("/topups/{topupId}/payment-intent")
    public PaymentIntentResponse createPaymentIntent(@PathVariable Integer topupId,
                                                     @AuthenticationPrincipal User user) {
        return topupService.createPaymentIntent(owner(user), topupId);
    }

    @Operation(summary = "Cancel a top-up that is still PENDING (not while a transfer receipt is under review)")
    @PostMapping("/topups/{topupId}/cancel")
    public TopupView cancelTopup(@PathVariable Integer topupId, @AuthenticationPrincipal User user) {
        return topupService.cancelAppTopup(owner(user), topupId);
    }

    // ───────────────────────────── W3: trả bằng điểm ─────────────────────────────

    @Operation(summary = "Issue a one-time QR (90 s) to pay with points; PIN needed above the no-PIN limit")
    @PostMapping("/pay-tokens")
    @ResponseStatus(HttpStatus.CREATED)
    public PayTokenView issuePayToken(@Valid @RequestBody PayTokenRequest request, @AuthenticationPrincipal User user) {
        return redemptionService.issuePayToken(owner(user), request);
    }

    @Operation(summary = "Whether a payment PIN is set, and the no-PIN limit of the complex")
    @GetMapping("/pin")
    public PinStatusView pinStatus(@AuthenticationPrincipal User user) {
        return redemptionService.pinStatus(owner(user));
    }

    @Operation(summary = "Set or change the payment PIN (current PIN required when one is set)")
    @PutMapping("/pin")
    public PinStatusView setPin(@Valid @RequestBody SetPinRequest request, @AuthenticationPrincipal User user) {
        return redemptionService.setPin(owner(user), request);
    }

    @Operation(summary = "Latest 50 wallet movements")
    @GetMapping("/ledger")
    public List<LedgerEntryView> ledger(@AuthenticationPrincipal User user) {
        return redemptionService.ledger(owner(user));
    }

    @Operation(summary = "Caller's live bonus-point lots, soonest expiry first")
    @GetMapping("/bonus-lots")
    public List<BonusLotView> bonusLots(@AuthenticationPrincipal User user) {
        return redemptionService.bonusLots(owner(user));
    }

    @Operation(summary = "Parent's MoovPass cards and whether each may pay with points (W6)")
    @GetMapping("/cards")
    public List<PointCardService.CardView> cards(@AuthenticationPrincipal User user) {
        return cardService.listForParent(owner(user));
    }

    @Operation(summary = "Turn paying with a MoovPass card on or off and set its daily points limit")
    @PutMapping("/cards/{keyId}")
    public PointCardService.CardView saveCard(@PathVariable Integer keyId, @Valid @RequestBody SaveCardRequest request,
                                              @AuthenticationPrincipal User user) {
        return cardService.save(owner(user), keyId, request.enabled(), request.dailyLimitPoints());
    }

    @Operation(summary = "Points needed to pay an approved MoovPass session top-up (W6)")
    @GetMapping("/moovpass-topups/{requestId}/quote")
    public java.util.Map<String, Integer> moovPassTopUpQuote(@PathVariable Integer requestId,
                                                             @AuthenticationPrincipal User user) {
        return java.util.Map.of("points", moovPassPayService.quotePoints(owner(user), requestId));
    }

    @Operation(summary = "Pay an approved MoovPass session top-up with paid points (W6)")
    @PostMapping("/moovpass-topups/{requestId}/pay")
    public PointMoovPassPayService.PayResult payMoovPassTopUp(@PathVariable Integer requestId,
                                                              @AuthenticationPrincipal User user) {
        return moovPassPayService.pay(owner(user), requestId);
    }

    @Operation(summary = "Learning reward rules that are on — how a child earns bonus points (W6)")
    @GetMapping("/reward-rules")
    public List<PointRewardService.RuleView> rewardRules(@AuthenticationPrincipal User user) {
        return rewardService.appRules(owner(user));
    }

    @Operation(summary = "Teacher: monthly allowance, used points and the children the teacher teaches (W6)")
    @GetMapping("/teacher-rewards")
    public PointRewardService.TeacherRewardsView teacherRewards(@AuthenticationPrincipal User user) {
        return rewardService.teacherView(owner(user));
    }

    @Operation(summary = "Teacher: give bonus points to a child they teach, within the monthly allowance (W6)")
    @PostMapping("/teacher-rewards")
    public PointRewardService.TeacherRewardsView giveTeacherReward(@RequestBody PointRewardService.TeacherGrantRequest request,
                                                                   @AuthenticationPrincipal User user) {
        return rewardService.teacherGrant(owner(user), request);
    }

    @Operation(summary = "Items sold for points in the caller's complex")
    @GetMapping("/catalog")
    public List<AppCatalogItemView> catalog(@RequestParam(required = false) String lang, @AuthenticationPrincipal User user) {
        return redemptionService.catalog(owner(user), PointNameTranslations.lang(lang));
    }

    @GetMapping("/orders/{orderId}/receipt")
    public PointReceiptService.ReceiptView orderReceipt(@PathVariable Integer orderId,
                                                        @AuthenticationPrincipal User user) {
        return receiptService.appOrder(owner(user), orderId);
    }

    @GetMapping("/orders/{orderId}/receipt.pdf")
    public ResponseEntity<byte[]> orderReceiptPdf(@PathVariable Integer orderId,
                                                   @RequestParam(required = false) String lang,
                                                   @AuthenticationPrincipal User user) {
        return pdf(receiptService.appOrder(owner(user), orderId), lang);
    }

    @GetMapping("/topups/{topupId}/receipt")
    public PointReceiptService.ReceiptView topupReceipt(@PathVariable Integer topupId,
                                                        @AuthenticationPrincipal User user) {
        return receiptService.appTopup(owner(user), topupId);
    }

    @GetMapping("/topups/{topupId}/receipt.pdf")
    public ResponseEntity<byte[]> topupReceiptPdf(@PathVariable Integer topupId,
                                                   @RequestParam(required = false) String lang,
                                                   @AuthenticationPrincipal User user) {
        return pdf(receiptService.appTopup(owner(user), topupId), lang);
    }

    @PostMapping("/topups/{topupId}/company-invoice")
    public PointReceiptService.ReceiptView requestCompanyInvoice(
            @PathVariable Integer topupId,
            @RequestBody PointReceiptService.CompanyInvoiceRequest request,
            @AuthenticationPrincipal User user) {
        return receiptService.requestCompanyInvoice(owner(user), topupId, request);
    }

    /** {@code lang} = ngôn ngữ app của khách; không gửi thì tiếng Anh. */
    private ResponseEntity<byte[]> pdf(PointReceiptService.ReceiptView receipt, String lang) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + receipt.receiptNo() + ".pdf\"")
                .body(receiptPdfService.render(receipt, PointNameTranslations.lang(lang)));
    }

    private Owner owner(User user) {
        return ownerResolver.resolve(callerContextService.resolve(user));
    }
}
