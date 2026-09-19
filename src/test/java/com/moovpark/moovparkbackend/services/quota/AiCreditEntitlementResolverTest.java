package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.models.AiAddonSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.repositories.AiAddonSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PlanLimitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Hạn mức credit Moov AI — thay cho hardcode `aiEnabled=true, aiMonthlyTurns=-1`.
 *
 * Mọi ca ở đây đều là loại hỏng IM LẶNG: sai thì AI vẫn chạy, khách vẫn được phục vụ,
 * chỉ là sai người trả tiền. Không có ca nào tự lộ ra qua lỗi runtime.
 */
class AiCreditEntitlementResolverTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 9, 16);

    private PlanLimitRepository planLimits;
    private AiAddonSubscriptionRepository addons;
    private AiCreditEntitlementResolver resolver;

    @BeforeEach
    void setUp() {
        planLimits = mock(PlanLimitRepository.class);
        addons = mock(AiAddonSubscriptionRepository.class);
        when(addons.findByRootPartnerId(anyInt())).thenReturn(Optional.empty());
        resolver = new AiCreditEntitlementResolver(planLimits, addons);
    }

    private Partner root(int id, String planName) {
        return Partner.builder().id(id).planName(planName).build();
    }

    private void seedLimit(String code, int credits) {
        when(planLimits.findByPlanCode(code))
                .thenReturn(Optional.of(PlanLimit.builder().aiMonthlyCredits(credits).build()));
    }

    // ── Hạn mức gồm sẵn theo gói (bảng §4.1) ────────────────────────────────

    @Test
    void professionalGetsTheFlatThousand() {
        seedLimit("PROFESSIONAL", 1000);
        assertThat(resolver.monthlyCreditsFor(root(1, "Professional"), TODAY)).isEqualTo(1000);
    }

    @Test
    void trialGetsTheTasterAllowance() {
        seedLimit("TRIAL", 200);
        assertThat(resolver.monthlyCreditsFor(root(1, "Trial"), TODAY)).isEqualTo(200);
    }

    @Test
    void trialCreditPeriodStartsOnceAtTrialStartNotEveryMonth() {
        Partner trial = Partner.builder()
                .id(1).planName("Trial")
                .trialStartDate(LocalDateTime.of(2026, 7, 3, 10, 30))
                .build();

        assertThat(resolver.creditPeriodStartFor(trial, TODAY)).isEqualTo(LocalDate.of(2026, 7, 3));
        assertThat(resolver.creditPeriodStartFor(trial, TODAY.plusMonths(1))).isEqualTo(LocalDate.of(2026, 7, 3));
    }

    @Test
    void paidCreditPeriodStillResetsAtMonthStart() {
        assertThat(resolver.creditPeriodStartFor(root(1, "Professional"), TODAY))
                .isEqualTo(LocalDate.of(2026, 9, 1));
    }

    @Test
    void hyperResolvesThroughTheDbCodeNotTheEnumName() {
        // Ca đã từng trượt: enum là HYPER_LICENSE, code DB là HYPER_LICENSING.
        // Dùng name() thì không khớp row nào → rơi vào fail-closed → Hyper mất sạch credit.
        seedLimit("HYPER_LICENSING", 20_000);
        assertThat(resolver.monthlyCreditsFor(root(1, "Hyper License"), TODAY)).isEqualTo(20_000);
        verify(planLimits).findByPlanCode("HYPER_LICENSING");
        verify(planLimits, never()).findByPlanCode("HYPER_LICENSE");
    }

    // ── Chi nhánh KHÔNG nhân hạn mức ─────────────────────────────────────────

    @Test
    void creditsAreFlatPerRootRegardlessOfBranchCount() {
        // Cấp phẳng theo root (§4.1): resolver chỉ nhận root, không hề biết số chi nhánh.
        // Ca này khoá lại quyết định đó — thêm hệ số nhân theo partner là test đỏ.
        seedLimit("PROFESSIONAL", 1000);
        assertThat(resolver.monthlyCreditsFor(root(1, "Professional"), TODAY)).isEqualTo(1000);
        assertThat(resolver.monthlyCreditsFor(root(2, "Professional"), TODAY)).isEqualTo(1000);
    }

    // ── Add-on CỘNG THÊM, không thay thế ─────────────────────────────────────

    @Test
    void addonAddsOnTopOfTheBundledAllowance() {
        seedLimit("PROFESSIONAL", 1000);
        when(addons.findByRootPartnerId(7)).thenReturn(Optional.of(
                AiAddonSubscription.builder()
                        .rootPartnerId(7).source(AiAddonSubscription.Source.ADDON_TIER)
                        .tier("AI_GROWTH").monthlyCredits(5000)
                        .status(AiAddonSubscription.Status.ACTIVE).build()));

        // Professional + AI Growth = 1.000 + 5.000 (§4.2). Nếu THAY THẾ thì người mua
        // bậc rẻ nhất (2.000) sẽ TỤT so với lúc chưa mua gì — vô lý với khách.
        assertThat(resolver.monthlyCreditsFor(root(7, "Professional"), TODAY)).isEqualTo(6000);
    }

    @Test
    void contractOverrideAddsForHyperTenants() {
        seedLimit("HYPER_LICENSING", 20_000);
        when(addons.findByRootPartnerId(9)).thenReturn(Optional.of(
                AiAddonSubscription.builder()
                        .rootPartnerId(9).source(AiAddonSubscription.Source.CONTRACT)
                        .monthlyCredits(30_000)
                        .status(AiAddonSubscription.Status.ACTIVE).build()));
        assertThat(resolver.monthlyCreditsFor(root(9, "Hyper License"), TODAY)).isEqualTo(50_000);
    }

    // ── Hạn add-on tính theo THỜI ĐIỂM, không chờ job nền ────────────────────

    @Test
    void expiredAddonStopsCounting() {
        seedLimit("PROFESSIONAL", 1000);
        when(addons.findByRootPartnerId(7)).thenReturn(Optional.of(
                AiAddonSubscription.builder()
                        .rootPartnerId(7).source(AiAddonSubscription.Source.ADDON_TIER)
                        .tier("AI_GROWTH").monthlyCredits(5000)
                        .status(AiAddonSubscription.Status.ACTIVE)
                        .currentPeriodEnd(TODAY.minusDays(1)).build()));

        // Status vẫn ACTIVE — nếu chỉ lọc theo cột status thì khách hết hạn vẫn tiêu
        // được credit cho tới khi job nền chạy. Hạn phải tính theo ngày.
        assertThat(resolver.monthlyCreditsFor(root(7, "Professional"), TODAY)).isEqualTo(1000);
    }

    @Test
    void addonIsStillValidOnItsLastDay() {
        seedLimit("PROFESSIONAL", 1000);
        when(addons.findByRootPartnerId(7)).thenReturn(Optional.of(
                AiAddonSubscription.builder()
                        .rootPartnerId(7).source(AiAddonSubscription.Source.ADDON_TIER)
                        .tier("AI_STARTER").monthlyCredits(2000)
                        .status(AiAddonSubscription.Status.ACTIVE)
                        .currentPeriodEnd(TODAY).build()));
        // Biên: hết hạn NGÀY hôm nay nghĩa là hôm nay vẫn dùng được.
        assertThat(resolver.monthlyCreditsFor(root(7, "Professional"), TODAY)).isEqualTo(3000);
    }

    @Test
    void cancelledAddonStopsCountingEvenBeforeItsPeriodEnds() {
        seedLimit("PROFESSIONAL", 1000);
        when(addons.findByRootPartnerId(7)).thenReturn(Optional.of(
                AiAddonSubscription.builder()
                        .rootPartnerId(7).source(AiAddonSubscription.Source.ADDON_TIER)
                        .tier("AI_SCALE").monthlyCredits(20_000)
                        .status(AiAddonSubscription.Status.CANCELLED)
                        .currentPeriodEnd(TODAY.plusMonths(1)).build()));
        assertThat(resolver.monthlyCreditsFor(root(7, "Professional"), TODAY)).isEqualTo(1000);
    }

    // ── FAIL-CLOSED (ngược PlanQuotaValidator ngay bên cạnh) ─────────────────

    @Test
    void missingPlanLimitsGivesZeroCreditsNotUnlimited() {
        when(planLimits.findByPlanCode(anyString())).thenReturn(Optional.empty());
        // PlanQuotaValidator fail-OPEN khi thiếu config vì mất tính năng thì khách kêu
        // ngay. Credit thì ngược: fail-open = phát AI miễn phí vô hạn, im lặng, không
        // ai phát hiện cho tới lúc đối soát doanh thu.
        assertThat(resolver.monthlyCreditsFor(root(1, "Professional"), TODAY)).isZero();
        assertThat(resolver.aiEnabledFor(root(1, "Professional"))).isFalse();
    }

    @Test
    void nullColumnIsTreatedAsZero() {
        when(planLimits.findByPlanCode("PROFESSIONAL"))
                .thenReturn(Optional.of(PlanLimit.builder().aiMonthlyCredits(null).build()));
        assertThat(resolver.monthlyCreditsFor(root(1, "Professional"), TODAY)).isZero();
    }

    @Test
    void unknownPlanNameFallsBackToTrialAndStillResolves() {
        // fromDisplayName fallback TRIAL — phải ra hạn mức Trial, không phải 0 hay crash.
        seedLimit("TRIAL", 200);
        assertThat(resolver.monthlyCreditsFor(root(1, "Gói lạ hoắc"), TODAY)).isEqualTo(200);
    }

    // ── Unlimited sentinel ───────────────────────────────────────────────────

    @Test
    void unlimitedShortCircuitsAndNeverQueriesAddons() {
        seedLimit("PROFESSIONAL", AiCreditEntitlementResolver.UNLIMITED);
        assertThat(resolver.monthlyCreditsFor(root(1, "Professional"), TODAY))
                .isEqualTo(AiCreditEntitlementResolver.UNLIMITED);
        // Cộng add-on vào -1 sẽ ra một con số hữu hạn vô nghĩa (vd -1 + 5000 = 4999).
        verify(addons, never()).findByRootPartnerId(anyInt());
    }

    // ── aiEnabled suy ra từ hạn mức ──────────────────────────────────────────

    @Test
    void zeroCreditsMeansAiIsOff() {
        seedLimit("TRIAL", 0);
        assertThat(resolver.aiEnabledFor(root(1, "Trial"))).isFalse();
    }

    @Test
    void positiveCreditsMeansAiIsOn() {
        seedLimit("PROFESSIONAL", 1);
        assertThat(resolver.aiEnabledFor(root(1, "Professional"))).isTrue();
    }
}
