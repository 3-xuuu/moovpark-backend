package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.request.PointRequests.CounterTopupRequest;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PackageView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.TopupView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.WalletView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.PointTopupPackage;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.ManualPaymentProofRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupPackageRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.payment.ManualPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionReferenceCode;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.points.PointOwnerResolver.Owner;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Nạp điểm — ví điểm đợt W2 (docs/WALLET_POINTS_PLAN.md §4.1). Ba kênh, một chỗ áp tiền:
 *
 * <ul>
 *   <li><b>App + cổng:</b> khách chọn gói → {@link #createAppTopup} → {@link #createPaymentIntent} (merchant
 *       của ROOT) → webhook → {@link #applyOnlinePayment}.</li>
 *   <li><b>App + chuyển khoản:</b> phụ huynh nộp ảnh qua luồng chung {@code /api/app/manual-payments}
 *       (sourceType {@code POINT_TOPUP}) → người có quyền duyệt → {@link #applyManualPayment}.</li>
 *   <li><b>Tại quầy:</b> {@link #counterTopup} — thu tiền rồi nạp ngay trong một transaction.</li>
 * </ul>
 *
 * <p>Cả ba kết thúc ở {@link #settle}: cộng điểm qua {@link PointWalletService#creditPaidTopUp}, lập
 * hoá đơn CONFIRMED, đánh dấu PAID và ghi doanh thu {@code POINT_TOPUP} của root. Từ §7.17 nạp điểm là
 * BÁN: doanh thu và hoá đơn VAT lập lúc nạp (kế toán chọn thuế suất khi xuất, theo bảng kê lần nạp); khách
 * không được hoàn tiền. Nhân viên nạp nhầm thì chủ / kế toán huỷ bằng {@link #voidPaid}.</p>
 *
 * <p><b>WHY không cần duyệt như nạp buổi MoovPass:</b> giá cố định theo gói, không có gì để tư vấn
 * hay giảm giá — duyệt chỉ làm chậm khách.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointTopupService implements TuitionPaymentApplier, ManualPaymentApplier {

    private final PointTopupRepository topupRepository;
    private final PointTopupPackageRepository packageRepository;
    private final PointProgramRepository programRepository;
    private final PointWalletRepository walletRepository;
    private final PointWalletService walletService;
    private final PointsAccessGuard accessGuard;
    private final PointCampaignService campaignService;
    private final PointProgramService programService;
    private final FinanceSettingsService financeSettingsService;
    private final PointOwnerResolver ownerResolver;
    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final InvoiceRepository invoiceRepository;
    private final TuitionPaymentIntentRepository intentRepository;
    private final ManualPaymentProofRepository proofRepository;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final PointOwnerNotificationService ownerNotificationService;
    private final com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository ledgerRepository;
    private final com.moovpark.moovparkbackend.services.RevenueLedgerService revenueLedgerService;
    private final PointReceiptNumberService receiptNumberService;
    private final PointWalletLegalGate legalGate;

    @Value("${app.payos-tuition.return-url}")
    private String returnUrl;

    @Value("${app.payos-tuition.cancel-url}")
    private String cancelUrl;

    @Value("${app.tuition-payment.intent-ttl-minutes:30}")
    private int intentTtlMinutes;

    /**
     * {@code available=false} (không ném lỗi) khi tổ hợp không có ví điểm: app hỏi để biết có hiện màn
     * ví không — "không" là câu trả lời bình thường. Chưa có ví thì KHÔNG tạo ở đây: GET không ghi DB;
     * ví sinh ra ở lần nạp đầu.
     */
    @Transactional(readOnly = true)
    public WalletView wallet(Owner owner) {
        return wallet(owner, null);
    }

    /** @param lang ngôn ngữ app (§7.16) — tên đơn vị điểm theo bản dịch; {@code null} = tên gốc */
    @Transactional(readOnly = true)
    public WalletView wallet(Owner owner, String lang) {
        PointProgram program = openProgram(owner.rootId());
        if (program == null) {
            return new WalletView(false, null, owner.type(), null, null, null, 0, 0, BigDecimal.ZERO, null, false, false, null, null);
        }
        PointWallet w = walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(
                owner.rootId(), owner.type(), owner.id()).orElse(null);
        int paid = w != null ? w.getPaidBalance() : 0;
        int bonus = w != null ? w.getBonusBalance() : 0;
        return new WalletView(true, w != null ? w.getId() : null, owner.type(),
                PointNameTranslations.pick(program.getUnitNameI18n(), program.getUnitName(), lang),
                program.getFaceValue(), program.getCurrencyCode(), paid, bonus,
                program.getFaceValue().multiply(BigDecimal.valueOf(paid)),
                w != null ? w.getStatus() : PointWalletStatus.ACTIVE,
                program.isTopupGatewayEnabled(), program.isTopupTransferEnabled(),
                w != null && w.getStatus() == PointWalletStatus.LOCKED ? w.getLockReason() : null,
                w != null && w.getStatus() == PointWalletStatus.LOCKED ? w.getLockedAt() : null);
    }

    @Transactional(readOnly = true)
    public List<PackageView> packages(Owner owner) {
        return packages(owner, null);
    }

    /** @param lang ngôn ngữ app (§7.16) — tên gói và chiến dịch theo bản dịch; {@code null} = tên gốc */
    @Transactional(readOnly = true)
    public List<PackageView> packages(Owner owner, String lang) {
        PointProgram program = openProgram(owner.rootId());
        if (program == null) return List.of();
        Integer walletId = walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(owner.rootId(), owner.type(), owner.id())
                .map(PointWallet::getId).orElse(null);
        PointCampaignService.Picker campaigns = campaignService.picker(owner.rootId(), walletId);
        return packageRepository.findByRootPartnerIdAndActiveTrueOrderBySortOrderAscIdAsc(owner.rootId()).stream()
                .map(p -> {
                    var campaign = campaigns.best(p.getPaidPoints());
                    return new PackageView(p.getId(), PointNameTranslations.pick(p.getNameI18n(), p.getName(), lang),
                            priceOf(p, program), program.getCurrencyCode(),
                            p.getPaidPoints(), p.getBonusPoints(), true, p.getSortOrder(),
                            campaign.map(PointCampaignService.Applied::extraPoints).orElse(0),
                            campaign.map(a -> PointNameTranslations.pick(a.campaign().getNameI18n(),
                                    a.campaign().getName(), lang)).orElse(null));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TopupView> listForOwner(Owner owner) {
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(owner.rootId(), owner.type(), owner.id())
                .map(w -> toViews(topupRepository.findTop50ByWalletIdOrderByCreatedAtDesc(w.getId())))
                .orElse(List.of());
    }

    // ───────────────────────────── app: nạp ─────────────────────────────

    /** Tạo lần nạp PENDING từ một gói; chưa thu tiền. Khách trả bằng cổng hoặc chuyển khoản + ảnh. */
    @Transactional
    public TopupView createAppTopup(Owner owner, Integer packageId) {
        PointProgram program = requireOpenProgram(owner.rootId());
        // W5b: không còn kênh trả nào trên app (giáo viên không có chuyển khoản) — đừng sinh lần nạp treo.
        boolean transferForOwner = program.isTopupTransferEnabled() && owner.type() == PointWalletOwnerType.PARENT;
        if (!program.isTopupGatewayEnabled() && !transferForOwner) {
            throw new BusinessException("POINT_CHANNEL_DISABLED", "Top-ups in the app are turned off — top up at the counter.");
        }
        PointWallet wallet = walletService.getOrCreate(owner.rootId(), owner.type(), owner.id());
        PointTopup topup = newTopup(wallet, program, packageId, PointTopupChannel.APP, null, owner.userId());
        log.info("Points top-up created: id={}, wallet={}, package={}, {} + {} points, amount={} {}",
                topup.getId(), wallet.getId(), packageId, topup.getPaidPoints(), topup.getBonusPoints(),
                topup.getAmount(), topup.getCurrencyCode());
        return toViews(List.of(topup)).get(0);
    }

    /**
     * Link thanh toán của tổ hợp cho một lần nạp PENDING. Merchant = ROOT (§3.3 luật 2): khu cho thuê
     * tự thu học phí nhưng tiền nạp điểm luôn về tổ hợp.
     *
     * <p>Dedupe theo intent PENDING chưa hết hạn — mirror {@code MoovPassTopUpServiceImpl}: bấm nhiều lần
     * không sinh nhiều link cùng thu được tiền.</p>
     */
    @Transactional
    public PaymentIntentResponse createPaymentIntent(Owner owner, Integer topupId) {
        // Serialize link creation on the top-up. Two app retries cannot both pass the PENDING-intent lookup.
        PointTopup topup = topupRepository.findByIdForUpdate(topupId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up not found: #" + topupId));
        assertOwnedTopup(owner, topup);
        if (topup.getStatus() != PointTopupStatus.PENDING) {
            throw new BusinessException("POINT_TOPUP_NOT_PENDING", "This top-up has already been paid or cancelled.");
        }
        PointProgram channelProgram = openProgram(topup.getRootPartnerId());
        if (channelProgram != null && !channelProgram.isTopupGatewayEnabled()) {
            throw new BusinessException("POINT_CHANNEL_DISABLED", "Online payment is turned off for points top-ups.");
        }
        var existing = intentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.POINT_TOPUP, topupId,
                        TuitionPaymentIntentStatus.PENDING, LocalDateTime.now());
        if (existing.isPresent()) {
            var i = existing.get();
            return new PaymentIntentResponse(i.getId(), i.getCheckoutUrl(), null);
        }

        var resolved = gatewayResolver.resolveFor(topup.getRootPartnerId());
        if (!resolved.gateway().supportsCurrency(topup.getCurrencyCode())) {
            throw new BusinessException("The payment gateway cannot collect " + topup.getCurrencyCode() + ".");
        }
        TuitionPaymentIntent intent = intentRepository.save(TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.POINT_TOPUP)
                .sourceRefId(topupId)
                .partnerId(topup.getRootPartnerId())
                .provider(resolved.gateway().provider())
                .gatewayPartnerId(resolved.ownerPartnerId())
                .amount(topup.getAmount())
                .currencyCode(topup.getCurrencyCode())
                .expiresAt(LocalDateTime.now().plusMinutes(intentTtlMinutes))
                .createdBy(owner.userId())
                .build());

        var checkout = resolved.gateway().createCheckout(
                TuitionCheckoutRequest.builder()
                        .orderCode(intent.getId())
                        .amount(topup.getAmount())
                        .currency(topup.getCurrencyCode())
                        // PayOS giới hạn mô tả 25 ký tự, không dấu.
                        .description("Nap diem " + TuitionReferenceCode.forSource(TuitionPaymentSourceType.POINT_TOPUP, topupId))
                        .returnUrl(returnUrl)
                        .cancelUrl(cancelUrl)
                        .build(),
                resolved.credentials());
        intent.setCheckoutUrl(checkout.checkoutUrl());
        intent.setPaymentLinkId(checkout.paymentLinkId());
        intentRepository.save(intent);

        log.info("Points top-up payment intent created: intent={}, topup={}, amount={} {}",
                intent.getId(), topupId, topup.getAmount(), topup.getCurrencyCode());
        return new PaymentIntentResponse(intent.getId(), checkout.checkoutUrl(), checkout.qrCode());
    }

    // ───────────────────────────── quầy ─────────────────────────────

    /**
     * Chủ ví huỷ lần nạp chưa trả (W5b). Chặn khi đã gửi ảnh chuyển khoản chờ duyệt — khách nói đã trả,
     * nhân viên phải xem trước. Không huỷ intent cổng: khách lỡ trả trên trang cổng còn mở thì webhook vẫn
     * cộng điểm ({@link #applyOnlinePayment}).
     */
    @Transactional
    public TopupView cancelAppTopup(Owner owner, Integer topupId) {
        findOwnedTopup(owner, topupId);
        PointTopup topup = topupRepository.findByIdForUpdate(topupId).orElseThrow();
        if (topup.getStatus() != PointTopupStatus.PENDING) {
            throw new BusinessException("POINT_TOPUP_NOT_PENDING", "This top-up has already been paid or cancelled.");
        }
        if (hasProofUnderReview(topupId)) {
            throw new BusinessException("POINT_TOPUP_PROOF_PENDING",
                    "A transfer receipt for this top-up is waiting for review — it cannot be cancelled now.");
        }
        cancel(topup);
        return toViews(List.of(topup)).get(0);
    }

    /**
     * Dọn lần nạp PENDING quá {@code olderThan} (job hằng đêm). Bỏ qua lần còn ảnh chờ duyệt hoặc còn link cổng
     * chưa hết hạn (khách có thể đang ở trang thanh toán). Mỗi lần nạp một transaction riêng (bên gọi).
     *
     * @return {@code true} nếu đã huỷ
     */
    @Transactional
    public boolean cancelIfStale(Integer topupId, LocalDateTime createdBefore) {
        PointTopup topup = topupRepository.findByIdForUpdate(topupId).orElse(null);
        if (topup == null || topup.getStatus() != PointTopupStatus.PENDING
                || topup.getCreatedAt() == null || !topup.getCreatedAt().isBefore(createdBefore)) {
            return false;
        }
        if (hasProofUnderReview(topupId)) return false;
        boolean liveCheckout = intentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.POINT_TOPUP, topupId,
                        TuitionPaymentIntentStatus.PENDING, LocalDateTime.now())
                .isPresent();
        if (liveCheckout) return false;
        cancel(topup);
        return true;
    }

    /**
     * Đóng ví điểm (§7.15): huỷ một lần nạp PENDING của cây. Bên gọi ({@link PointCloseOutService}) đã chặn khi còn
     * ảnh chuyển khoản chờ duyệt hoặc link cổng còn hạn — tiền không thể về sau khi huỷ.
     *
     * @return {@code true} nếu đã huỷ
     */
    @Transactional
    public boolean cancelForCloseOut(Integer topupId) {
        PointTopup topup = topupRepository.findByIdForUpdate(topupId).orElse(null);
        if (topup == null || topup.getStatus() != PointTopupStatus.PENDING) return false;
        cancel(topup);
        return true;
    }

    private boolean hasProofUnderReview(Integer topupId) {
        return proofRepository.existsBySourceTypeAndSourceRefIdAndStatus(
                TuitionPaymentSourceType.POINT_TOPUP, topupId, ManualPaymentProofStatus.PENDING);
    }

    private void cancel(PointTopup topup) {
        topup.setStatus(PointTopupStatus.CANCELLED);
        topupRepository.save(topup);
        log.info("Points top-up cancelled: id={}, wallet={}", topup.getId(), topup.getWalletId());
    }

    /**
     * Nạp tại quầy: nhân viên đã thu tiền mặt / chuyển khoản tại chỗ rồi mới bấm.
     *
     * <p><b>Ai:</b> chủ tổ hợp, lễ tân và kế toán GẮN TỔ HỢP (§5.2). Lễ tân gắn khu không nạp: tiền nạp
     * luôn về tổ hợp (luật 2), nên chỉ két của quầy tổ hợp nhận tiền nạp — chốt ca một chỗ.</p>
     *
     * <p><b>Bấm 2 lần:</b> {@code requestKey} UNIQUE theo tổ hợp. Cùng khoá → trả lại lần nạp cũ, không
     * thu / cộng lần hai. Khoá trùng mà khác chủ ví hoặc gói là lỗi của máy quầy — báo lỗi, không đoán.</p>
     */
    @Transactional
    public TopupView counterTopup(CallerContext ctx, Integer actorUserId, CounterTopupRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        boolean rootReception = ctx.persona() == CallerContext.Persona.ROOT_STAFF
                && ctx.role() == StaffRole.RECEPTION;
        boolean rootAccountant = ctx.persona() == CallerContext.Persona.ROOT_STAFF
                && ctx.role() == StaffRole.ACCOUNTANT
                && financeSettingsService.getForTree(root.getId()).effectiveConfirmRoles().contains(StaffRole.ACCOUNTANT);
        if (!ctx.isRootOwner() && !rootReception && !rootAccountant && !accessGuard.isCenterBranchDesk(ctx, root)) {
            throw new ForbiddenException("Only the owner, or reception and accountants of the head office "
                    + "(or of a center's own branch), can top up points at the counter.");
        }
        accessGuard.assertPlanAllows(root.getId());
        if (req.paymentMethod() != InvoicePaymentMethod.CASH && req.paymentMethod() != InvoicePaymentMethod.BANK_TRANSFER) {
            throw new BusinessException("Counter top-ups are paid in cash or by bank transfer.");
        }

        PointProgram program = requireOpenProgram(root.getId());
        program = programRepository.findByRootPartnerIdForUpdate(root.getId()).orElseThrow();
        String key = req.requestKey().trim();
        var replay = topupRepository.findByRootPartnerIdAndRequestKey(root.getId(), key);
        if (replay.isPresent()) {
            return replayed(replay.get(), req);
        }

        if (!program.isTopupCounterEnabled()) {
            throw new BusinessException("POINT_CHANNEL_DISABLED", "Counter top-ups are turned off.");
        }
        PointWallet wallet = walletService.getOrCreate(root.getId(), req.ownerType(), req.ownerId());
        PointTopup topup = newTopup(wallet, program, req.packageId(), PointTopupChannel.COUNTER, key, actorUserId);
        String note = "Nạp %d điểm tại quầy (%s)%s".formatted(topup.getPaidPoints() + topup.getBonusPoints(),
                req.paymentMethod() == InvoicePaymentMethod.CASH ? "tiền mặt" : "chuyển khoản",
                req.note() != null && !req.note().isBlank() ? " — " + req.note().trim() : "");
        settle(topup, wallet, Invoice.builder()
                .custodianNodeId(root.getId())
                .paymentMethod(req.paymentMethod())
                .confirmedBy(actorUserId), note, actorUserId);
        notifyOwner(topup, wallet);

        log.info("Points counter top-up: topup={}, wallet={}, by user={}, method={}, amount={} {}",
                topup.getId(), wallet.getId(), actorUserId, req.paymentMethod(), topup.getAmount(), topup.getCurrencyCode());
        return toViews(List.of(topup)).get(0);
    }

    private TopupView replayed(PointTopup existing, CounterTopupRequest req) {
        PointWallet wallet = walletRepository.findById(existing.getWalletId()).orElseThrow();
        boolean same = wallet.getOwnerType() == req.ownerType() && wallet.getOwnerId().equals(req.ownerId())
                && Objects.equals(existing.getPackageId(), req.packageId());
        if (!same) {
            throw new BusinessException("POINT_TOPUP_KEY_REUSED",
                    "This request key was already used for a different top-up.");
        }
        log.info("Points counter top-up replayed: topup={}, key={}", existing.getId(), existing.getRequestKey());
        return toViews(List.of(existing)).get(0);
    }

    /**
     * Quy đổi một khoản học phí được trả lại thành điểm trong ví phụ huynh (rút lớp, §12.6).
     *
     * <p>Điểm là điểm NẠP (có tiền đứng sau, tiêu được như điểm nạp thường): {@code amount ÷ mệnh giá} làm tròn XUỐNG,
     * phần lẻ dưới một điểm không được quy đổi. Doanh thu chuyển từ học phí sang bán điểm ở root: bên gọi ghi dòng
     * {@code ENROLLMENT_REFUND} đảo học phí đúng số điểm đã cấp, còn đây ghi {@code POINT_TOPUP} đúng số đó — tổng doanh
     * thu của cây không đổi, và lúc phụ huynh tiêu điểm thì các dòng bù hiện có tự đúng. Không tạo hoá đơn (tiền đã thu
     * lúc đóng học phí). Bỏ qua các chặn của luồng khách (ví khoá, trần điểm): đây là tiền của phụ huynh đang được trả lại.</p>
     *
     * @return lần nạp đã PAID; {@code getAmount()} là số tiền thực được quy đổi (có thể nhỏ hơn {@code amount} yêu cầu)
     */
    @Transactional
    public PointTopup creditFromWithdrawal(Integer rootId, Integer parentId, BigDecimal amount, Integer actorUserId,
                                           String note) {
        legalGate.assertCustomerFundsAllowed();
        PointProgram program = requireOpenProgram(rootId);
        int points = amount.divide(program.getFaceValue(), 0, java.math.RoundingMode.DOWN).intValueExact();
        if (points < 1) {
            throw new BusinessException("POINT_CREDIT_TOO_SMALL",
                    "The amount is less than the value of one point, so it cannot be converted.");
        }
        PointWallet wallet = walletService.getOrCreate(rootId, PointWalletOwnerType.PARENT, parentId);
        PointTopup topup = topupRepository.save(PointTopup.builder()
                .rootPartnerId(rootId)
                .walletId(wallet.getId())
                .channel(PointTopupChannel.CREDIT)
                .status(PointTopupStatus.PENDING)
                .amount(program.getFaceValue().multiply(BigDecimal.valueOf(points)))
                .currencyCode(program.getCurrencyCode())
                .paidPoints(points)
                .bonusPoints(0)
                .termsVersion(legalGate.currentTermsVersion())
                .createdByUserId(actorUserId)
                .build());
        walletService.creditPaidTopUp(new Credit(wallet.getId(), PointLedgerEntryType.TOPUP, points, 0, null,
                topup.getId(), actorUserId, "topup-" + topup.getId(), note));
        topup.setStatus(PointTopupStatus.PAID);
        topup.setPaidAt(LocalDateTime.now());
        topupRepository.save(topup);
        revenueLedgerService.recordPointTopup(topup);
        notifyOwner(topup, wallet);
        log.info("Points credited from a withdrawal: topup={}, wallet={}, {} points ({} {})",
                topup.getId(), wallet.getId(), points, topup.getAmount(), topup.getCurrencyCode());
        return topup;
    }

    // ───────────────────────────── áp tiền (webhook / duyệt ảnh) ─────────────────────────────

    @Override
    public TuitionPaymentSourceType sourceType() {
        return TuitionPaymentSourceType.POINT_TOPUP;
    }

    /**
     * Webhook cổng đã verify chữ ký. Khoá intent TRƯỚC rồi mới khoá lần nạp — cùng thứ tự mọi applier
     * khác, để hai webhook về cùng lúc không khoá chéo nhau. Sai số tiền thì không cộng gì.
     */
    @Override
    @Transactional
    public boolean applyOnlinePayment(Long intentId, long paidAmount, String transactionId, String provider) {
        var intent = intentRepository.findByIdForUpdate(intentId).orElse(null);
        if (intent == null) {
            log.warn("Points applyOnlinePayment: intent not found id={}", intentId);
            return false;
        }
        if (intent.getStatus() == TuitionPaymentIntentStatus.PAID) {
            log.info("Points applyOnlinePayment: intent {} already PAID — webhook retry, no-op", intentId);
            return true;
        }
        if (intent.getStatus() == TuitionPaymentIntentStatus.CANCELLED) {
            log.warn("Points applyOnlinePayment: intent {} is CANCELLED — ignored", intentId);
            return false;
        }
        long expected = gatewayResolver.gatewayFor(intent.getProvider())
                .toVendorAmount(intent.getAmount(), intent.getCurrencyCode());
        if (expected != paidAmount) {
            log.warn("Points applyOnlinePayment: amount mismatch intent={}, expected={} ({} {}), got={}",
                    intentId, expected, intent.getAmount(), intent.getCurrencyCode(), paidAmount);
            return false;
        }

        PointTopup topup = topupRepository.findByIdForUpdate(intent.getSourceRefId()).orElse(null);
        if (topup == null) {
            log.warn("Points applyOnlinePayment: top-up {} not found (intent={})", intent.getSourceRefId(), intentId);
            return false;
        }
        if (topup.getStatus() == PointTopupStatus.PAID || topup.getStatus() == PointTopupStatus.VOIDED) {
            // Đã PAID qua đường khác (vd ảnh chuyển khoản được duyệt trước). Không cộng lần hai; tiền
            // thu thừa tổ hợp trả lại khách ngoài hệ thống — log ERROR để tổ hợp thấy.
            log.error("Points applyOnlinePayment: top-up {} already {} — intent {} collected money twice",
                    topup.getId(), topup.getStatus(), intentId);
            markIntentPaid(intent, transactionId);
            return true;
        }
        if (topup.getStatus() == PointTopupStatus.CANCELLED) {
            // Khách huỷ (hoặc job dọn) rồi vẫn trả trên trang cổng còn mở: tiền đã về thì cộng điểm,
            // không bắt khách đòi hoàn. Cùng luật "tiền về là cộng" của creditPaidTopUp.
            log.warn("Points applyOnlinePayment: top-up {} was CANCELLED but intent {} was paid — credited anyway",
                    topup.getId(), intentId);
        }

        PointWallet wallet = walletRepository.findById(topup.getWalletId()).orElseThrow();
        String note = "Nạp %d điểm qua %s (mã GD: %s)".formatted(
                topup.getPaidPoints() + topup.getBonusPoints(), provider, transactionId);
        settle(topup, wallet, Invoice.builder()
                // L5: tiền nằm ở merchant đã tạo link — luôn là root (resolveFor(root)).
                .custodianNodeId(intent.getGatewayPartnerId() != null ? intent.getGatewayPartnerId() : topup.getRootPartnerId())
                .paymentProvider(provider)
                .paymentReference(transactionId)
                .paymentMethod(InvoicePaymentMethod.fromProvider(provider)), note, null);
        markIntentPaid(intent, transactionId);
        notifyOwner(topup, wallet);
        return true;
    }

    /**
     * Ảnh chuyển khoản đã được duyệt ({@code ManualPaymentProofServiceImpl.confirm} khoá proof trước
     * khi gọi). Không có intent để khoá trước — khoá thẳng lần nạp. Người duyệt đã đối chiếu sao kê, không
     * có "sai số tiền" nào để kiểm. Phụ huynh đã nhận thông báo "đã xác nhận chuyển khoản" từ luồng duyệt,
     * nên ở đây không báo thêm.
     */
    @Override
    @Transactional
    public boolean applyManualPayment(Integer topupId, ManualPaymentProof proof) {
        PointTopup topup = topupRepository.findByIdForUpdate(topupId).orElse(null);
        if (topup == null) {
            log.warn("Points applyManualPayment: top-up {} not found", topupId);
            return false;
        }
        if (topup.getStatus() == PointTopupStatus.PAID || topup.getStatus() == PointTopupStatus.VOIDED) {
            log.info("Points applyManualPayment: top-up {} already {} — no-op", topupId, topup.getStatus());
            return false; // proof service bắt staff từ chối ảnh: tiền này cần hoàn, không được tính là đã nhận
        }
        if (topup.getStatus() == PointTopupStatus.CANCELLED) {
            // Ảnh gửi sát lúc huỷ (huỷ chỉ chặn khi đã có ảnh chờ duyệt): nhân viên đã đối chiếu sao kê,
            // tiền đã về — cộng điểm như webhook.
            log.warn("Points applyManualPayment: top-up {} was CANCELLED but proof {} was confirmed — credited anyway",
                    topupId, proof.getId());
        }
        PointWallet wallet = walletRepository.findById(topup.getWalletId()).orElseThrow();
        String note = "Nạp %d điểm bằng chuyển khoản (ảnh chứng từ #%d)".formatted(
                topup.getPaidPoints() + topup.getBonusPoints(), proof.getId());
        settle(topup, wallet, Invoice.builder()
                .custodianNodeId(proof.getBankOwnerPartnerId() != null ? proof.getBankOwnerPartnerId() : topup.getRootPartnerId())
                .paymentProofUrl(proof.getProofUrl())
                .bankInfoSnapshot(proof.getBankAccountSnapshot())
                .paymentMethod(InvoicePaymentMethod.BANK_TRANSFER)
                .sender(proof.getSender())
                .confirmedBy(proof.getReviewedBy()), note, proof.getReviewedBy());
        return true;
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /**
     * Cộng điểm + lập hoá đơn + PAID + doanh thu, trong transaction của bên gọi. {@code idempotencyKey}
     * {@code topup-<id>}: dù hai đường áp tiền cùng lọt qua, sổ điểm chỉ có một dòng TOPUP.
     */
    private void settle(PointTopup topup, PointWallet wallet, Invoice.InvoiceBuilder receipt,
                        String note, Integer actorUserId) {
        walletService.creditPaidTopUp(new Credit(wallet.getId(), PointLedgerEntryType.TOPUP,
                topup.getPaidPoints(), topup.getBonusPoints(), null, topup.getId(), actorUserId,
                "topup-" + topup.getId(), note));

        LocalDateTime now = LocalDateTime.now();
        PointProgram program = programRepository.findByRootPartnerId(topup.getRootPartnerId()).orElseThrow();
        Invoice invoice = receipt
                .pointTopupId(topup.getId())
                .partnerId(topup.getRootPartnerId())
                .amount(topup.getAmount())
                .note(note + " — " + payerLabel(wallet))
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(now)
                .createdAt(now)
                // §7.17: hoá đơn VAT của lần nạp do kế toán xuất ngoài hệ thống theo bảng kê lần nạp (tự chọn
                // thuế suất) — không đi qua hàng chờ "yêu cầu xuất hoá đơn công ty".
                .invoiceRequested(false)
                .vatRate(program.getTopupVatRate())
                .vatAmount(includedVat(topup.getAmount(), program.getTopupVatRate()))
                .build();
        invoiceRepository.save(invoice);

        topup.setStatus(PointTopupStatus.PAID);
        topup.setPaidAt(now);
        topup.setReceiptNo(receiptNumberService.next(topup.getRootPartnerId(), 'T'));
        topup.setPaymentMethod(invoice.getPaymentMethod());
        topup.setVatRateSnapshot(program.getTopupVatRate());
        topupRepository.save(topup);
        revenueLedgerService.recordPointTopup(topup);
    }

    /**
     * Huỷ lần nạp nhầm (§7.17) — KHÔNG phải hoàn tiền cho khách: nhân viên nạp sai người / sai gói / thu chưa đủ.
     * Trừ lại điểm của lần nạp (khách đã tiêu thì từ chối), hoá đơn chuyển REJECTED (rơi khỏi doanh thu và phí nền
     * tảng), sổ doanh thu ghi dòng đảo {@code POINT_TOPUP_VOID}. Tổ hợp trả lại tiền đã thu nhầm ngoài hệ thống.
     * Bên gọi ({@code PointAdminService}) đã kiểm quyền chủ / kế toán.
     */
    @Transactional
    public TopupView voidPaid(Integer rootId, Integer topupId, Integer actorUserId, String reason) {
        PointTopup topup = topupRepository.findByIdForUpdate(topupId)
                .filter(t -> t.getRootPartnerId().equals(rootId))
                .orElseThrow(() -> new ResourceNotFoundException("Top-up not found: #" + topupId));
        if (topup.getStatus() == PointTopupStatus.VOIDED) {
            return toViews(List.of(topup)).get(0);
        }
        if (topup.getStatus() != PointTopupStatus.PAID) {
            throw new BusinessException("POINT_TOPUP_NOT_PAID", "Only a paid top-up can be voided.");
        }
        if (topup.getChannel() == PointTopupChannel.CREDIT) {
            throw new BusinessException("POINT_TOPUP_NOT_VOIDABLE",
                    "Points credited from a withdrawal cannot be voided as a cash top-up.");
        }
        String why = reason.trim();
        var credit = ledgerRepository.findFirstByWalletIdAndEntryTypeAndRefId(
                        topup.getWalletId(), PointLedgerEntryType.TOPUP, topup.getId())
                .orElseThrow(() -> new IllegalStateException("Top-up #" + topupId + " has no TOPUP entry."));
        walletService.voidTopup(credit.getId(), actorUserId, "void-topup-" + topup.getId(),
                "Huỷ lần nạp #%d: %s".formatted(topup.getId(), why));

        LocalDateTime now = LocalDateTime.now();
        invoiceRepository.findByPointTopupIdIn(List.of(topup.getId())).forEach(inv -> {
            inv.setStatus(InvoiceStatus.REJECTED);
            inv.setNote((inv.getNote() != null ? inv.getNote() + " — " : "") + "Đã huỷ: " + why);
            invoiceRepository.save(inv);
        });
        revenueLedgerService.recordPointTopupVoid(topup.getId(), why);

        topup.setStatus(PointTopupStatus.VOIDED);
        topup.setVoidedAt(now);
        topup.setVoidedByUserId(actorUserId);
        topup.setVoidReason(why.length() > 300 ? why.substring(0, 300) : why);
        topupRepository.save(topup);
        PointWallet wallet = walletRepository.findById(topup.getWalletId()).orElseThrow();
        String unit = programRepository.findByRootPartnerId(rootId).map(PointProgram::getUnitName).orElse("");
        ownerNotificationService.notify(wallet,
                ParentNotificationI18n.Key.POINTS_TOPUP_VOIDED_TITLE,
                ParentNotificationI18n.Key.POINTS_TOPUP_VOIDED_BODY,
                topup.getId(), wallet.getPaidBalance() + wallet.getBonusBalance(), unit);
        log.info("Points top-up voided: id={}, wallet={}, amount={} {}, by user={}, reason={}", topup.getId(),
                topup.getWalletId(), topup.getAmount(), topup.getCurrencyCode(), actorUserId, why);
        return toViews(List.of(topup)).get(0);
    }

    /**
     * Kiểm TRƯỚC {@code getOrCreate}: tổ hợp không có / tắt ví điểm thì không sinh ví rác cho người
     * chỉ bấm thử.
     */
    private PointProgram requireOpenProgram(Integer rootId) {
        PointProgram program = openProgram(rootId);
        if (program == null) {
            throw new BusinessException("POINT_PROGRAM_DISABLED", "The points program is turned off.");
        }
        return program;
    }

    private PointTopup newTopup(PointWallet wallet, PointProgram program, Integer packageId, PointTopupChannel channel,
                                String requestKey, Integer createdBy) {
        legalGate.assertCustomerFundsAllowed();
        if (wallet.getStatus() == PointWalletStatus.LOCKED) {
            throw new BusinessException("POINT_WALLET_LOCKED", "This points wallet is locked.");
        }
        PointTopupPackage pkg = packageRepository.findById(packageId)
                .filter(p -> p.getRootPartnerId().equals(wallet.getRootPartnerId()) && p.isActive())
                .orElseThrow(() -> new ResourceNotFoundException("Top-up package not found: #" + packageId));
        // Trần điểm nạp (Q13) kiểm ở đây — lúc khách chưa trả tiền. Khi tiền đã về, lõi ví cộng luôn.
        if (program.getMaxBalancePoints() != null
                && wallet.getPaidBalance() + pkg.getPaidPoints() > program.getMaxBalancePoints()) {
            throw new BusinessException("POINT_BALANCE_LIMIT",
                    "This wallet can hold at most %d paid points.".formatted(program.getMaxBalancePoints()));
        }
        // W6: chiến dịch đang chạy lúc TẠO lần nạp (có lợi nhất, không cộng dồn) — chụp vào lần nạp.
        var campaign = campaignService.best(wallet.getRootPartnerId(), wallet.getId(), pkg.getPaidPoints()).orElse(null);
        int extra = campaign != null ? campaign.extraPoints() : 0;
        return topupRepository.save(PointTopup.builder()
                .rootPartnerId(wallet.getRootPartnerId())
                .walletId(wallet.getId())
                .packageId(pkg.getId())
                .packageNameSnapshot(pkg.getName())
                .channel(channel)
                .status(PointTopupStatus.PENDING)
                .amount(priceOf(pkg, program))
                .currencyCode(program.getCurrencyCode())
                .paidPoints(pkg.getPaidPoints())
                .bonusPoints(pkg.getBonusPoints() + extra)
                .campaignId(campaign != null ? campaign.campaign().getId() : null)
                .campaignBonusPoints(extra)
                .termsVersion(legalGate.currentTermsVersion())
                .requestKey(requestKey)
                .createdByUserId(createdBy)
                .build());
    }

    private static BigDecimal includedVat(BigDecimal gross, BigDecimal rate) {
        if (gross == null || rate == null || rate.signum() <= 0) return null;
        return gross.multiply(rate)
                .divide(BigDecimal.valueOf(100).add(rate), 2, java.math.RoundingMode.HALF_UP);
    }

    /** Chương trình đang mở cho khách, hoặc {@code null} — xem {@link PointProgramService#findOpen}. */
    private PointProgram openProgram(Integer rootId) {
        return programService.findOpen(rootId).orElse(null);
    }

    private static BigDecimal priceOf(PointTopupPackage pkg, PointProgram program) {
        return program.getFaceValue().multiply(BigDecimal.valueOf(pkg.getPaidPoints()));
    }

    private PointTopup findOwnedTopup(Owner owner, Integer topupId) {
        PointTopup topup = topupRepository.findById(topupId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up not found: #" + topupId));
        assertOwnedTopup(owner, topup);
        return topup;
    }

    private void assertOwnedTopup(Owner owner, PointTopup topup) {
        PointWallet wallet = walletRepository.findById(topup.getWalletId()).orElseThrow();
        if (wallet.getOwnerType() != owner.type() || !wallet.getOwnerId().equals(owner.id())) {
            throw new ResourceNotFoundException("Top-up not found: #" + topup.getId());
        }
    }

    private void markIntentPaid(TuitionPaymentIntent intent, String transactionId) {
        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        intent.setPaidAt(LocalDateTime.now());
        intent.setPaidTransactionId(transactionId);
        intentRepository.save(intent);
    }

    private String payerLabel(PointWallet wallet) {
        String name = payerName(wallet.getOwnerType(), wallet.getOwnerId());
        String role = wallet.getOwnerType() == PointWalletOwnerType.TEACHER ? "giáo viên" : "phụ huynh";
        return name != null ? name + " (" + role + ")" : role + " #" + wallet.getOwnerId();
    }

    private String payerName(PointWalletOwnerType type, Integer ownerId) {
        return ownerResolver.nameOf(type, ownerId);
    }

    /**
     * "Đã cộng N điểm" cho chủ ví. Nuốt mọi lỗi — điểm đã cộng xong, push hỏng không được rollback nó.
     */
    private void notifyOwner(PointTopup topup, PointWallet wallet) {
        try {
            PointWallet fresh = walletRepository.findById(wallet.getId()).orElse(wallet);
            String unit = programRepository.findByRootPartnerId(topup.getRootPartnerId())
                    .map(PointProgram::getUnitName).orElse("");
            String lang = tenantLanguageService.uiLangFor(topup.getRootPartnerId());
            String title = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_TOPUP_DONE_TITLE);
            String body = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_TOPUP_DONE_BODY,
                    topup.getPaidPoints() + topup.getBonusPoints(), unit,
                    fresh.getPaidBalance() + fresh.getBonusBalance(), unit);
            switch (wallet.getOwnerType()) {
                case PARENT -> parentRepository.findById(wallet.getOwnerId())
                        .filter(p -> p.getUserId() != null)
                        .ifPresent(p -> notificationService.notifyParentUser(
                                topup.getRootPartnerId(), p.getUserId(), title, body, null));
                case TEACHER -> teacherRepository.findById(wallet.getOwnerId())
                        .filter(t -> t.getUserId() != null)
                        .ifPresent(t -> notificationService.notifyTeacherUser(
                                topup.getRootPartnerId(), t.getUserId(), title, body, null));
            }
        } catch (Exception ex) {
            log.warn("Could not notify the owner of points top-up {}: {}", topup.getId(), ex.getMessage());
        }
    }

    /** Package-private: PointAdminService dựng cùng view cho màn quản lý. */
    List<TopupView> toViews(List<PointTopup> topups) {
        if (topups.isEmpty()) return List.of();
        Map<Integer, Invoice> invoices = invoiceRepository.findByPointTopupIdIn(
                        topups.stream().map(PointTopup::getId).toList()).stream()
                .collect(Collectors.toMap(Invoice::getPointTopupId, Function.identity(), (a, b) -> a));
        Map<Integer, PointWallet> wallets = walletRepository.findAllById(
                        topups.stream().map(PointTopup::getWalletId).distinct().toList()).stream()
                .collect(Collectors.toMap(PointWallet::getId, Function.identity()));
        ownerResolver.prefetchOwners(wallets.values());
        return topups.stream().map(t -> {
            PointWallet w = wallets.get(t.getWalletId());
            Invoice invoice = invoices.get(t.getId());
            return new TopupView(t.getId(), t.getReceiptNo(), t.getWalletId(),
                    w != null ? w.getOwnerType() : null, w != null ? w.getOwnerId() : null,
                    w != null ? payerName(w.getOwnerType(), w.getOwnerId()) : null,
                    t.getPackageId(), t.getChannel(), t.getStatus(), t.getAmount(), t.getCurrencyCode(),
                    t.getPaidPoints(), t.getBonusPoints(),
                    TuitionReferenceCode.forSource(TuitionPaymentSourceType.POINT_TOPUP, t.getId()),
                    invoice != null ? invoice.getId() : null, t.getCreatedAt(), t.getPaidAt(), t.getVoidedAt(),
                    t.getVoidReason(),
                    invoice != null && Boolean.TRUE.equals(invoice.getInvoiceRequested()) ? invoice.getEinvoiceStatus() : null,
                    invoice != null ? invoice.getEinvoiceNumber() : null);
        }).toList();
    }
}
