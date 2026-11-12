package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.MoovOsBlock;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.SuggestedAction;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.TalentBlock;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Gợi ý up-sell / cross-sell cho một trung tâm, tính lúc mở hồ sơ (không lưu bảng).
 *
 * <p>Quy tắc mặc định, xếp theo độ ưu tiên:
 * <ol>
 *   <li>chưa nối MoovOS → mời dùng thử;</li>
 *   <li>trial → chuyển gói trả phí (kèm số ngày còn lại);</li>
 *   <li>gói trả phí sắp hết hạn trong {@code expiry-days} ngày → gia hạn;</li>
 *   <li>một tài nguyên (học viên/giáo viên/lớp/nhân sự) đạt {@code usage-percent}% trần → nâng gói;</li>
 *   <li>gói trả phí thiếu một tính năng bán thêm → cross-sell tính năng;</li>
 *   <li>trung tâm đang có lớp nhưng chưa dùng Talent → giới thiệu Talent.</li>
 * </ol>
 *
 * <p>Không dùng {@code crm_account_usage.active_students} vì cột đó đếm sai trạng thái học viên; quota lấy từ
 * {@link PlanQuotaValidator} (đếm trực tiếp, đúng trạng thái). Mỗi hồ sơ chỉ gọi quota một lần.</p>
 */
@Slf4j
@Service
public class CrmSuggestionService {

    /** Thứ tự ưu tiên khi một gói thiếu nhiều tính năng: bán cái gần nhu cầu vận hành trước. */
    private static final List<PlanFeature> FEATURE_GAP_ORDER = List.of(
            PlanFeature.RECRUITMENT, PlanFeature.ADVANCED_REPORTS, PlanFeature.CUSTOM_DOMAIN,
            PlanFeature.EVENTS, PlanFeature.MOOVPASS, PlanFeature.NOTIFICATIONS);

    private final PartnerRepository partnerRepository;
    private final PlanQuotaValidator quotaValidator;
    private final boolean enabled;
    private final int expiryDays;
    private final int usagePercent;
    private final int maxItems;

    public CrmSuggestionService(PartnerRepository partnerRepository, PlanQuotaValidator quotaValidator,
                                @Value("${app.crm.suggestions.enabled:true}") boolean enabled,
                                @Value("${app.crm.suggestions.expiry-days:30}") int expiryDays,
                                @Value("${app.crm.suggestions.usage-percent:80}") int usagePercent,
                                @Value("${app.crm.suggestions.max-items:3}") int maxItems) {
        this.partnerRepository = partnerRepository;
        this.quotaValidator = quotaValidator;
        this.enabled = enabled;
        this.expiryDays = Math.max(1, expiryDays);
        this.usagePercent = Math.min(100, Math.max(50, usagePercent));
        this.maxItems = Math.min(6, Math.max(1, maxItems));
    }

    public List<SuggestedAction> suggest(CrmAccount account, MoovOsBlock moovos, TalentBlock talent) {
        if (!enabled) return List.of();
        List<SuggestedAction> out = new ArrayList<>();
        if (account.getPartnerId() == null || moovos == null) {
            out.add(new SuggestedAction("MOOVOS_NOT_CONNECTED", "CROSS_SELL", 10, null, null,
                    null, null, null, null, null));
            return out;
        }
        Partner partner = partnerRepository.findById(account.getPartnerId()).orElse(null);
        if (partner == null) {
            out.add(new SuggestedAction("MOOVOS_NOT_CONNECTED", "CROSS_SELL", 10, moovos.planName(), null,
                    null, null, null, null, null));
            return out;
        }

        boolean trial = partner.isTrialPlan();
        if (trial) {
            LocalDate end = firstDate(partner.getTrialEndDate(), partner.getSubscriptionExpiry());
            out.add(new SuggestedAction("TRIAL_CONVERSION", "UP_SELL", 20, moovos.planName(), null,
                    null, null, null, end == null ? null : ChronoUnit.DAYS.between(LocalDate.now(), end), null));
        } else {
            LocalDate expiry = firstDate(partner.getSubscriptionExpiry(), null);
            if (expiry != null) {
                long days = ChronoUnit.DAYS.between(LocalDate.now(), expiry);
                if (days <= expiryDays) {
                    out.add(new SuggestedAction("RENEWAL_DUE", "RENEWAL", 30, moovos.planName(), null,
                            null, null, null, days, null));
                }
            }
            var snapshot = snapshotOf(partner);
            quotaSuggestion(snapshot, moovos.planName()).ifPresent(out::add);
            featureGap(snapshot, moovos.planName()).ifPresent(out::add);
        }
        if (talent == null && moovos.usage() != null && moovos.usage().openClasses() > 0) {
            out.add(new SuggestedAction("TALENT_CROSS_SELL", "CROSS_SELL", 60, moovos.planName(), null,
                    null, null, null, null, null));
        }

        return out.stream().sorted(Comparator.comparingInt(SuggestedAction::priority)).limit(maxItems).toList();
    }

    /** Đọc quota một lần cho cả gợi ý trần và gợi ý tính năng; lỗi dữ liệu gói thì bỏ qua, không làm hỏng hồ sơ. */
    private PlanQuotaValidator.QuotaSnapshot snapshotOf(Partner partner) {
        try {
            return quotaValidator.snapshot(partner.getId());
        } catch (RuntimeException ex) {
            log.debug("[CRM-SUGGESTION] không đọc được quota của partner {}: {}", partner.getId(), ex.getClass().getSimpleName());
            return null;
        }
    }

    private java.util.Optional<SuggestedAction> quotaSuggestion(PlanQuotaValidator.QuotaSnapshot snapshot, String planName) {
        if (snapshot == null) return java.util.Optional.empty();
        SuggestedAction best = null;
        for (QuotaResource resource : List.of(QuotaResource.STUDENT, QuotaResource.TEACHER,
                QuotaResource.CLASS, QuotaResource.STAFF)) {
            var q = snapshot.quota(resource);
            if (q == null || q.unlimited()) continue;
            int percent = q.limit() <= 0 ? 100 : (int) Math.min(999, Math.round(q.current() * 100.0 / q.limit()));
            if (percent < usagePercent && q.limit() > 0) continue;
            if (best == null || percent > best.percent()) {
                best = new SuggestedAction("USAGE_LIMIT", "UP_SELL", 40, planName, resource.name(),
                        (int) Math.min(Integer.MAX_VALUE, q.current()), q.limit(), percent, null, null);
            }
        }
        return java.util.Optional.ofNullable(best);
    }

    private java.util.Optional<SuggestedAction> featureGap(PlanQuotaValidator.QuotaSnapshot snapshot, String planName) {
        if (snapshot == null) return java.util.Optional.empty();
        // Bỏ qua khi gói không có plan_limits (mọi feature false do thiếu dữ liệu): chỉ báo khi plan có ít nhất một feature bật.
        boolean anyEnabled = snapshot.features().values().stream().anyMatch(Boolean.TRUE::equals);
        if (!anyEnabled) return java.util.Optional.empty();
        for (PlanFeature feature : FEATURE_GAP_ORDER) {
            if (!snapshot.feature(feature)) {
                return java.util.Optional.of(new SuggestedAction("FEATURE_GAP", "CROSS_SELL", 50, planName, null,
                        null, null, null, null, feature.name()));
            }
        }
        return java.util.Optional.empty();
    }

    private static LocalDate firstDate(java.time.LocalDateTime first, java.time.LocalDateTime second) {
        if (first != null) return first.toLocalDate();
        return second == null ? null : second.toLocalDate();
    }
}
