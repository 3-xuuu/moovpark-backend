package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.MoovOsBlock;
import com.moovpark.moovparkbackend.dto.response.CrmAccountResponses.UsageBrief;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.QuotaSnapshot;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.ResolvedQuota;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Quy tắc gợi ý Phase E3, kiểm không cần DB. */
class CrmSuggestionTest {

    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final PlanQuotaValidator quota = mock(PlanQuotaValidator.class);

    private CrmSuggestionService service(boolean enabled, int expiryDays, int usagePercent, int maxItems) {
        return new CrmSuggestionService(partners, quota, enabled, expiryDays, usagePercent, maxItems);
    }

    private static Partner partner(boolean trial) {
        Partner p = new Partner();
        p.setId(1);
        p.setPlanName(trial ? "Trial" : "Professional");
        p.setIsTrial(trial);
        return p;
    }

    private static MoovOsBlock moovos(LocalDateTime expiry, int openClasses) {
        return new MoovOsBlock(1, "Sao Mai", "Professional", expiry, List.of(),
                new UsageBrief(10, openClasses, LocalDateTime.now(), LocalDateTime.now()));
    }

    private static CrmAccount account() {
        return CrmAccount.builder().partnerId(1).build();
    }

    private static QuotaSnapshot snapshot(QuotaResource resource, int limit, long current, PlanFeature missing) {
        Map<QuotaResource, ResolvedQuota> quotas = new EnumMap<>(QuotaResource.class);
        quotas.put(resource, new ResolvedQuota(resource, "Professional", limit, current));
        Map<PlanFeature, Boolean> features = new EnumMap<>(PlanFeature.class);
        for (PlanFeature f : PlanFeature.values()) features.put(f, f != missing);
        return new QuotaSnapshot("Professional", quotas, features);
    }

    @Test
    @DisplayName("Chưa nối MoovOS: gợi ý kết nối, không đọc quota")
    void notConnected() {
        var out = service(true, 30, 80, 3).suggest(CrmAccount.builder().build(), null, null);
        assertEquals(1, out.size());
        assertEquals("MOOVOS_NOT_CONNECTED", out.get(0).code());
        assertEquals("CROSS_SELL", out.get(0).kind());
    }

    @Test
    @DisplayName("Trial: gợi ý chuyển gói trả phí kèm số ngày còn lại")
    void trialConversion() {
        var p = partner(true);
        p.setTrialEndDate(LocalDateTime.now().plusDays(7));
        when(partners.findById(1)).thenReturn(Optional.of(p));

        var out = service(true, 30, 80, 3).suggest(account(), moovos(null, 0), null);

        assertEquals("TRIAL_CONVERSION", out.get(0).code());
        assertEquals("UP_SELL", out.get(0).kind());
        assertEquals(7L, out.get(0).daysLeft());
    }

    @Test
    @DisplayName("Gói trả phí sắp hết hạn: gợi ý gia hạn")
    void renewalDue() {
        var p = partner(false);
        p.setSubscriptionExpiry(LocalDateTime.now().plusDays(12));
        when(partners.findById(1)).thenReturn(Optional.of(p));
        when(quota.snapshot(1)).thenReturn(snapshot(QuotaResource.STUDENT, 100, 10, null));

        var out = service(true, 30, 80, 3).suggest(account(), moovos(LocalDateTime.now().plusDays(12), 0), null);

        assertEquals("RENEWAL_DUE", out.get(0).code());
        assertEquals("RENEWAL", out.get(0).kind());
        assertEquals(12L, out.get(0).daysLeft());
    }

    @Test
    @DisplayName("Tài nguyên đạt 80% trần: gợi ý nâng gói, kèm số đang dùng")
    void usageLimit() {
        when(partners.findById(1)).thenReturn(Optional.of(partner(false)));
        when(quota.snapshot(1)).thenReturn(snapshot(QuotaResource.STUDENT, 100, 90, null));

        var out = service(true, 30, 80, 3).suggest(account(), moovos(null, 0), null);

        var usage = out.stream().filter(s -> s.code().equals("USAGE_LIMIT")).findFirst().orElseThrow();
        assertEquals("STUDENT", usage.resource());
        assertEquals(90, usage.used());
        assertEquals(100, usage.limit());
        assertEquals(90, usage.percent());
    }

    @Test
    @DisplayName("Gói paid thiếu tính năng: gợi ý bán chéo đúng tính năng ưu tiên")
    void featureGap() {
        when(partners.findById(1)).thenReturn(Optional.of(partner(false)));
        when(quota.snapshot(1)).thenReturn(snapshot(QuotaResource.STUDENT, 100, 10, PlanFeature.RECRUITMENT));

        var out = service(true, 30, 80, 3).suggest(account(), moovos(null, 0), null);

        var feature = out.stream().filter(s -> s.code().equals("FEATURE_GAP")).findFirst().orElseThrow();
        assertEquals("RECRUITMENT", feature.feature());
    }

    @Test
    @DisplayName("Tắt cờ: không trả gợi ý; max-items cắt danh sách")
    void flagAndLimit() {
        assertEquals(0, service(false, 30, 80, 3).suggest(account(), moovos(null, 5), null).size());

        when(partners.findById(1)).thenReturn(Optional.of(partner(true)));
        when(quota.snapshot(1)).thenReturn(snapshot(QuotaResource.STUDENT, 100, 10, null));
        var out = service(true, 30, 80, 1).suggest(account(), moovos(null, 5), null);
        assertTrue(out.size() <= 1);
    }
}
