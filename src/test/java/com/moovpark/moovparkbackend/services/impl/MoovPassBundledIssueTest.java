package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Cấp thẻ buổi học kèm học phí chạy CHUNG transaction với xác nhận học phí, nên gói không có
 * MoovPass (Trial) phải được bỏ qua — trước đây nó ném lỗi và huỷ luôn việc xác nhận học phí.
 */
@ExtendWith(MockitoExtension.class)
class MoovPassBundledIssueTest {

    @Mock MoovPassKeyRepository keyRepository;
    @Mock PlanQuotaValidator quotaValidator;
    @Mock QRCodeService qrCodeService;
    @Mock com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    @Mock com.moovpark.moovparkbackend.services.RenewalCarryService renewalCarryService;

    @InjectMocks MoovPassKeyServiceImpl keyService;

    private final RegistrationRequest registration = RegistrationRequest.builder()
            .id(5).partnerId(42).classId(7).studentId(9).parentId(11).build();

    @Test
    void planWithoutMoovpassSkipsIssuingInsteadOfThrowing() {
        when(keyRepository.existsByRegistrationRequestId(5)).thenReturn(false);
        when(quotaValidator.isFeatureAllowed(PlanFeature.MOOVPASS, 42)).thenReturn(false);

        List<Integer> issued = keyService.issueBundledForRegistration(registration, 4);

        assertThat(issued).isEmpty();
        verify(keyRepository, never()).save(any());
        verify(quotaValidator, never()).assertFeatureAllowed(any(), anyInt());
    }

    @Test
    void planWithMoovpassStillIssuesOnePass() {
        when(keyRepository.existsByRegistrationRequestId(5)).thenReturn(false);
        when(quotaValidator.isFeatureAllowed(PlanFeature.MOOVPASS, 42)).thenReturn(true);
        when(qrCodeService.generateQrCode(any())).thenReturn("qr");
        when(keyRepository.save(any(MoovPassKey.class))).thenAnswer(inv -> {
            MoovPassKey key = inv.getArgument(0);
            key.setId(77);
            return key;
        });

        List<Integer> issued = keyService.issueBundledForRegistration(registration, 4);

        assertThat(issued).containsExactly(77);
    }
}
