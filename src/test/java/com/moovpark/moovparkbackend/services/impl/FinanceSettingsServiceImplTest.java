package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** COLLECTION_HUB_PLAN đợt B — role nào được bấm "đã nhận tiền" theo cấu hình root. */
class FinanceSettingsServiceImplTest {

    private static final int ROOT = 1;
    private static final int ZONE = 2;

    private PartnerRepository partnerRepository;
    private CallerContextService callerContextService;
    private FinanceSettingsServiceImpl service;
    private Partner root;
    private final User user = new User();

    @BeforeEach
    void setUp() {
        partnerRepository = mock(PartnerRepository.class);
        callerContextService = mock(CallerContextService.class);
        service = new FinanceSettingsServiceImpl(partnerRepository, callerContextService);

        root = Partner.builder().id(ROOT).type(PartnerType.CENTER).build();
        Partner zone = Partner.builder().id(ZONE).type(PartnerType.PARTNER).parentId(ROOT).build();
        when(partnerRepository.findById(ROOT)).thenReturn(Optional.of(root));
        when(partnerRepository.findById(ZONE)).thenReturn(Optional.of(zone));
        when(partnerRepository.save(root)).thenReturn(root);
    }

    private void caller(int partnerId, StaffRole role, boolean owner) {
        when(callerContextService.resolve(user)).thenReturn(
                new CallerContext(partnerId, ROOT, partnerId == ROOT, owner ? null : 7, role, owner, "P", "R"));
    }

    @Test
    void defaults_whenNotConfigured_receptionOnly() {
        // ROLE-AUDIT P1-12 (Đợt E MỤC 4, 23/09/2026): mặc định KHÔNG còn gồm ACCOUNTANT —
        // kế toán chỉ nên đối chiếu sổ (soát), không tự xác nhận đã nhận tiền (tách vai
        // trò/SoD: người ghi sổ không nên cũng là người xác nhận khoản thu). Root nào
        // thật sự cần kế toán xác nhận vẫn tự bật lại qua chính API này (self-service,
        // không cần thay đổi backend nào khác) — xem docs/security/ROLE-FIX-LOG.md.
        assertThat(service.getForTree(ZONE).effectiveConfirmRoles())
                .containsExactly(StaffRole.RECEPTION);
    }

    @Test
    void zoneReadsRootSettings() {
        root.setFinanceSettings(new FinanceSettings(List.of(StaffRole.ACCOUNTANT), null, null));
        assertThat(service.getForTree(ZONE).effectiveConfirmRoles()).containsExactly(StaffRole.ACCOUNTANT);
    }

    @Test
    void ownersAlwaysCanConfirm_evenWithEmptyRoles() {
        root.setFinanceSettings(new FinanceSettings(List.of(), null, null));
        caller(ZONE, null, true);
        assertThat(service.canConfirmPayments(user)).isTrue();
    }

    @Test
    void staffRole_followsConfig() {
        root.setFinanceSettings(new FinanceSettings(List.of(StaffRole.ACCOUNTANT), null, null));
        caller(ROOT, StaffRole.RECEPTION, false);
        assertThat(service.canConfirmPayments(user)).isFalse();
        assertThatThrownBy(() -> service.assertCanConfirmPayments(user)).isInstanceOf(ForbiddenException.class);

        caller(ROOT, StaffRole.ACCOUNTANT, false);
        assertThat(service.canConfirmPayments(user)).isTrue();
    }

    @Test
    void sales_neverConfirms_evenIfSomehowConfigured() {
        // Tách vai: SALES chốt deal, không được tự ghi nhận tiền — cứng, không phụ thuộc config.
        root.setFinanceSettings(new FinanceSettings(List.of(StaffRole.RECEPTION, StaffRole.ACCOUNTANT), null, null));
        caller(ROOT, StaffRole.SALES, false);
        assertThat(service.canConfirmPayments(user)).isFalse();
    }

    @Test
    void update_rejectsNonConfigurableRole_andZone() {
        assertThatThrownBy(() -> service.updateConfirmRoles(ROOT, List.of(StaffRole.SALES)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.updateConfirmRoles(ZONE, List.of(StaffRole.RECEPTION)))
                .isInstanceOf(ForbiddenException.class);

        var saved = service.updateConfirmRoles(ROOT, List.of(StaffRole.ACCOUNTANT, StaffRole.ACCOUNTANT));
        assertThat(saved.confirmRoles()).containsExactly(StaffRole.ACCOUNTANT);
        assertThat(root.getFinanceSettings().confirmRoles()).containsExactly(StaffRole.ACCOUNTANT);
    }
}
