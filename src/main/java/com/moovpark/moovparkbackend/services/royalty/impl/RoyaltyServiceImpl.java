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
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyAdjustmentRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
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
    private final RevenueLedgerRepository ledgerRepository;
    private final PartnerRepository partnerRepository;
    private final AffiliateService affiliateService;

    @Override
    @Transactional(readOnly = true)
    public BigDecimal resolveFeeRate(Integer partnerId, LocalDateTime at) {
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
                    "Partner #" + partnerId + " (" + partner.getType() + ") không chịu phí nền tảng — "
                    + "chỉ COMPLEX hoặc CENTER gói Hyper License mới có kỳ đối soát royalty.");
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
        }
        return row;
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
    public RoyaltyPeriod markCollected(Long periodId, String proofUrl) {
        RoyaltyPeriod period = periodRepository.findById(periodId)
                .orElseThrow(() -> new ResourceNotFoundException("Royalty period not found: " + periodId));
        if (period.getStatus() != RoyaltyPeriodStatus.CLOSED) {
            throw new BusinessException(
                    "Chỉ đánh dấu đã thu khi kỳ đã CLOSED (hiện tại: " + period.getStatus() + ").");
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
                    "Chỉ sửa được kỳ đang DRAFT (hiện tại: " + period.getStatus() + ").");
        }
        return period;
    }

    /**
     * Tính lại gross_snapshot (từ revenue_ledger) + adjustment_total + fee_rate_snapshot
     * + fee_amount cho 1 period DRAFT. Gọi mỗi lần admin mở trang hoặc thêm adjustment
     * — doanh thu trong tháng đang chạy có thể còn phát sinh entry mới.
     */
    private void recompute(RoyaltyPeriod period) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(period.getPeriod());
        } catch (DateTimeParseException ex) {
            throw new BusinessException("period phải theo định dạng YYYY-MM, nhận: " + period.getPeriod());
        }
        LocalDateTime from = ym.atDay(1).atStartOfDay();
        LocalDateTime to = ym.plusMonths(1).atDay(1).atStartOfDay();

        // Gross = tổng grossAmount mọi source_type trong tháng — mirror cách
        // RevenueLedgerServiceImpl.getSummaryForPartner cộng dồn breakdown rows.
        long gross = 0L;
        for (Object[] row : ledgerRepository.breakdownComplex(period.getPartnerId(), from, to)) {
            gross += ((BigDecimal) row[1]).longValue();
        }

        long adjustmentTotal = adjustmentRepository.findAllByPeriodIdOrderByCreatedAtDesc(period.getId())
                .stream().mapToLong(RoyaltyAdjustment::getAmount).sum();

        BigDecimal feeRate = resolveFeeRate(period.getPartnerId(), LocalDateTime.now());
        long base = Math.max(0, gross + adjustmentTotal);
        long feeAmount = BigDecimal.valueOf(base)
                .multiply(feeRate)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValue();

        period.setGrossSnapshot(gross);
        period.setAdjustmentTotal(adjustmentTotal);
        period.setFeeRateSnapshot(feeRate);
        period.setFeeAmount(feeAmount);
    }
}
