package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PlanLimit;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * {@code isFeatureAllowed} phải trả lời đúng như {@code assertFeatureAllowed}, chỉ khác là
 * không ném lỗi — luồng tự động (cấp thẻ kèm học phí) dựa vào nó để BỎ QUA thay vì huỷ giao dịch.
 */
class PlanQuotaValidatorFeatureTest {

    private PartnerRepository partnerRepository;
    private PlanLimitRepository planLimitRepository;
    private PlanQuotaValidator validator;

    @BeforeEach
    void setUp() {
        partnerRepository = mock(PartnerRepository.class);
        planLimitRepository = mock(PlanLimitRepository.class);
        validator = new PlanQuotaValidator(
                partnerRepository,
                planLimitRepository,
                mock(StudentRepository.class),
                mock(TeacherRepository.class),
                mock(StaffRepository.class),
                mock(ClassRepository.class),
                mock(AcademicProgramRepository.class),
                mock(MessageRepository.class),
                mock(AttachmentRepository.class),
                mock(TenantStorageObjectRepository.class),
                mock(JobPostRepository.class));
    }

    @Test
    void trialWithoutMoovpassIsReportedAsNotAllowedWithoutThrowing() {
        givenRootOnPlan("Trial", "TRIAL", PlanLimit.builder().allowMoovpass(false).build());

        assertThat(validator.isFeatureAllowed(PlanFeature.MOOVPASS, 42)).isFalse();
        assertThatThrownBy(() -> validator.assertFeatureAllowed(PlanFeature.MOOVPASS, 42))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void professionalWithMoovpassIsAllowed() {
        givenRootOnPlan("Professional", "PROFESSIONAL", PlanLimit.builder().allowMoovpass(true).build());

        assertThat(validator.isFeatureAllowed(PlanFeature.MOOVPASS, 42)).isTrue();
    }

    @Test
    void missingPlanLimitRowFailsOpen() {
        givenRootOnPlan("Trial", "TRIAL", null);

        assertThat(validator.isFeatureAllowed(PlanFeature.MOOVPASS, 42)).isTrue();
    }

    @Test
    void branchReadsItsRootPlan() {
        givenRootOnPlan("Trial", "TRIAL", PlanLimit.builder().allowMoovpass(false).build());
        when(partnerRepository.findById(43)).thenReturn(Optional.of(Partner.builder().id(43).parentId(42).build()));

        assertThat(validator.isFeatureAllowed(PlanFeature.MOOVPASS, 43)).isFalse();
    }

    private void givenRootOnPlan(String planName, String planCode, PlanLimit limit) {
        when(partnerRepository.findById(42)).thenReturn(Optional.of(Partner.builder().id(42).planName(planName).build()));
        when(planLimitRepository.findByPlanCode(planCode)).thenReturn(Optional.ofNullable(limit));
    }
}
