package com.moovpark.moovparkbackend.services.affiliate.impl;

import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.AffiliateRule;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateRuleRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateCommissionAccruedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateReferralCreatedEvent;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AffiliateServiceImpl implements AffiliateService {

    private final AffiliateAccountRepository accountRepository;
    private final AffiliateReferralRepository referralRepository;
    private final AffiliateRuleRepository ruleRepository;
    private final AffiliateCommissionRepository commissionRepository;
    private final PartnerRepository partnerRepository;
    private final InvoiceSubscriptionRepository invoiceRepository;
    private final PlanQuotaValidator quotaValidator;
    private final ApplicationEventPublisher eventPublisher;

    // WHY khong @Transactional o day (giong PromoServiceImpl.validateForCheckout)?
    // -> attribute() goi trong tx cua caller (PartnerServiceImpl.register), va PHAI
    //    KHONG BAO GIO throw — moi nhanh loi chi log + return de khong lam hong
    //    dang ky cua khach chi vi ma gioi thieu sai/hong.
    @Override
    public void attribute(AffiliateReferredType referredType, Integer referredRefId, String code,
                          AffiliateAttributionSource source, String referredEmail, String referredPhone,
                          String landingPage, Integer adminUserId) {
        if (code == null || code.isBlank()) return;
        if (referredRefId == null) return;

        String normalized = code.trim().toUpperCase();
        Optional<AffiliateAccount> maybeAffiliate = accountRepository.findByCode(normalized);
        if (maybeAffiliate.isEmpty()) {
            log.warn("Affiliate attribute: code not found code={} referredType={} referredRefId={}",
                    normalized, referredType, referredRefId);
            return;
        }
        AffiliateAccount affiliate = maybeAffiliate.get();
        if (!affiliate.isActive()) {
            log.warn("Affiliate attribute: account suspended code={} affiliateId={}", normalized, affiliate.getId());
            return;
        }

        // Chong tu gioi thieu: affiliate la PARTNER va chinh la khach dang gan.
        if (affiliate.getReferrerType() == AffiliateReferrerType.PARTNER
                && referredType == AffiliateReferredType.PARTNER
                && affiliate.getReferrerRefId() != null
                && affiliate.getReferrerRefId().equals(referredRefId)) {
            log.warn("Affiliate attribute: self-referral blocked code={} referredRefId={}",
                    normalized, referredRefId);
            return;
        }

        // Chong tu gioi thieu bang email/SDT khac: trung thong tin lien he voi affiliate.
        boolean sameEmail = referredEmail != null && referredEmail.equalsIgnoreCase(affiliate.getEmail());
        boolean samePhone = referredPhone != null && !referredPhone.isBlank()
                && referredPhone.equals(affiliate.getPhone());
        if (sameEmail || samePhone) {
            log.warn("Affiliate attribute: contact-info collision code={} referredRefId={}",
                    normalized, referredRefId);
            return;
        }

        // Gan vinh vien — 1 khach chi gan 1 lan (UNIQUE o DB la hang rao cuoi).
        if (referralRepository.existsByReferredTypeAndReferredRefId(referredType, referredRefId)) {
            log.warn("Affiliate attribute: referred already attributed referredType={} referredRefId={}",
                    referredType, referredRefId);
            return;
        }

        AffiliateReferral referral = AffiliateReferral.builder()
                .affiliateId(affiliate.getId())
                .referredType(referredType)
                .referredRefId(referredRefId)
                .codeSnapshot(normalized)
                .source(source)
                .landingPage(landingPage)
                .attributedAt(LocalDateTime.now())
                .adminOverrideBy(source == AffiliateAttributionSource.ADMIN ? adminUserId : null)
                .build();
        // WHY khong bat DataIntegrityViolationException o day?
        // -> Postgres: 1 statement loi trong transaction se "poison" ca transaction
        //    (currrent transaction is aborted) — bat exception phia Java KHONG undo
        //    duoc trang thai nay, moi cau lenh sau do trong CUNG tx se loi day theo.
        //    UNIQUE index o DB van la hang rao cuoi cung chan trung du race that su
        //    xay ra (cuc hiem — attribute() chi goi 1 lan luc tao Partner); precheck
        //    existsBy... phia tren la du cho truong hop binh thuong.
        referralRepository.save(referral);
        // AFTER_COMMIT listener gửi mail — publish trong tx của caller (register())
        // là đủ, Spring tự hoãn tới lúc tx đó commit thật (xem AffiliateEmailListener).
        eventPublisher.publishEvent(new AffiliateReferralCreatedEvent(referral.getId()));
        log.info("Affiliate attributed: affiliateId={} referredType={} referredRefId={} source={}",
                affiliate.getId(), referredType, referredRefId, source);
    }

    @Override
    @Transactional
    public void accrueSaas(InvoiceSubscription invoice) {
        // WHY log MOI nhanh return? -> 6 cong chan duoi day truoc kia im lang hoan
        // toan: khi hoa hong "khong sinh ra" thi khong co cach nao biet ro rot o dau
        // ngoai viec doc lai code. Log o day la cong cu chan doan DUY NHAT cho van de
        // "mua goi xong ma dashboard doi tac trong tron".
        if (invoice == null || invoice.getPartnerId() == null) {
            log.info("Affiliate accrueSaas: skip — invoice null hoặc partnerId null");
            return;
        }
        if (!"UPGRADE".equalsIgnoreCase(invoice.getPurchaseType())) {
            log.info("Affiliate accrueSaas: skip invoiceId={} — purchaseType={} (chỉ tính UPGRADE)",
                    invoice.getId(), invoice.getPurchaseType());
            return;
        }
        if (PlanType.fromDisplayName(invoice.getPlanName()) != PlanType.PROFESSIONAL) {
            log.info("Affiliate accrueSaas: skip invoiceId={} — planName={} (chỉ tính PROFESSIONAL)",
                    invoice.getId(), invoice.getPlanName());
            return;
        }

        Optional<AffiliateReferral> maybeReferral = referralRepository.findByReferredTypeAndReferredRefId(
                AffiliateReferredType.PARTNER, invoice.getPartnerId());
        if (maybeReferral.isEmpty()) {
            log.info("Affiliate accrueSaas: skip invoiceId={} — partnerId={} chưa gắn referral nào",
                    invoice.getId(), invoice.getPartnerId());
            return;
        }
        AffiliateReferral referral = maybeReferral.get();

        // Chi tinh khach MOI — da co 1 commission SaaS truoc do (gia han lan sau)
        // thi khong tinh nua.
        if (commissionRepository.existsByReferralIdAndSourceType(
                referral.getId(), AffiliateCommissionSourceType.SAAS_INVOICE)) {
            log.info("Affiliate accrueSaas: skip invoiceId={} — referralId={} đã có commission SaaS trước đó "
                    + "(chỉ tính khách mới)", invoice.getId(), referral.getId());
            return;
        }

        AffiliateAccount affiliate = resolveEligibleAffiliate(referral, "accrueSaas:invoiceId=" + invoice.getId());
        if (affiliate == null) return;

        LocalDateTime now = LocalDateTime.now();
        Optional<AffiliateRule> maybeRule = ruleRepository.findActiveRule(
                AffiliateProductLine.SAAS_PROFESSIONAL, now);
        if (maybeRule.isEmpty()) {
            log.warn("Affiliate accrueSaas: no active rule for SAAS_PROFESSIONAL, skip invoiceId={}", invoice.getId());
            return;
        }
        AffiliateRule rule = maybeRule.get();
        BigDecimal effectivePercent = resolveCommissionPercent(affiliate, rule);

        long baseAmount = invoice.getTotalAmount() != null ? invoice.getTotalAmount().longValue() : 0L;
        if (baseAmount <= 0) {
            log.info("Affiliate accrueSaas: skip invoiceId={} — totalAmount <= 0", invoice.getId());
            return;
        }

        long commissionAmount = BigDecimal.valueOf(baseAmount)
                .multiply(effectivePercent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValue();
        if (commissionAmount <= 0) {
            log.info("Affiliate accrueSaas: skip invoiceId={} — hoa hồng làm tròn xuống = 0 (base={} percent={})",
                    invoice.getId(), baseAmount, effectivePercent);
            return;
        }

        AffiliateCommission commission = AffiliateCommission.builder()
                .affiliateId(affiliate.getId())
                .referralId(referral.getId())
                .sourceType(AffiliateCommissionSourceType.SAAS_INVOICE)
                .sourceRefId(invoice.getId().longValue())
                .period(null)
                .baseAmount(baseAmount)
                .revenueSharePercent(null)
                .commissionPercent(effectivePercent)
                .commissionAmount(commissionAmount)
                .currency(invoice.getCurrency())
                .status(AffiliateCommissionStatus.HOLD)
                .holdUntil(now)
                .createdAt(now)
                .build();
        // WHY khong bat DataIntegrityViolationException (xem comment trong attribute())?
        // -> Bao ve idempotency thuc su nam o applyPaidInvoice: no da check
        //    invoice.paymentStatus=="PAID" TRUOC KHI goi accrueSaas, nen 2 callback
        //    VNPay ban trung chi 1 nhanh di qua duoc check do. UNIQUE index van la
        //    hang rao cuoi cho race that su hiem, nhung KHONG bat o day de tranh
        //    poison ca transaction Postgres (moi INSERT/UPDATE sau do trong applyPaidInvoice
        //    se loi day theo neu bat exception ma khong rollback ca tx).
        commissionRepository.save(commission);
        // Bao KOL + SYSTEM_ADMIN ngay khi hoa hong PHAT SINH (trang thai HOLD), khong
        // doi toi luc admin duyet — admin can biet co viec can duyet, KOL can biet
        // khach cua minh da tra tien. AFTER_COMMIT: xem AffiliateEmailListener.
        eventPublisher.publishEvent(new AffiliateCommissionAccruedEvent(commission.getId()));
        log.info("Affiliate commission accrued: affiliateId={} invoiceId={} amount={} {} rate={}%",
                affiliate.getId(), invoice.getId(), commissionAmount, invoice.getCurrency(),
                effectivePercent);
    }

    @Override
    @Transactional
    public void reverseSaas(InvoiceSubscription invoice, String reason) {
        if (invoice == null || invoice.getId() == null) return;
        Optional<AffiliateCommission> maybe = commissionRepository.findBySourceTypeAndSourceRefIdAndPeriod(
                AffiliateCommissionSourceType.SAAS_INVOICE, invoice.getId().longValue(), null);
        if (maybe.isEmpty()) return;
        AffiliateCommission commission = maybe.get();
        String note = truncateNote("Refunded invoice " + invoice.getOrderId()
                + (reason != null ? ": " + reason : ""));

        switch (commission.getStatus()) {
            case HOLD, APPROVED -> {
                if (commission.getPayoutId() == null) {
                    commission.setStatus(AffiliateCommissionStatus.REJECTED);
                    commission.setNote(note);
                    commissionRepository.save(commission);
                    log.info("Affiliate commission rejected after refund: commissionId={} invoice={}",
                            commission.getId(), invoice.getOrderId());
                    return;
                }
                addClawback(commission, invoice, note);
            }
            case PAID -> addClawback(commission, invoice, note);
            default -> { /* REJECTED/CLAWBACK — không còn gì để thu hồi */ }
        }
    }

    /**
     * Tiền đã chi (hoặc đã chốt vào payout) thì không sửa dòng gốc — ghi dòng ÂM riêng.
     *
     * <p>WHY MANUAL_ADJUSTMENT + APPROVED? Unique index ux_affiliate_commissions_source
     * chặn dòng SAAS_INVOICE thứ hai cho cùng invoice, MANUAL_ADJUSTMENT được loại khỏi
     * index đó. APPROVED vì payout chỉ gom dòng APPROVED — dòng âm phải nằm trong tập đó
     * mới trừ được vào lần chi sau (xem AdminAffiliateController, nhánh tổng ≤ 0).</p>
     */
    private void addClawback(AffiliateCommission original, InvoiceSubscription invoice, String note) {
        boolean exists = commissionRepository.findAllByAffiliateIdOrderByCreatedAtDesc(original.getAffiliateId())
                .stream()
                .anyMatch(c -> c.getSourceType() == AffiliateCommissionSourceType.MANUAL_ADJUSTMENT
                        && invoice.getId().longValue() == (c.getSourceRefId() == null ? -1L : c.getSourceRefId())
                        && c.getCommissionAmount() != null && c.getCommissionAmount() < 0);
        if (exists) return;
        LocalDateTime now = LocalDateTime.now();
        commissionRepository.save(AffiliateCommission.builder()
                .affiliateId(original.getAffiliateId())
                .referralId(original.getReferralId())
                .sourceType(AffiliateCommissionSourceType.MANUAL_ADJUSTMENT)
                .sourceRefId(invoice.getId().longValue())
                .baseAmount(-original.getBaseAmount())
                .commissionPercent(original.getCommissionPercent())
                .commissionAmount(-original.getCommissionAmount())
                .currency(original.getCurrency())
                .status(AffiliateCommissionStatus.APPROVED)
                .holdUntil(now)
                .note(note)
                .createdAt(now)
                .build());
        log.warn("Affiliate clawback recorded after refund: affiliateId={} invoice={} amount=-{} {}",
                original.getAffiliateId(), invoice.getOrderId(), original.getCommissionAmount(),
                original.getCurrency());
    }

    private static String truncateNote(String s) {
        return s.length() > 255 ? s.substring(0, 255) : s;
    }

    @Override
    @Transactional
    public void accrueRoyalty(RoyaltyPeriod period) {
        if (period == null || period.getPartnerId() == null) return;

        Optional<AffiliateReferral> maybeReferral = referralRepository.findByReferredTypeAndReferredRefId(
                AffiliateReferredType.PARTNER, period.getPartnerId());
        if (maybeReferral.isEmpty()) return;
        AffiliateReferral referral = maybeReferral.get();

        // WHY chon product line theo Partner.type thay vi luon dung MOOVOS_FRANCHISE?
        // -> 2 dong san pham dung CHUNG co che royalty hang thang (cung bang
        //    royalty_periods, cung markCollected) nhung GIA TRI HOP DONG khac han
        //    nhau: MOOVPARK_LICENSING (COMPLEX, park vat ly nhieu khu) vs
        //    MOOVOS_FRANCHISE (CENTER goi Hyper License, phan mem 1 center). Truoc
        //    day accrueRoyalty luon tra rule MOOVOS_FRANCHISE cho CA HAI -> khong co
        //    duong dat % rieng cho Licensing du gia tri hop dong chenh xa. Partner o
        //    day CHAC CHAN la COMPLEX hoac CENTER Hyper (RoyaltyServiceImpl.
        //    getOrRefreshDraft da guard chargesPlatformFee truoc khi period ton tai).
        Partner partner = partnerRepository.findById(period.getPartnerId()).orElse(null);
        if (partner == null) {
            log.warn("Affiliate accrueRoyalty: partner not found partnerId={}, skip periodId={}",
                    period.getPartnerId(), period.getId());
            return;
        }
        AffiliateProductLine productLine = partner.getType() == PartnerType.COMPLEX
                ? AffiliateProductLine.MOOVPARK_LICENSING
                : AffiliateProductLine.MOOVOS_FRANCHISE;

        LocalDateTime now = LocalDateTime.now();
        Optional<AffiliateRule> maybeRule = ruleRepository.findActiveRule(productLine, now);
        if (maybeRule.isEmpty()) {
            log.warn("Affiliate accrueRoyalty: no active rule for {}, skip periodId={}", productLine, period.getId());
            return;
        }
        AffiliateRule rule = maybeRule.get();

        // Tran so ky tra (recurringMonths=NULL = tron doi hop dong, khong chan).
        // WHY van dung sourceType=FRANCHISE_ROYALTY (khong tach theo productLine)?
        // -> Day la PHAN LOAI NGUON PHAT SINH (tu royalty_periods, khac SAAS_INVOICE),
        //    khong phai phan loai san pham — ca Licensing lan Franchise deu di qua
        //    accrueRoyalty/markCollected. Tach rieng se phai doi enum DB da co du
        //    lieu that (AffiliateCommissionSourceType), khong can thiet cho muc dich
        //    dem tran recurringMonths (query nay da loc theo referralId, la 1 partner
        //    duy nhat, tu nhien chi CUNG mot productLine roi).
        if (rule.getRecurringMonths() != null) {
            long paidSoFar = commissionRepository.countByReferralIdAndSourceType(
                    referral.getId(), AffiliateCommissionSourceType.FRANCHISE_ROYALTY);
            if (paidSoFar >= rule.getRecurringMonths()) {
                log.info("Affiliate accrueRoyalty: recurringMonths cap reached ({}), skip referralId={} periodId={}",
                        rule.getRecurringMonths(), referral.getId(), period.getId());
                return;
            }
        }

        AffiliateAccount affiliate = resolveEligibleAffiliate(referral, "accrueRoyalty:periodId=" + period.getId());
        if (affiliate == null) return;
        BigDecimal effectivePercent = resolveCommissionPercent(affiliate, rule);

        // WHY base = period.feeAmount (khong phai gross cua trung tam)?
        // -> Dung nguyen van spec: "doi tac nhan 10% CUA PHAN Moov Park nhan duoc",
        //    khong phai 10% tren doanh thu goc cua trung tam. feeAmount DA la
        //    (gross+adjustment) x feeRateSnapshot — phan MoovPark thuc su thu.
        //
        // WHY quy doi qua CurrencyResolver.majorToMinor o day?
        // -> period.feeAmount luu DON VI CHINH (mirror phi nen tang/hoc phi/MoovPass:
        //    S$3 -> luu 3), trong khi affiliate_commissions.commission_amount VA
        //    accrueSaas (Luong 1) deu luu DON VI NHO NHAT (S$120 -> 12000 cents, mirror
        //    plan_pricing/invoice_subscriptions). Khong quy doi -> hoa hong Luong 2 sai
        //    100 lan cho SGD/MYR/THB/PHP (VND/IDR khong lo vi factor=1). Moi noi doc lai
        //    commission_amount (FE dashboard KOL, /admin/system/affiliate,
        //    AdminRevenueService.buildCommissions) deu gia dinh dung 1 quy uoc duy nhat.
        long baseAmountMajor = period.getFeeAmount() != null ? period.getFeeAmount() : 0L;
        if (baseAmountMajor <= 0) return;
        long baseAmount = CurrencyResolver.majorToMinor(baseAmountMajor, period.getCurrency());

        long commissionAmount = BigDecimal.valueOf(baseAmount)
                .multiply(effectivePercent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                .longValue();
        if (commissionAmount <= 0) return;

        AffiliateCommission commission = AffiliateCommission.builder()
                .affiliateId(affiliate.getId())
                .referralId(referral.getId())
                .sourceType(AffiliateCommissionSourceType.FRANCHISE_ROYALTY)
                .sourceRefId(period.getId())
                .period(period.getPeriod())
                .baseAmount(baseAmount)
                .revenueSharePercent(period.getFeeRateSnapshot())
                .commissionPercent(effectivePercent)
                .commissionAmount(commissionAmount)
                .currency(period.getCurrency())
                .status(AffiliateCommissionStatus.HOLD)
                .holdUntil(now)
                .createdAt(now)
                .build();
        // Khong bat DataIntegrityViolationException — cung ly do accrueSaas: idempotency
        // thuc su nam o RoyaltyServiceImpl.markCollected (check status CLOSED truoc khi
        // chuyen COLLECTED), UNIQUE index chi la hang rao cuoi cho race cuc hiem.
        commissionRepository.save(commission);
        eventPublisher.publishEvent(new AffiliateCommissionAccruedEvent(commission.getId()));
        log.info("Affiliate royalty commission accrued: affiliateId={} periodId={} period={} amount={} {} rate={}%",
                affiliate.getId(), period.getId(), period.getPeriod(), commissionAmount, period.getCurrency(),
                effectivePercent);
    }

    /**
     * % hoa hồng thực áp cho 1 affiliate — ưu tiên mức đàm phán riêng trên account,
     * fallback rule chung theo dòng sản phẩm.
     *
     * <p>WHY override nằm trên account chứ không phải thêm cột affiliateId vào
     * affiliate_rules? -> affiliate_rules là APPEND-ONLY và mang ngữ nghĩa "chương
     * trình đang chạy với mức X" (còn giữ recurringMonths, valid_from/to). Nhét
     * affiliateId vào đó sẽ nhân bản mọi row rule cho từng KOL, và mỗi lần đổi mức
     * cho 1 người lại đẻ 1 row lịch sử toàn cục. Mức riêng là thuộc tính của HỢP
     * ĐỒNG với người đó → thuộc về account. Lịch sử vẫn bất động vì
     * affiliate_commissions luôn snapshot commission_percent lúc accrue.</p>
     *
     * <p>Rule chung VẪN phải tồn tại kể cả khi có override — rule là công tắc
     * "dòng sản phẩm này có trả hoa hồng không" + nguồn của recurringMonths.</p>
     */
    private BigDecimal resolveCommissionPercent(AffiliateAccount affiliate, AffiliateRule rule) {
        BigDecimal override = affiliate.getCommissionPercentOverride();
        if (override != null && override.compareTo(BigDecimal.ZERO) > 0) {
            log.info("Affiliate: dùng % hoa hồng riêng affiliateId={} override={}% (rule chung={}%)",
                    affiliate.getId(), override, rule.getCommissionPercent());
            return override;
        }
        return rule.getCommissionPercent();
    }

    /**
     * Resolve + validate affiliate của 1 referral — dùng chung cho accrueSaas
     * và accrueRoyalty: phải tồn tại, ACTIVE, và (nếu referrer là Partner) gói
     * đang hiệu lực phải cho phép feature AFFILIATE (chặn Trial farm mã).
     * Trả null (đã log lý do) nếu bất kỳ điều kiện nào không đạt.
     */
    private AffiliateAccount resolveEligibleAffiliate(AffiliateReferral referral, String logContext) {
        AffiliateAccount affiliate = accountRepository.findById(referral.getAffiliateId()).orElse(null);
        if (affiliate == null || !affiliate.isActive()) {
            log.warn("Affiliate {}: affiliate missing/suspended affiliateId={}", logContext, referral.getAffiliateId());
            return null;
        }

        if (affiliate.getReferrerType() == AffiliateReferrerType.PARTNER
                && affiliate.getReferrerRefId() != null) {
            try {
                boolean allowed = quotaValidator.snapshot(affiliate.getReferrerRefId()).feature(PlanFeature.AFFILIATE);
                if (!allowed) {
                    log.info("Affiliate {}: referrer plan does not allow affiliate, skip affiliateId={}",
                            logContext, affiliate.getId());
                    return null;
                }
            } catch (Exception ex) {
                log.warn("Affiliate {}: could not resolve referrer plan, skip affiliateId={} err={}",
                        logContext, affiliate.getId(), ex.getMessage());
                return null;
            }
        }
        return affiliate;
    }

    @Override
    public Optional<AffiliateCheckoutDiscount> resolveCheckoutDiscount(String code, long baseAmount, boolean isVnd) {
        if (code == null || code.isBlank() || baseAmount <= 0) return Optional.empty();

        String normalized = code.trim().toUpperCase();
        Optional<AffiliateAccount> maybeAffiliate = accountRepository.findByCode(normalized);
        if (maybeAffiliate.isEmpty()) return Optional.empty(); // không phải mã affiliate — caller thử promo
        AffiliateAccount affiliate = maybeAffiliate.get();
        if (!affiliate.isActive()) return Optional.empty(); // SUSPENDED coi như không tồn tại ở checkout

        long discount = 0;
        // WHY hết hạn / hết lượt vẫn trả về Optional CÓ giá trị (discount=0),
        // không phải Optional.empty()?
        // -> empty nghĩa là "code này không phải mã affiliate" và caller sẽ đem
        //    đi thử như promo code rồi ném "Mã giảm giá không tồn tại". Mã KOL
        //    hết khuyến mãi vẫn là mã HỢP LỆ: nó còn phải gắn referral ở
        //    applyPaidInvoice để KOL ăn hoa hồng. Chỉ số tiền giảm về 0.
        if (affiliate.hasCustomerDiscount() && isDiscountStillGranted(affiliate, normalized)) {
            discount = BigDecimal.valueOf(baseAmount)
                    .multiply(affiliate.getCustomerDiscountPercent())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
                    .min(BigDecimal.valueOf(baseAmount)) // không giảm quá giá trị đơn
                    .longValue();
        }
        return Optional.of(new AffiliateCheckoutDiscount(affiliate, discount, baseAmount, baseAmount - discount));
    }

    /**
     * Quyền giảm giá của 1 mã còn hiệu lực không — cửa sổ thời gian + trần lượt.
     * Cả 2 NULL = không giới hạn (hành vi của mọi account trước migration
     * V20260905_12).
     */
    private boolean isDiscountStillGranted(AffiliateAccount affiliate, String normalizedCode) {
        if (!affiliate.isDiscountWindowOpenAt(LocalDateTime.now())) {
            log.info("Affiliate discount: hết hạn khuyến mãi code={} discountValidTo={} — mã vẫn gắn referral",
                    normalizedCode, affiliate.getDiscountValidTo());
            return false;
        }
        Integer cap = affiliate.getDiscountMaxRedemptions();
        if (cap == null) return true;

        long used = invoiceRepository.countPaidAffiliateDiscountUses(normalizedCode);
        if (used >= cap) {
            log.info("Affiliate discount: hết lượt giảm giá code={} used={}/{} — mã vẫn gắn referral",
                    normalizedCode, used, cap);
            return false;
        }
        return true;
    }
}
