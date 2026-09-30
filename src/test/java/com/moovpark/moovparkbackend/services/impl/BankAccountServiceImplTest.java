package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Khoá luật L2 cho luồng STK tay: STK riêng của chi nhánh chỉ nhận tiền khi root CÒN
 * uỷ quyền {@code MANAGE_BANK_ACCOUNTS}. Gỡ quyền thì tiền đổi hướng ngay về STK root,
 * vì lúc đó chi nhánh đã không mở được màn STK — không ai thấy STK đang nhận tiền.
 */
class BankAccountServiceImplTest {

    private static final int ROOT_ID = 1;
    private static final int ZONE_ID = 2;
    private static final BankAccount ACTIVE = new BankAccount("123", "VCB", "Zone", null, true, "970436");
    private static final BankAccount ROOT_ACCOUNT = new BankAccount("999", "ACB", "Root", null, true, "970416");
    private static final BankAccount INACTIVE = new BankAccount("456", "VCB", "Zone", null, false, "970436");

    private PartnerRepository partnerRepository;
    private BankAccountServiceImpl service;

    @BeforeEach
    void setUp() {
        partnerRepository = mock(PartnerRepository.class);
        service = new BankAccountServiceImpl(partnerRepository, mock(FileService.class),
                mock(PlanQuotaValidator.class), new DelegationGuard(partnerRepository, new com.moovpark.moovparkbackend.services.OperatingUnitService(partnerRepository)));
        Partner root = Partner.builder().type(PartnerType.CENTER).bankAccounts(List.of(ROOT_ACCOUNT)).build();
        root.setId(ROOT_ID);
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root));
    }

    @Test
    void delegatedZoneWithActiveAccount_collectsIntoItsOwnAccount() {
        stubZone(List.of(ACTIVE), DelegatedCapability.MANAGE_BANK_ACCOUNTS);

        assertThat(service.resolvePaymentBankOwnerId(ZONE_ID)).isEqualTo(ZONE_ID);
    }

    @Test
    void revokedZoneWithActiveAccount_collectsIntoRootAccount() {
        stubZone(List.of(ACTIVE)); // root đã gỡ MANAGE_BANK_ACCOUNTS

        assertThat(service.resolvePaymentBankOwnerId(ZONE_ID)).isEqualTo(ROOT_ID);
        assertThat(service.listActiveForPayment(ZONE_ID))
                .singleElement()
                .satisfies(b -> assertThat(b.accountHolder()).isEqualTo("Root"));
    }

    @Test
    void delegatedZoneWithoutActiveAccount_fallsBackToRoot() {
        stubZone(List.of(INACTIVE), DelegatedCapability.MANAGE_BANK_ACCOUNTS);

        assertThat(service.resolvePaymentBankOwnerId(ZONE_ID)).isEqualTo(ROOT_ID);
    }

    @Test
    void manualCustodian_cashStaysAtTheCollectingCounter() {
        stubZone(List.of()); // không có STK riêng, không quyền — tiền mặt vẫn nằm ở quầy chi nhánh

        assertThat(service.resolveManualCustodianId(ZONE_ID, InvoicePaymentMethod.CASH)).isEqualTo(ZONE_ID);
    }

    @Test
    void manualCustodian_bankTransferFollowsTheAccountOwner() {
        stubZone(List.of(ACTIVE)); // có STK nhưng bị gỡ quyền → STK hiện trên form là của root

        assertThat(service.resolveManualCustodianId(ZONE_ID, InvoicePaymentMethod.BANK_TRANSFER)).isEqualTo(ROOT_ID);
    }

    @Test
    void root_alwaysCollectsIntoItsOwnAccount() {
        assertThat(service.resolvePaymentBankOwnerId(ROOT_ID)).isEqualTo(ROOT_ID);
    }

    private void stubZone(List<BankAccount> accounts, DelegatedCapability... caps) {
        Partner zone = Partner.builder().type(PartnerType.PARTNER).parentId(ROOT_ID)
                .bankAccounts(accounts).delegatedCapabilities(List.of(caps)).build();
        zone.setId(ZONE_ID);
        when(partnerRepository.findById(ZONE_ID)).thenReturn(Optional.of(zone));
    }
}
