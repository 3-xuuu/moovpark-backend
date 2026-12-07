package com.moovpark.moovparkbackend.services.royalty.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlatformFeeRule;
import com.moovpark.moovparkbackend.models.RoyaltyAdjustment;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlatformFeeRuleRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyAdjustmentRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import com.moovpark.moovparkbackend.utils.AuditChangeContext;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoyaltyServiceImpl implements RoyaltyService {

    /**
     * WHY giữ hằng số fallback thay vì throw khi DB trống?
     * -> Giữ nguyên hành vi cũ của RevenueLedgerServiceImpl/StatisticsServiceImpl
     *    TRƯỚC migration này (2 nơi từng hardcode 5% độc lập) — deploy migration
     *    xong mà admin CHƯA kịp tạo platform_fee_rules default row thì dashboard
     *    /admin/revenue vẫn hiển thị đúng số như trước, không vỡ.
     */
    private static final BigDecimal DEFAULT_FEE_PERCENT = new BigDecimal("5.00");

    private final PlatformFeeRuleRepository feeRuleRepository;
    private final RoyaltyPeriodRepository periodRepository;
    private final RoyaltyAdjustmentRepository adjustmentRepository;
    private final PartnerRepository partnerRepository;
    private final AffiliateService affiliateService;
    // WHY inject duoc PlatformFeeCalculator o day nhung KHONG duoc inject nguoc
    // RoyaltyService/RoyaltyServiceImpl o PlatformFeeCalculator?
    // -> Chieu phu thuoc chi 1 ho: RoyaltyServiceImpl -> PlatformFeeCalculator.
    //    PlatformFeeCalculator KHONG con phu thuoc Spring nao ve lai RoyaltyService
    //    (da doi sang goi resolveFeeRatePercent qua STATIC method, khong qua DI) —
    //    xem comment field feeRuleRepository trong PlatformFeeCalculator.
    private final PlatformFeeCalculator platformFeeCalculator;

    @Override
    @Transactional(readOnly = true)
    public BigDecimal resolveFeeRate(Integer partnerId, LocalDateTime at) {
        return resolveFeeRatePercent(feeRuleRepository, partnerId, at);
    }

    /**
     * Logic thuan resolve % phi (override partner → default → fallback hang so)
     * — tach static de PlatformFeeCalculator.resolveFeeRateFraction goi duoc
     * CUNG 1 nguon logic ma khong can inject RoyaltyService (tranh vong phu
     * thuoc, xem comment field platformFeeCalculator o tren).
     */
    public static BigDecimal resolveFeeRatePercent(
            PlatformFeeRuleRepository feeRuleRepository, Integer partnerId, LocalDateTime at) {
        if (partnerId != null) {
            var override = feeRuleRepository.findActiveOverride(partnerId, at);
            if (override.isPresent()) return override.get().getFeePercent();
        }
        return feeRuleRepository.findActiveDefault(at)
                .map(PlatformFeeRule::getFeePercent)
                .orElse(DEFAULT_FEE_PERCENT);
    }

    @Override
    @Transactional
    public RoyaltyPeriod getOrRefreshDraft(Integer partnerId, String period) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));

        // WHY guard o day: PlatformFeeCalculator.chargesPlatformFee la NGUON CHAN LY
        // DUY NHAT cho "ai chiu phi nen tang" (bai hoc R2 2026-07-28 — truoc day 3 noi
        // hardcode rieng, lech nhau). Truoc khi vá, endpoint nay nhan partnerId BAT KY
        // (ke ca tu o nhap tay o FE cho "Center Hyper License") — go nham ID 1 CENTER
        // goi Trial/Professional van tao duoc period + sinh hoa hong affiliate tren
        // khoan tien MoovPark KHONG HE thu, trong khi /admin/system/revenue bao phi=0
        // cho center do → 2 man lech nhau, dung benh R2 tai dien.
        if (!PlatformFeeCalculator.chargesPlatformFee(partner)) {
            throw new BusinessException(
                    "Partner #" + partnerId + " (" + partner.getType() + ") is not subject to the platform fee — "
                    + "only COMPLEX or CENTER accounts on the Hyper License plan have royalty reconciliation periods.");
        }

        RoyaltyPeriod row = periodRepository.findByPartnerIdAndPeriod(partnerId, period).orElse(null);
        if (row == null) {
            // WHY save() TRƯỚC khi recompute (thay vì recompute rồi save 1 lần)?
            // -> recompute() cần period.getId() để tra royalty_adjustments (0 dòng
            //    cho period vừa tạo, nhưng phải là ID THẬT — id=null query mơ hồ,
            //    tránh dựa vào trùng hợp NOT NULL column để "đúng ngẫu nhiên").
            row = periodRepository.save(RoyaltyPeriod.builder()
                    .partnerId(partnerId)
                    .period(period)
                    .currency(CurrencyResolver.fromCountry(partner.getCountry()))
                    .status(RoyaltyPeriodStatus.DRAFT)
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        if (row.getStatus() == RoyaltyPeriodStatus.DRAFT) {
            recompute(row);
            periodRepository.save(row);
        } else if (row.isReviewRequired()) {
            clearStaleReviewFlag(row);
        }
        return row;
    }

    /**
     * Kỳ đã đóng giữ nguyên số tiền (snapshot bất biến), nhưng cờ reviewRequired bật lúc đóng sẽ kẹt vĩnh viễn
     * dù nguồn tiền tệ sau đó đã được xác minh (TC-E-15). Chỉ HẠ cờ khi bằng chứng hiện tại không còn
     * nguồn cần review VÀ tiền tệ khớp snapshot; không đụng gross/phí/tiền tệ của kỳ.
     */
    private void clearStaleReviewFlag(RoyaltyPeriod period) {
        try {
            YearMonth ym = YearMonth.parse(period.getPeriod());
            var accruals = platformFeeCalculator.computeForPartner(period.getPartnerId(),
                    ym.atDay(1).atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay());
            if (accruals.stream().anyMatch(PlatformFeeCalculator.FeeAccrual::reviewRequired)) return;
            String evidenced = PlatformFeeCalculator.currencyOf(accruals);
            if (evidenced != null && !evidenced.equals(period.getCurrency())) return;
            period.setReviewRequired(false);
            periodRepository.save(period);
            log.info("Royalty period {} ({}): cleared stale reviewRequired flag", period.getPeriod(), period.getStatus());
        } catch (DateTimeParseException ex) {
            log.warn("Royalty period {} has an unparsable period; review flag left as is", period.getId());
        }
    }

    @Override
    @Transactional
    public RoyaltyPeriod addAdjustment(Long periodId, long amount, String reason, Integer adminUserId) {
        RoyaltyPeriod period = getDraftOrThrow(periodId);

        RoyaltyAdjustment adj = RoyaltyAdjustment.builder()
                .periodId(periodId)
                .amount(amount)
                .reason(reason)
                .createdByUserId(adminUserId)
                .createdAt(LocalDateTime.now())
                .build();
        adjustmentRepository.save(adj);

        recompute(period);
        periodRepository.save(period);
        log.info("Royalty adjustment added: periodId={}, amount={}, reason={}", periodId, amount, reason);
        return period;
    }

    @Override
    @Transactional
    public RoyaltyPeriod closePeriod(Long periodId, Integer adminUserId) {
        RoyaltyPeriod period = getDraftOrThrow(periodId);

        recompute(period); // lần tính cuối trước khi đóng băng
        // UAT 17.6: không chốt sổ khi còn nguồn tiền tệ chưa đối soát.
        if (period.isReviewRequired()) {
            throw new BusinessException("ROYALTY_CURRENCY_REVIEW_REQUIRED",
                    "This period has revenue sources with unverified currency. Reconcile them before closing.");
        }
        period.setStatus(RoyaltyPeriodStatus.CLOSED);
        period.setClosedByUserId(adminUserId);
        period.setClosedAt(LocalDateTime.now());
        periodRepository.save(period);
        log.info("Royalty period closed: id={}, partnerId={}, period={}, feeAmount={} {}",
                periodId, period.getPartnerId(), period.getPeriod(), period.getFeeAmount(), period.getCurrency());
        return period;
    }

    @Override
    @Transactional
    public RoyaltyPeriod reopenPeriod(Long periodId, String reason, Integer adminUserId) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("ROYALTY_REOPEN_REASON_REQUIRED", "A reason is required to reopen a closed royalty period.");
        }
        RoyaltyPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Royalty period not found: " + periodId));
        // WHY check collectedAt as well as status: COLLECTED already triggered affiliate accrual
        // (AffiliateService.accrueRoyalty); reopening would let the fee change under a paid commission.
        if (period.getStatus() == RoyaltyPeriodStatus.COLLECTED || period.getCollectedAt() != null) {
            throw new BusinessException("ROYALTY_PERIOD_COLLECTED",
                    "A collected royalty period cannot be reopened; make the correction in a later period.");
        }
        if (period.getStatus() != RoyaltyPeriodStatus.CLOSED) {
            throw new BusinessException("ROYALTY_PERIOD_NOT_CLOSED",
                    "Only CLOSED periods can be reopened (current: " + period.getStatus() + ").");
        }

        // WHY block when the NEXT period is already closed (code review 25/11): a refund booked after this period closed is carried
        // into the next one (lateRefundCarry). If this period were reopened and recomputed, that refund would fall inside its
        // range again while the next period's stored gross still contains it, so it would reduce the fee twice. A DRAFT next period
        // recomputes on every view and stays consistent, so only a locked one blocks.
        String nextPeriod = YearMonth.parse(period.getPeriod()).plusMonths(1).toString();
        periodRepository.findByPartnerIdAndPeriod(period.getPartnerId(), nextPeriod)
                .filter(next -> next.getStatus() != RoyaltyPeriodStatus.DRAFT)
                .ifPresent(next -> {
                    throw new BusinessException("ROYALTY_NEXT_PERIOD_LOCKED",
                            "The next period (" + nextPeriod + ") is already " + next.getStatus()
                                    + " and may include refunds carried over from this one; make the correction in a later period.");
                });

        RoyaltyPeriodStatus beforeStatus = period.getStatus();
        long beforeFee = period.getFeeAmount();
        long beforeGross = period.getGrossSnapshot();
        // Giữ giá trị trước đó của lần reopen cũ (nếu có) để audit "before" không bị null ở lần thứ hai.
        String beforeReason = period.getReopenReason();
        Integer beforeActor = period.getReopenedByUserId();

        String trimmed = reason.trim();
        period.setStatus(RoyaltyPeriodStatus.DRAFT);
        period.setReopenedAt(LocalDateTime.now());
        period.setReopenReason(trimmed);
        period.setReopenedByUserId(adminUserId);
        recompute(period);
        periodRepository.save(period);

        // The AuditLogFilter row of this request carries these; actor comes from the row itself,
        // actor id is recorded too so the trail does not depend on username lookups.
        AuditChangeContext.record("royaltyPeriod.status", beforeStatus, period.getStatus());
        AuditChangeContext.record("royaltyPeriod.feeAmount", beforeFee, period.getFeeAmount());
        AuditChangeContext.record("royaltyPeriod.grossSnapshot", beforeGross, period.getGrossSnapshot());
        AuditChangeContext.record("royaltyPeriod.reopenReason", beforeReason, trimmed);
        AuditChangeContext.record("royaltyPeriod.reopenedByUserId", beforeActor, adminUserId);
        log.info("Royalty period reopened: id={}, partnerId={}, period={}, actor={}, fee {}->{}, gross {}->{}",
                periodId, period.getPartnerId(), period.getPeriod(), adminUserId,
                beforeFee, period.getFeeAmount(), beforeGross, period.getGrossSnapshot());
        return period;
    }

    @Override
    @Transactional
    public RoyaltyPeriod markCollected(Long periodId, String proofUrl) {
        RoyaltyPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Royalty period not found: " + periodId));
        if (period.getStatus() != RoyaltyPeriodStatus.CLOSED) {
            throw new BusinessException(
                    "Can only mark as collected when the period is CLOSED (current: " + period.getStatus() + ").");
        }

        period.setStatus(RoyaltyPeriodStatus.COLLECTED);
        period.setCollectedAt(LocalDateTime.now());
        period.setProofUrl(proofUrl);
        periodRepository.save(period);

        // Luồng 2 affiliate: CÙNG transaction — "chỉ COLLECTED mới sinh hoa hồng",
        // không được để lệch pha giữa việc thu tiền và ghi nợ hoa hồng.
        affiliateService.accrueRoyalty(period);

        log.info("Royalty period collected: id={}, partnerId={}, period={}", periodId, period.getPartnerId(), period.getPeriod());
        return period;
    }

    // ===================================================
    // HELPERS
    // ===================================================

    private RoyaltyPeriod getDraftOrThrow(Long periodId) {
        RoyaltyPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Royalty period not found: " + periodId));
        if (period.getStatus() != RoyaltyPeriodStatus.DRAFT) {
            throw new BusinessException(
                    "Only DRAFT periods can be edited (current: " + period.getStatus() + ").");
        }
        return period;
    }

    /**
     * Tính lại gross_snapshot + adjustment_total + fee_rate_snapshot + fee_amount
     * cho 1 period DRAFT. Gọi mỗi lần admin mở trang hoặc thêm adjustment — doanh
     * thu trong tháng đang chạy có thể còn phát sinh entry mới.
     *
     * WHY gross lấy từ PlatformFeeCalculator.computeForPartner, KHÔNG tự đọc lại
     * revenue_ledger? -> Trước đây recompute() tự query revenue_ledger độc lập
     * với /admin/system/revenue (dùng PlatformFeeCalculator) — 2 nguồn lệch nhau
     * ở 3 điểm: (1) revenue_ledger KHÔNG có doanh thu Event, PlatformFeeCalculator
     * CÓ; (2) revenue_ledger CÓ MoovPass top-up, PlatformFeeCalculator KHÔNG tính;
     * (3) revenue_ledger lưu giá key SNAPSHOT lúc ghi, PlatformFeeCalculator tính
     * lại theo CenterKeyConfig HIỆN TẠI (đổi giá sau khi phát hành key → lệch
     * tiếp). Gộp về 1 nguồn duy nhất loại bỏ khả năng lệch bằng thiết kế — đúng
     * kỳ đối soát này giờ khớp CHÍNH XÁC con số complex nhìn thấy ở trang doanh
     * thu, và hoa hồng affiliate Luồng 2 (tính trên feeAmount) không còn lệch theo.
     */
    private long lateRefundCarry(RoyaltyPeriod period, LocalDateTime from) {
        String previous = YearMonth.from(from).minusMonths(1).toString();
        return periodRepository.findByPartnerIdAndPeriod(period.getPartnerId(), previous)
                .filter(p -> p.getStatus() != RoyaltyPeriodStatus.DRAFT && p.getClosedAt() != null)
                .map(p -> platformFeeCalculator.refundCreditTotal(period.getPartnerId(), p.getClosedAt(), from.minusNanos(1)))
                .orElse(0L);
    }

    private void recompute(RoyaltyPeriod period) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(period.getPeriod());
        } catch (DateTimeParseException ex) {
            throw new BusinessException("period must be in YYYY-MM format, received: " + period.getPeriod());
        }
        LocalDateTime from = ym.atDay(1).atStartOfDay();
        LocalDateTime to = ym.plusMonths(1).atDay(1).atStartOfDay();

        List<PlatformFeeCalculator.FeeAccrual> accruals =
                platformFeeCalculator.computeForPartner(period.getPartnerId(), from, to);
        // D1/P3-2: an unproven source must not block the period forever. The rows are flagged for
        // review on the admin page; the period keeps its already-snapshotted currency.
        boolean reviewRequired = accruals.stream().anyMatch(PlatformFeeCalculator.FeeAccrual::reviewRequired);
        String currency = reviewRequired ? period.getCurrency() : PlatformFeeCalculator.currencyOf(accruals);
        if (reviewRequired) {
            log.warn("Royalty period {} recalculated with currency review required; keeping currency {}",
                    period.getPeriod(), period.getCurrency());
        }
        var adjustments = adjustmentRepository.findAllByPeriodIdOrderByCreatedAtDesc(period.getId());
        if (!reviewRequired && currency != null && !adjustments.isEmpty() && !currency.equals(period.getCurrency())) {
            throw new BusinessException("ROYALTY_CURRENCY_REVIEW_REQUIRED",
                    "Royalty adjustments use a different currency from the fee sources. Reconcile currency evidence before recalculating the period.");
        }
        // TC-M-24: a refund/credit booked AFTER the previous month's period was closed can no longer change that period;
        // it is carried into this (current) period so the sum of all periods still equals the ledger.
        long lateCarry = lateRefundCarry(period, from);
        long gross = accruals.stream()
                .map(PlatformFeeCalculator.FeeAccrual::base)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(0, RoundingMode.HALF_UP)
                .longValue() + lateCarry;

        long refundCreditTotal = platformFeeCalculator.refundCreditTotal(period.getPartnerId(), from, to) + lateCarry;

        long adjustmentTotal = adjustments.stream().mapToLong(RoyaltyAdjustment::getAmount).sum();

        BigDecimal feeRate = resolveFeeRate(period.getPartnerId(), LocalDateTime.now());
        long base = Math.max(0, gross + adjustmentTotal);
        long feeAmount = BigDecimal.valueOf(base)
                .multiply(feeRate)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValue();

        if (currency != null) period.setCurrency(currency);
        period.setReviewRequired(reviewRequired);
        period.setGrossSnapshot(gross);
        period.setAdjustmentTotal(adjustmentTotal);
        period.setRefundCreditTotal(refundCreditTotal);
        period.setFeeRateSnapshot(feeRate);
        period.setFeeAmount(feeAmount);
    }
}
