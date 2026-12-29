package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.AttachPlanToClassRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPlanRequests.SaveTuitionPlanRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPlanRepository;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.impl.PayOsGateway;
import com.moovpark.moovparkbackend.services.payment.impl.StripeTuitionGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: versioning close-old-create-new, guard currency VND khi center
 * đã kết nối cổng online, và ownership check class/plan cùng 1 partner lúc
 * gắn vào lớp — xem docs/TUITION_PLAN.md Pha 1.
 */
class TuitionPlanServiceImplTest {

    private TuitionPlanRepository tuitionPlanRepository;
    private ClassTuitionPlanRepository classTuitionPlanRepository;
    private ClassRepository classRepository;
    private PartnerPaymentProviderRepository paymentProviderRepository;
    private PartnerRepository partnerRepository;
    private TuitionPaymentGatewayResolver gatewayResolver;

    private TuitionPlanServiceImpl service;

    private static final Integer PARTNER_ID = 10;

    @BeforeEach
    void setUp() {
        tuitionPlanRepository = mock(TuitionPlanRepository.class);
        classTuitionPlanRepository = mock(ClassTuitionPlanRepository.class);
        classRepository = mock(ClassRepository.class);
        paymentProviderRepository = mock(PartnerPaymentProviderRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        gatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        // Gateway thật (không mock): supportsCurrency là logic thuần, mock nó đi thì
        // test chỉ còn kiểm tra chính cái mock chứ không kiểm tra luật thật của vendor.
        when(gatewayResolver.gatewayFor(TuitionPaymentProvider.PAYOS)).thenReturn(new PayOsGateway());
        when(gatewayResolver.gatewayFor(TuitionPaymentProvider.STRIPE)).thenReturn(new StripeTuitionGateway());

        service = new TuitionPlanServiceImpl(
                tuitionPlanRepository, classTuitionPlanRepository, classRepository,
                paymentProviderRepository, partnerRepository, gatewayResolver,
                mock(com.moovpark.moovparkbackend.services.RevalidationService.class));

        when(tuitionPlanRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentProviderRepository.findByPartnerId(any())).thenReturn(Optional.empty());
        when(partnerRepository.findById(any())).thenReturn(Optional.empty());
    }

    private SaveTuitionPlanRequest oneTimeRequest(Integer id, String currency) {
        return new SaveTuitionPlanRequest(id, "Gói cơ bản", TuitionChargeType.ONE_TIME,
                null, BigDecimal.valueOf(2_400_000), null, currency, 7);
    }

    // ── save: create ─────────────────────────────────────────────────

    @Test
    void save_create_setsPartnerIdAndEffectiveFromNoEffectiveTo() {
        var result = service.save(oneTimeRequest(null, "VND"), PARTNER_ID);

        assertThat(result.partnerId()).isEqualTo(PARTNER_ID);
        assertThat(result.active()).isTrue();
        assertThat(result.effectiveTo()).isNull();
        verify(tuitionPlanRepository, times(1)).save(any());
    }

    @Test
    void save_create_perSession_requiresPricePerSessionPositive() {
        var req = new SaveTuitionPlanRequest(null, "Gói buổi", TuitionChargeType.PER_SESSION,
                10, null, BigDecimal.ZERO, "VND", null);

        assertThatThrownBy(() -> service.save(req, PARTNER_ID))
                .isInstanceOf(BusinessException.class);
        verify(tuitionPlanRepository, never()).save(any());
    }

    // ── save: update = close old + create new ──────────────────────────

    @Test
    void save_update_closesOldPlanAndCreatesNewVersion() {
        TuitionPlan old = TuitionPlan.builder().id(1).partnerId(PARTNER_ID)
                .name("Cũ").chargeType(TuitionChargeType.ONE_TIME)
                .price(BigDecimal.valueOf(2_000_000)).currencyCode("VND").build();
        when(tuitionPlanRepository.findByIdAndEffectiveToIsNull(1)).thenReturn(Optional.of(old));

        service.save(oneTimeRequest(1, "VND"), PARTNER_ID);

        assertThat(old.getEffectiveTo()).isNotNull(); // old closed

        var captor = org.mockito.ArgumentCaptor.forClass(TuitionPlan.class);
        verify(tuitionPlanRepository, times(2)).save(captor.capture()); // 1 close old + 1 create new
        assertThat(captor.getAllValues().get(0)).isSameAs(old); // first save = mutate old in place
        assertThat(captor.getAllValues().get(1)).isNotSameAs(old); // second save = brand new row
    }

    @Test
    void save_update_wrongPartner_throws() {
        TuitionPlan old = TuitionPlan.builder().id(1).partnerId(999)
                .name("Cũ").chargeType(TuitionChargeType.ONE_TIME)
                .price(BigDecimal.valueOf(2_000_000)).currencyCode("VND").build();
        when(tuitionPlanRepository.findByIdAndEffectiveToIsNull(1)).thenReturn(Optional.of(old));

        assertThatThrownBy(() -> service.save(oneTimeRequest(1, "VND"), PARTNER_ID))
                .isInstanceOf(BusinessException.class);
    }

    // ── save: guard currency VND khi đã kết nối cổng online ────────────

    @Test
    void save_nonVndCurrency_blockedWhenGatewayConnected() {
        when(paymentProviderRepository.findByPartnerId(PARTNER_ID))
                .thenReturn(Optional.of(PartnerPaymentProvider.builder().partnerId(PARTNER_ID).provider(TuitionPaymentProvider.PAYOS).build()));

        assertThatThrownBy(() -> service.save(oneTimeRequest(null, "SGD"), PARTNER_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SGD");
        verify(tuitionPlanRepository, never()).save(any());
    }

    @Test
    void save_nonVndCurrency_allowedWhenNoGatewayConnected() {
        var result = service.save(oneTimeRequest(null, "SGD"), PARTNER_ID);
        assertThat(result.currencyCode()).isEqualTo("SGD");
    }

    @Test
    void save_nonVndCurrency_blockedViaParentGatewayFallback() {
        // Zone chưa có config riêng nhưng root (parentId) đã kết nối — mirror
        // TuitionPaymentGatewayResolver.resolveFor fallback.
        when(paymentProviderRepository.findByPartnerId(PARTNER_ID)).thenReturn(Optional.empty());
        when(partnerRepository.findById(PARTNER_ID))
                .thenReturn(Optional.of(Partner.builder().id(PARTNER_ID).parentId(1).build()));
        when(paymentProviderRepository.findByPartnerId(1))
                .thenReturn(Optional.of(PartnerPaymentProvider.builder().partnerId(1).provider(TuitionPaymentProvider.PAYOS).build()));

        assertThatThrownBy(() -> service.save(oneTimeRequest(null, "SGD"), PARTNER_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void save_nonVndCurrency_allowedWhenStripeConnected() {
        // Đúng lý do tồn tại của cả đợt này: center quốc tế nối Stripe thì gói SGD hợp lệ.
        when(paymentProviderRepository.findByPartnerId(PARTNER_ID))
                .thenReturn(Optional.of(PartnerPaymentProvider.builder()
                        .partnerId(PARTNER_ID).provider(TuitionPaymentProvider.STRIPE).build()));

        var result = service.save(oneTimeRequest(null, "SGD"), PARTNER_ID);
        assertThat(result.currencyCode()).isEqualTo("SGD");
    }

    // ── close ─────────────────────────────────────────────────────────

    @Test
    void close_setsEffectiveToOnActivePlan() {
        TuitionPlan plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID)
                .chargeType(TuitionChargeType.ONE_TIME).currencyCode("VND").build();
        when(tuitionPlanRepository.findByIdAndEffectiveToIsNull(5)).thenReturn(Optional.of(plan));

        service.close(5, PARTNER_ID);

        assertThat(plan.getEffectiveTo()).isNotNull();
        verify(tuitionPlanRepository).save(plan);
    }

    // ── attach/detach class ──────────────────────────────────────────

    @Test
    void attachToClass_planFromAnotherPartner_notFound() {
        // findOwnedClass/findOwnedPlan đều lọc theo partnerId của caller — 1
        // plan thuộc center khác vô hình với center này, kể cả biết đúng id.
        ClassEntity classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).build();
        TuitionPlan plan = TuitionPlan.builder().id(1).partnerId(999)
                .chargeType(TuitionChargeType.ONE_TIME).currencyCode("VND")
                .effectiveFrom(java.time.LocalDateTime.now()).build();
        when(classRepository.findByIdAndPartnerId(20, PARTNER_ID)).thenReturn(Optional.of(classEntity));
        when(tuitionPlanRepository.findById(1)).thenReturn(Optional.of(plan));

        assertThatThrownBy(() -> service.attachToClass(20, 1, null, PARTNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(classTuitionPlanRepository, never()).save(any());
    }

    @Test
    void attachToClass_classNotOwned_throwsNotFound() {
        when(classRepository.findByIdAndPartnerId(20, PARTNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.attachToClass(20, 1, null, PARTNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void attachToClass_success_savesLinkWithOverride() {
        ClassEntity classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).build();
        TuitionPlan plan = TuitionPlan.builder().id(1).partnerId(PARTNER_ID)
                .chargeType(TuitionChargeType.ONE_TIME).currencyCode("VND")
                .effectiveFrom(java.time.LocalDateTime.now()).build();
        when(classRepository.findByIdAndPartnerId(20, PARTNER_ID)).thenReturn(Optional.of(classEntity));
        when(tuitionPlanRepository.findById(1)).thenReturn(Optional.of(plan));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 1)).thenReturn(Optional.empty());

        service.attachToClass(20, 1, new AttachPlanToClassRequest(BigDecimal.valueOf(1_800_000)), PARTNER_ID);

        var captor = org.mockito.ArgumentCaptor.forClass(ClassTuitionPlan.class);
        verify(classTuitionPlanRepository).save(captor.capture());
        assertThat(captor.getValue().getPriceOverride()).isEqualByComparingTo("1800000");
    }

    @Test
    void listForClass_resolvedAmount_prefersOverrideOverPlanPrice() {
        ClassEntity classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).numberOfSessions(8).build();
        TuitionPlan plan = TuitionPlan.builder().id(1).partnerId(PARTNER_ID).name("Gói")
                .chargeType(TuitionChargeType.PER_SESSION).pricePerSession(BigDecimal.valueOf(300_000))
                .currencyCode("VND").build();
        ClassTuitionPlan link = ClassTuitionPlan.builder().classId(20).tuitionPlanId(1)
                .priceOverride(BigDecimal.valueOf(2_000_000)).tuitionPlan(plan).build();
        when(classRepository.findByIdAndPartnerId(20, PARTNER_ID)).thenReturn(Optional.of(classEntity));
        when(classTuitionPlanRepository.findActiveByClassId(20)).thenReturn(List.of(link));

        var result = service.listForClass(20, PARTNER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).resolvedAmount()).isEqualByComparingTo("2000000");
    }

    @Test
    void listForClass_resolvedAmount_fallsBackToPlanPricePerSessionTimesClassSessions() {
        ClassEntity classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).numberOfSessions(8).build();
        TuitionPlan plan = TuitionPlan.builder().id(1).partnerId(PARTNER_ID).name("Gói")
                .chargeType(TuitionChargeType.PER_SESSION).pricePerSession(BigDecimal.valueOf(300_000))
                .currencyCode("VND").build();
        ClassTuitionPlan link = ClassTuitionPlan.builder().classId(20).tuitionPlanId(1)
                .tuitionPlan(plan).build(); // no override
        when(classRepository.findByIdAndPartnerId(20, PARTNER_ID)).thenReturn(Optional.of(classEntity));
        when(classTuitionPlanRepository.findActiveByClassId(20)).thenReturn(List.of(link));

        var result = service.listForClass(20, PARTNER_ID);

        assertThat(result.get(0).resolvedAmount()).isEqualByComparingTo("2400000"); // 300k * 8
    }

    /** TC-E-01: a second active plan with the same name cannot be told apart at the counter. */
    @Test
    void save_create_duplicateActiveName_rejected() {
        when(tuitionPlanRepository.findByPartnerIdAndEffectiveToIsNullOrderByCreatedAtDesc(PARTNER_ID))
                .thenReturn(java.util.List.of(TuitionPlan.builder().id(3).partnerId(PARTNER_ID).name("Gói cơ bản").build()));

        assertThatThrownBy(() -> service.save(new SaveTuitionPlanRequest(null, "  gói CƠ bản ",
                TuitionChargeType.ONE_TIME, null, BigDecimal.valueOf(1), null, "VND", 7), PARTNER_ID))
                .isInstanceOf(BusinessException.class);
        verify(tuitionPlanRepository, never()).save(any());
    }

    /** Duplicates that already exist stay editable; only taking another plan's name is refused. */
    @Test
    void save_update_keepingItsOwnNameAllowed_takingAnothersRejected() {
        TuitionPlan old = TuitionPlan.builder().id(1).partnerId(PARTNER_ID).name("Gói cơ bản")
                .chargeType(TuitionChargeType.ONE_TIME).price(BigDecimal.TEN).currencyCode("VND").build();
        TuitionPlan twin = TuitionPlan.builder().id(2).partnerId(PARTNER_ID).name("Gói cơ bản").build();
        TuitionPlan other = TuitionPlan.builder().id(3).partnerId(PARTNER_ID).name("Gói hè").build();
        when(tuitionPlanRepository.findByIdAndEffectiveToIsNull(1)).thenReturn(Optional.of(old));
        when(tuitionPlanRepository.findByPartnerIdAndEffectiveToIsNullOrderByCreatedAtDesc(PARTNER_ID))
                .thenReturn(java.util.List.of(old, twin, other));

        assertThatThrownBy(() -> service.save(new SaveTuitionPlanRequest(1, "Gói hè", TuitionChargeType.ONE_TIME,
                null, BigDecimal.TEN, null, "VND", 7), PARTNER_ID)).isInstanceOf(BusinessException.class);
        verify(tuitionPlanRepository, never()).save(any());

        assertThat(service.save(oneTimeRequest(1, "VND"), PARTNER_ID).name()).isEqualTo("Gói cơ bản");
    }

    /** TC-E-01: "XYZ" is not an ISO 4217 currency. */
    @Test
    void save_unknownCurrency_rejected() {
        assertThatThrownBy(() -> service.save(oneTimeRequest(null, "XYZ"), PARTNER_ID))
                .isInstanceOf(BusinessException.class);
        verify(tuitionPlanRepository, never()).save(any());
    }
}
