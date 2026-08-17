package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPaymentProviderResponses.ProviderStatus;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Trong tam: apiKey/checksumKey KHONG BAO GIO nam trong ProviderStatus tra ve
 * FE (structurally — record khong co field do, xem
 * TuitionPaymentProviderResponses.ProviderStatus). Test tap trung vao wiring:
 * save ma hoa dung field, khong ghi de clientId thanh gia tri ma hoa nham,
 * webhookUrl dung dung partnerId server da resolve (KHONG de FE tu doan).
 */
class TuitionPaymentProviderServiceImplTest {

    private static final String BASE_URL = "https://api.moovpark.com";

    private PartnerPaymentProviderRepository repository;
    private PartnerRepository partnerRepository;
    private TokenCipher cipher;
    private TuitionPaymentProviderServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(PartnerPaymentProviderRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        cipher = mock(TokenCipher.class);
        service = new TuitionPaymentProviderServiceImpl(repository, partnerRepository, cipher, new ObjectMapper());
        ReflectionTestUtils.setField(service, "backendPublicBaseUrl", BASE_URL);
    }

    @Test
    void savePayOs_encryptsOnlyApiKeyAndChecksumKey_keepsClientIdPlaintext() {
        when(repository.findByPartnerId(7)).thenReturn(Optional.empty());
        when(cipher.encrypt(anyString())).thenReturn("CIPHERTEXT");

        service.savePayOs(7, new SavePayOsRequest("client-xyz", "api-key-1", "checksum-1"));

        ArgumentCaptor<PartnerPaymentProvider> captor = ArgumentCaptor.forClass(PartnerPaymentProvider.class);
        verify(repository).save(captor.capture());
        PartnerPaymentProvider saved = captor.getValue();

        assertThat(saved.getPartnerId()).isEqualTo(7);
        assertThat(saved.getProvider()).isEqualTo(TuitionPaymentProvider.PAYOS);
        assertThat(saved.getClientId()).isEqualTo("client-xyz"); // KHONG ma hoa
        assertThat(saved.getCredentialsEnc()).isEqualTo("CIPHERTEXT");
        assertThat(saved.getStatus()).isEqualTo("ACTIVE");

        // JSON dua vao encrypt() phai chua apiKey/checksumKey, KHONG chua clientId
        // (client_id da tach cot rieng — xem migration V20260816_02).
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(cipher).encrypt(jsonCaptor.capture());
        assertThat(jsonCaptor.getValue()).contains("api-key-1", "checksum-1").doesNotContain("client-xyz");
    }

    @Test
    void savePayOs_updatesExistingRow_insteadOfInsertingDuplicate() {
        PartnerPaymentProvider existing = new PartnerPaymentProvider();
        existing.setPartnerId(7);
        when(repository.findByPartnerId(7)).thenReturn(Optional.of(existing));
        when(cipher.encrypt(anyString())).thenReturn("NEW_CIPHERTEXT");

        service.savePayOs(7, new SavePayOsRequest("client-new", "k", "s"));

        ArgumentCaptor<PartnerPaymentProvider> captor = ArgumentCaptor.forClass(PartnerPaymentProvider.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(existing); // cung 1 row, khong tao moi
        assertThat(captor.getValue().getClientId()).isEqualTo("client-new");
    }

    @Test
    void getStatus_returnsClientIdButNeverTouchesEncryptedFields() {
        PartnerPaymentProvider p = new PartnerPaymentProvider();
        p.setProvider(TuitionPaymentProvider.PAYOS);
        p.setClientId("client-abc");
        p.setCredentialsEnc("SOME_CIPHERTEXT");
        when(repository.findByPartnerId(7)).thenReturn(Optional.of(p));

        ProviderStatus status = service.getStatus(7);

        assertThat(status.configured()).isTrue();
        assertThat(status.provider()).isEqualTo("PAYOS");
        assertThat(status.clientId()).isEqualTo("client-abc");
        verifyNoInteractions(cipher); // khong can giai ma gi de tra status
    }

    @Test
    void getStatus_notConfigured_whenNoRow() {
        when(repository.findByPartnerId(7)).thenReturn(Optional.empty());

        ProviderStatus status = service.getStatus(7);

        assertThat(status.configured()).isFalse();
        assertThat(status.provider()).isNull();
        assertThat(status.clientId()).isNull();
        // webhookUrl van co gia tri du CHUA configured — center can biet URL nay
        // de dan vao dashboard PayOS TRUOC khi luu credential.
        assertThat(status.webhookUrl()).isEqualTo(BASE_URL + "/api/partner/tuition-payment-provider/webhook/payos/7");
    }

    @Test
    void getStatus_webhookUrl_usesThisPartnerIdOnly_regardlessOfConfiguredState() {
        PartnerPaymentProvider p = new PartnerPaymentProvider();
        p.setProvider(TuitionPaymentProvider.PAYOS);
        p.setClientId("client-abc");
        when(repository.findByPartnerId(99)).thenReturn(Optional.of(p));

        ProviderStatus status = service.getStatus(99);

        assertThat(status.webhookUrl()).isEqualTo(BASE_URL + "/api/partner/tuition-payment-provider/webhook/payos/99");
    }

    @Test
    void delete_removesRowByPartnerId() {
        service.delete(7);

        verify(repository).deleteByPartnerId(7);
    }

    /**
     * Chi nhanh chua tu ket noi nhung root da co: resolver fallback zone→root
     * nen tien VAN thu online duoc — chi la ve tai khoan ROOT. Bao "chua cau
     * hinh" o day la noi SAI ve thu dang that su xay ra voi tien cua ho.
     */
    @Test
    void getStatus_zoneWithoutOwnConfig_reportsInheritedFromRoot() {
        int zoneId = 100;
        int rootId = 7;
        Partner zone = new Partner();
        zone.setId(zoneId);
        zone.setParentId(rootId);
        when(repository.findByPartnerId(zoneId)).thenReturn(Optional.empty());
        when(partnerRepository.findById(zoneId)).thenReturn(Optional.of(zone));

        PartnerPaymentProvider rootCfg = new PartnerPaymentProvider();
        rootCfg.setProvider(TuitionPaymentProvider.PAYOS);
        rootCfg.setClientId("root-client");
        when(repository.findByPartnerId(rootId)).thenReturn(Optional.of(rootCfg));

        ProviderStatus status = service.getStatus(zoneId);

        assertThat(status.inheritedFromRoot()).isTrue();
        assertThat(status.configured()).isFalse(); // chua TU ket noi
        assertThat(status.provider()).isEqualTo("PAYOS");
        // KHONG lo clientId cua root cho chi nhanh — day la credential cua cap tren.
        assertThat(status.clientId()).isNull();
    }

    @Test
    void getStatus_zoneWithOwnConfig_isNotMarkedInherited() {
        int zoneId = 100;
        PartnerPaymentProvider own = new PartnerPaymentProvider();
        own.setProvider(TuitionPaymentProvider.PAYOS);
        own.setClientId("zone-client");
        when(repository.findByPartnerId(zoneId)).thenReturn(Optional.of(own));

        ProviderStatus status = service.getStatus(zoneId);

        assertThat(status.configured()).isTrue();
        assertThat(status.inheritedFromRoot()).isFalse();
        assertThat(status.clientId()).isEqualTo("zone-client");
        verifyNoInteractions(partnerRepository); // co config rieng thi khong can hoi cap tren
    }
}
