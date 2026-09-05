package com.moovpark.moovparkbackend.services.affiliate;

import com.moovpark.moovparkbackend.dto.response.AdminAffiliateResponses.AffiliateDiagnosis;
import com.moovpark.moovparkbackend.dto.response.AdminAffiliateResponses.InvoiceVerdict;
import com.moovpark.moovparkbackend.models.AffiliateAccount;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.AffiliateReferral;
import com.moovpark.moovparkbackend.models.AffiliateRule;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferrerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.AffiliateAccountRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateReferralRepository;
import com.moovpark.moovparkbackend.repositories.AffiliateRuleRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Trả lời câu hỏi support phổ biến nhất của module affiliate: <b>"khách này đã
 * mua gói rồi mà sao đối tác không thấy hoa hồng?"</b>
 *
 * <p><b>WHY cần dịch vụ riêng khi AffiliateServiceImpl.accrueSaas đã log đủ
 * lý do skip?</b> Log đó nằm trên server: muốn đọc phải có quyền SSH, phải biết
 * khoảng thời gian, và log xoay vòng theo ngày. Người trả lời khách lại là
 * người KHÔNG có mấy thứ đó. Ở đây chạy lại đúng bộ điều kiện ấy theo yêu cầu,
 * trả về dạng đọc được ngay trên màn hình.</p>
 *
 * <p><b>Bộ điều kiện PHẢI khớp accrueSaas.</b> Sửa guard bên đó mà quên bên này
 * thì công cụ chẩn đoán sẽ nói dối — tệ hơn hẳn việc không có nó. Mọi nhánh
 * dưới đây đều chú thích guard tương ứng.</p>
 *
 * <p>Hoàn toàn READ-ONLY: không sửa, không tạo, không bù dòng hoa hồng nào. Bù
 * là việc của endpoint điều chỉnh tay, có lý do và dấu vết riêng.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AffiliateDiagnosticService {

    private final PartnerRepository partnerRepository;
    private final AffiliateReferralRepository referralRepository;
    private final AffiliateAccountRepository accountRepository;
    private final AffiliateCommissionRepository commissionRepository;
    private final AffiliateRuleRepository ruleRepository;
    private final InvoiceSubscriptionRepository invoiceRepository;
    private final PlanQuotaValidator quotaValidator;

    public AffiliateDiagnosis diagnose(Integer partnerId) {
        Partner partner = partnerRepository.findById(partnerId).orElse(null);
        if (partner == null) {
            return AffiliateDiagnosis.notFound(partnerId);
        }

        List<String> blockers = new ArrayList<>();

        // ── Guard 1 (accrueSaas): khách phải được gắn cho 1 affiliate ──
        Optional<AffiliateReferral> maybeReferral = referralRepository
                .findByReferredTypeAndReferredRefId(AffiliateReferredType.PARTNER, partnerId);
        if (maybeReferral.isEmpty()) {
            blockers.add("Khách này CHƯA được gắn với đối tác giới thiệu nào. Mã giới thiệu chỉ gắn "
                    + "được lúc đăng ký hoặc lúc khách gõ mã ở ô giảm giá khi thanh toán. "
                    + "Gắn tay bằng nút \"Gán khách tay\" ở tab Đối tác nếu deal chốt ngoài hệ thống.");
            return new AffiliateDiagnosis(partnerId, partner.getName(), false,
                    null, null, null, null, null, null, blockers, buildInvoiceVerdicts(partnerId, null, false));
        }
        AffiliateReferral referral = maybeReferral.get();

        AffiliateAccount affiliate = accountRepository.findById(referral.getAffiliateId()).orElse(null);
        if (affiliate == null) {
            blockers.add("Dữ liệu hỏng: khách được gắn với affiliateId=" + referral.getAffiliateId()
                    + " nhưng tài khoản đó không còn tồn tại.");
            return new AffiliateDiagnosis(partnerId, partner.getName(), true,
                    referral.getAffiliateId(), referral.getCodeSnapshot(), null, null,
                    referral.getSource().name(), referral.getAttributedAt(),
                    blockers, buildInvoiceVerdicts(partnerId, referral.getId(), false));
        }

        // ── Guard 2 (resolveEligibleAffiliate): account phải ACTIVE ──
        if (!affiliate.isActive()) {
            blockers.add("Tài khoản đối tác đang ở trạng thái " + affiliate.getStatus()
                    + " — chỉ ACTIVE mới ăn được hoa hồng. Bật lại ở tab Đối tác.");
        }

        // ── Guard 3 (resolveEligibleAffiliate): gói của đối tác phải cho phép AFFILIATE ──
        // Chỉ áp cho affiliate loại PARTNER (KOL standalone không có gói nào).
        if (affiliate.getReferrerType() == AffiliateReferrerType.PARTNER
                && affiliate.getReferrerRefId() != null) {
            try {
                if (!quotaValidator.snapshot(affiliate.getReferrerRefId()).feature(PlanFeature.AFFILIATE)) {
                    blockers.add("Gói hiện tại của chính đối tác giới thiệu không bật tính năng affiliate "
                            + "(thường gặp với gói Trial). Nâng gói cho đối tác thì hoa hồng PHÁT SINH SAU "
                            + "đó mới được ghi.");
                }
            } catch (Exception ex) {
                blockers.add("Không đọc được gói của đối tác giới thiệu (" + ex.getMessage()
                        + ") — hoa hồng sẽ bị bỏ qua cho tới khi đọc được.");
            }
        }

        // ── Guard 4 (accrueSaas): phải có rule đang hiệu lực cho dòng SaaS ──
        Optional<AffiliateRule> rule = ruleRepository.findActiveRule(
                AffiliateProductLine.SAAS_PROFESSIONAL, LocalDateTime.now());
        if (rule.isEmpty()) {
            blockers.add("Không có tỷ lệ hoa hồng nào đang hiệu lực cho dòng SAAS_PROFESSIONAL. "
                    + "Tạo tỷ lệ ở tab Tỷ lệ — tỷ lệ chỉ áp cho giao dịch phát sinh SAU khi tạo.");
        }

        // ── Guard 5 (accrueSaas): chỉ tính KHÁCH MỚI, 1 lần duy nhất ──
        boolean alreadyPaidOnce = commissionRepository.existsByReferralIdAndSourceType(
                referral.getId(), AffiliateCommissionSourceType.SAAS_INVOICE);
        if (alreadyPaidOnce) {
            blockers.add("Khách này ĐÃ sinh hoa hồng SaaS một lần rồi — theo thiết kế mỗi khách chỉ "
                    + "tính hoa hồng cho lần mua ĐẦU TIÊN, các lần gia hạn sau không tính nữa.");
        }

        return new AffiliateDiagnosis(
                partnerId, partner.getName(), true,
                affiliate.getId(), affiliate.getCode(), affiliate.getDisplayName(), affiliate.getStatus(),
                referral.getSource().name(), referral.getAttributedAt(),
                blockers, buildInvoiceVerdicts(partnerId, referral.getId(), alreadyPaidOnce));
    }

    /**
     * Phán quyết từng hoá đơn của khách — vì sao hoá đơn này ra/không ra hoa hồng.
     *
     * <p>Đây là phần trả lời được câu hỏi thật của người dùng ("tháng trước nó
     * mua mà"), thay vì chỉ nói tình trạng chung chung ở mức tài khoản.</p>
     */
    private List<InvoiceVerdict> buildInvoiceVerdicts(Integer partnerId, Long referralId, boolean alreadyPaidOnce) {
        List<InvoiceSubscription> invoices = invoiceRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);

        // Hoá đơn nào đã thực sự đẻ ra dòng hoa hồng — đối chiếu theo sourceRefId.
        List<Long> commissionedInvoiceIds = referralId == null ? List.of()
                : commissionRepository.findAllByAffiliateIdOrderByCreatedAtDesc(
                                resolveAffiliateIdOf(referralId)).stream()
                        .filter(c -> c.getSourceType() == AffiliateCommissionSourceType.SAAS_INVOICE)
                        .map(AffiliateCommission::getSourceRefId)
                        .filter(java.util.Objects::nonNull)
                        .toList();

        List<InvoiceVerdict> result = new ArrayList<>();
        boolean seenCommissioned = false;
        for (InvoiceSubscription inv : invoices) {
            boolean commissioned = inv.getId() != null
                    && commissionedInvoiceIds.contains(inv.getId().longValue());
            if (commissioned) seenCommissioned = true;

            result.add(new InvoiceVerdict(
                    inv.getId(), inv.getOrderId(), inv.getPlanName(), inv.getPurchaseType(),
                    inv.getPaymentStatus(), inv.getTotalAmount() != null ? inv.getTotalAmount().longValue() : null,
                    inv.getCurrency(), inv.getPaymentDate(), commissioned,
                    verdictFor(inv, commissioned, referralId, alreadyPaidOnce && !seenCommissioned)));
        }
        return result;
    }

    /** Affiliate sở hữu 1 referral — cần để lọc commission theo affiliate. */
    private Long resolveAffiliateIdOf(Long referralId) {
        return referralRepository.findById(referralId).map(AffiliateReferral::getAffiliateId).orElse(-1L);
    }

    /**
     * Lý do 1 hoá đơn cụ thể không ra hoa hồng — thứ tự kiểm PHẢI khớp accrueSaas
     * để lời giải thích trùng với hành vi thật.
     */
    private String verdictFor(InvoiceSubscription inv, boolean commissioned,
                              Long referralId, boolean blockedByEarlierCommission) {
        if (commissioned) return "Đã ghi hoa hồng cho hoá đơn này.";
        if (referralId == null) return "Khách chưa gắn đối tác nào tại thời điểm rà soát.";
        if (!"PAID".equalsIgnoreCase(inv.getPaymentStatus())) {
            return "Hoá đơn chưa thanh toán thành công (" + inv.getPaymentStatus()
                    + ") — hoa hồng chỉ ghi khi tiền thực về.";
        }
        if (!"UPGRADE".equalsIgnoreCase(inv.getPurchaseType())) {
            return "Đây là đơn " + inv.getPurchaseType() + ", không phải mua/nâng gói — theo thiết kế "
                    + "chỉ đơn UPGRADE mới tính hoa hồng.";
        }
        if (PlanType.fromDisplayName(inv.getPlanName()) != PlanType.PROFESSIONAL) {
            return "Gói \"" + inv.getPlanName() + "\" không thuộc dòng trả hoa hồng "
                    + "(chỉ Professional).";
        }
        if (blockedByEarlierCommission) {
            return "Khách đã sinh hoa hồng ở một hoá đơn TRƯỚC đó — mỗi khách chỉ tính lần mua đầu tiên.";
        }
        if (inv.getTotalAmount() == null || inv.getTotalAmount().longValue() <= 0) {
            return "Giá trị đơn bằng 0 — không có cơ sở tính hoa hồng.";
        }
        return "Đủ điều kiện nhưng KHÔNG có dòng hoa hồng. Nguyên nhân thường là trạng thái tài khoản "
                + "đối tác / gói của đối tác / tỷ lệ hoa hồng tại thời điểm khách trả tiền — xem danh "
                + "sách chặn phía trên. Bù bằng nút điều chỉnh tay nếu xác định là thiếu sót.";
    }
}
