package com.moovpark.moovparkbackend.services.quota;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.AiCreditResponses.CreditBalance;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.repositories.AiAddonSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.AiCreditTopUpGrantRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlanLimitRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Ghép hạn mức (backend) với số đã tiêu (ai-service).
 *
 * Hai nửa nằm ở hai DB khác nhau và không nửa nào tự trả lời được "còn bao nhiêu".
 * Ca đáng giá nhất ở đây là ca ai-service CHẾT: trả 0 lặng lẽ sẽ vẽ ra thanh 0%,
 * trông hệt như "còn nguyên hạn mức" — nói dối đúng theo hướng nguy hiểm.
 */
class AiCreditBalanceServiceTest {

    private static final int ROOT = 41;
    private static final ObjectMapper JSON = new ObjectMapper();

    private PartnerRepository partners;
    private PlanLimitRepository planLimits;
    private AiAddonSubscriptionRepository addons;
    private AiCreditTopUpGrantRepository topups;
    private AiServiceClient ai;
    private AiCreditBalanceService service;

    @BeforeEach
    void setUp() {
        partners = mock(PartnerRepository.class);
        planLimits = mock(PlanLimitRepository.class);
        addons = mock(AiAddonSubscriptionRepository.class);
        topups = mock(AiCreditTopUpGrantRepository.class);
        ai = mock(AiServiceClient.class);

        when(partners.findById(ROOT))
                .thenReturn(Optional.of(Partner.builder().id(ROOT).planName("Professional").build()));
        when(addons.findByRootPartnerId(anyInt())).thenReturn(Optional.empty());
        when(topups.availableCredits(anyInt(), any())).thenReturn(0L);
        when(planLimits.findByPlanCode("PROFESSIONAL"))
                .thenReturn(Optional.of(PlanLimit.builder().aiMonthlyCredits(1000).build()));

        service = new AiCreditBalanceService(partners, new AiCreditEntitlementResolver(planLimits, addons), ai, topups);
    }

    private void aiReturns(String json) throws Exception {
        when(ai.credits(anyInt(), anyString())).thenReturn(JSON.readTree(json));
    }

    @Test
    void combinesGrantedFromPlanWithSpendFromAiService() throws Exception {
        aiReturns("""
                {"monthStart":"2026-09-01","spent":120,"held":8,"kbChunksUsed":300,
                 "byPurpose":[{"purpose":"chat","credits":100,"costUsd":0.02}],
                 "byPartner":[{"partnerId":99,"credits":80}]}""");

        CreditBalance b = service.forRoot(ROOT);

        assertThat(b.granted()).isEqualTo(1000);
        assertThat(b.spent()).isEqualTo(120);
        assertThat(b.held()).isEqualTo(8);
        // used phải gồm cả phần đang GIỮ, nếu không khách thấy dư hơn thực tế rồi bị chặn.
        assertThat(b.used()).isEqualTo(128);
        assertThat(b.remaining()).isEqualTo(872);
        assertThat(b.percentUsed()).isEqualTo(13);
        assertThat(b.stale()).isFalse();
        assertThat(b.byPurpose()).hasSize(1);
        assertThat(b.byPartner().get(0).partnerId()).isEqualTo(99);
    }

    @Test
    void trialBalanceQueriesUsageFromTrialStartInsteadOfCurrentMonth() throws Exception {
        when(partners.findById(ROOT)).thenReturn(Optional.of(Partner.builder()
                .id(ROOT).planName("Trial")
                .trialStartDate(LocalDateTime.of(2026, 6, 12, 8, 0))
                .build()));
        when(planLimits.findByPlanCode("TRIAL"))
                .thenReturn(Optional.of(PlanLimit.builder().aiMonthlyCredits(200).build()));
        aiReturns("{\"spent\":30,\"held\":0}");

        CreditBalance b = service.forRoot(ROOT);

        verify(ai).credits(ROOT, "2026-06-12");
        assertThat(b.granted()).isEqualTo(200);
        assertThat(b.remaining()).isEqualTo(170);
    }

    @Test
    void aiServiceDownReturnsZerosButFlagsStale() {
        when(ai.credits(anyInt(), anyString())).thenThrow(new RuntimeException("connect timeout"));

        CreditBalance b = service.forRoot(ROOT);

        // KHÔNG ném: mất một con số phụ không được làm sập cả màn quản trị AI.
        assertThat(b.granted()).isEqualTo(1000);
        assertThat(b.used()).isZero();
        // …nhưng phải nói rõ là chưa lấy được, nếu không thanh 0% trông như còn nguyên.
        assertThat(b.stale()).isTrue();
    }

    @Test
    void unlimitedHasNoRemainingOrPercent() {
        when(planLimits.findByPlanCode("PROFESSIONAL"))
                .thenReturn(Optional.of(PlanLimit.builder()
                        .aiMonthlyCredits(AiCreditEntitlementResolver.UNLIMITED).build()));
        when(ai.credits(anyInt(), anyString())).thenThrow(new RuntimeException("bỏ qua"));

        CreditBalance b = service.forRoot(ROOT);

        assertThat(b.unlimited()).isTrue();
        // null chứ không phải 0: "còn 0" và "không có trần" là hai thứ khác hẳn nhau,
        // và FE vẽ chúng khác nhau.
        assertThat(b.remaining()).isNull();
        assertThat(b.percentUsed()).isNull();
    }

    @Test
    void zeroGrantMeansAiOffAndNoPercent() throws Exception {
        when(planLimits.findByPlanCode("PROFESSIONAL"))
                .thenReturn(Optional.of(PlanLimit.builder().aiMonthlyCredits(0).build()));
        aiReturns("{\"spent\":0,\"held\":0}");

        CreditBalance b = service.forRoot(ROOT);

        assertThat(b.aiEnabled()).isFalse();
        // Chia cho 0 — và cũng không có gì để cảnh báo khi AI vốn đã tắt.
        assertThat(b.percentUsed()).isNull();
        assertThat(b.remaining()).isZero();
    }

    @Test
    void remainingNeverGoesNegative() throws Exception {
        // Overdraft/grace có thể đẩy used vượt granted; FE không vẽ được thanh âm.
        aiReturns("{\"spent\":1100,\"held\":40}");

        CreditBalance b = service.forRoot(ROOT);

        assertThat(b.used()).isEqualTo(1140);
        assertThat(b.remaining()).isZero();
        assertThat(b.percentUsed()).isEqualTo(100);
    }

    @Test
    void missingFieldsFromAiServiceDefaultToZeroNotCrash() throws Exception {
        // ai-service bản cũ chưa có kbChunksUsed / byPartner.
        aiReturns("{\"spent\":5}");

        CreditBalance b = service.forRoot(ROOT);

        assertThat(b.used()).isEqualTo(5);
        assertThat(b.kbChunksUsed()).isZero();
        assertThat(b.byPartner()).isEmpty();
        assertThat(b.stale()).isFalse();
    }

    @Test
    void unknownRootIsNotFound() {
        when(partners.findById(999)).thenReturn(Optional.empty());
        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> service.forRoot(999))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
        verify(ai, never()).credits(anyInt(), anyString());
    }
}
