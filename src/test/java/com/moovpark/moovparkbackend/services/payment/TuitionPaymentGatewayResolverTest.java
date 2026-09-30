package com.moovpark.moovparkbackend.services.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.payment.impl.PayOsGateway;
import com.moovpark.moovparkbackend.utils.TokenCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Trong tam: resolveFor PHAI ghep dung client_id (plaintext, cot rieng —
 * xem migration V20260816_02) voi apiKey/checksumKey (giai ma tu
 * credentials_enc) thanh 1 map DUY NHAT cho gateway — sai buoc ghep nay la
 * PayOsGateway goi API voi credential thieu/sai ma khong ai biet cho toi luc
 * that su goi PayOS.
 */
class TuitionPaymentGatewayResolverTest {

    private PartnerPaymentProviderRepository repository;
    private PartnerRepository partnerRepository;
    private TokenCipher cipher;
    private PayOsGateway payOsGateway;
    private TuitionPaymentGatewayResolver resolver;

    @BeforeEach
    void setUp() {
        repository = mock(PartnerPaymentProviderRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        cipher = mock(TokenCipher.class);
        payOsGateway = new PayOsGateway();
        resolver = new TuitionPaymentGatewayResolver(
                List.of(payOsGateway), repository, partnerRepository, cipher, new ObjectMapper(),
                new DelegationGuard(partnerRepository, new com.moovpark.moovparkbackend.services.OperatingUnitService(partnerRepository)));
        stubRoot(42);
    }

    private void stubRoot(int id) {
        Partner root = Partner.builder().type(PartnerType.CENTER).build();
        root.setId(id);
        when(partnerRepository.findById(id)).thenReturn(Optional.of(root));
    }

    private void stubZone(int id, int parentId, DelegatedCapability... caps) {
        Partner zone = Partner.builder().type(PartnerType.PARTNER).parentId(parentId)
                .delegatedCapabilities(List.of(caps)).build();
        zone.setId(id);
        when(partnerRepository.findById(id)).thenReturn(Optional.of(zone));
    }

    private void stubDecrypt(String blob, String clientSecretJson) {
        when(cipher.decrypt(blob)).thenReturn(clientSecretJson);
    }

    private PartnerPaymentProvider payOsConfig() {
        PartnerPaymentProvider p = new PartnerPaymentProvider();
        p.setPartnerId(42);
        p.setProvider(TuitionPaymentProvider.PAYOS);
        p.setClientId("client-abc");
        p.setCredentialsEnc("ENCRYPTED_BLOB");
        p.setStatus("ACTIVE");
        return p;
    }

    @Test
    void resolveFor_mergesPlaintextClientId_withDecryptedApiAndChecksumKeys() {
        when(repository.findByPartnerId(42)).thenReturn(Optional.of(payOsConfig()));
        when(cipher.decrypt("ENCRYPTED_BLOB"))
                .thenReturn("{\"apiKey\":\"key-123\",\"checksumKey\":\"sum-456\"}");

        var resolved = resolver.resolveFor(42);

        assertThat(resolved.gateway()).isSameAs(payOsGateway);
        assertThat(resolved.credentials())
                .containsEntry(PayOsGateway.CredentialKeys.CLIENT_ID, "client-abc")
                .containsEntry(PayOsGateway.CredentialKeys.API_KEY, "key-123")
                .containsEntry(PayOsGateway.CredentialKeys.CHECKSUM_KEY, "sum-456");
    }

    @Test
    void resolveFor_throws_whenPartnerHasNoProviderConfigured() {
        stubRoot(99);
        when(repository.findByPartnerId(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolveFor(99))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", TuitionPaymentGateway.ERROR_GATEWAY_UNAVAILABLE);
        verifyNoInteractions(cipher);
    }

    @Test
    void resolveFor_throws_whenStatusNotActive() {
        PartnerPaymentProvider inactive = payOsConfig();
        inactive.setStatus("INACTIVE");
        when(repository.findByPartnerId(42)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> resolver.resolveFor(42))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", TuitionPaymentGateway.ERROR_GATEWAY_UNAVAILABLE);
        verifyNoInteractions(cipher);
    }

    /**
     * Zone chưa tự kết nối cổng → resolveFor bằng partnerId của zone PHẢI fallback
     * lên config của root (parentId), mirror BankAccountService.resolvePaymentBankOwnerId
     * cho luồng STK tay.
     */
    @Test
    void resolveFor_zoneWithNoOwnConfig_fallsBackToParentConfig() {
        int zoneId = 100;
        int rootId = 42;
        Partner zone = new Partner();
        zone.setId(zoneId);
        zone.setParentId(rootId);
        when(partnerRepository.findById(zoneId)).thenReturn(Optional.of(zone));
        when(repository.findByPartnerId(zoneId)).thenReturn(Optional.empty());
        when(repository.findByPartnerId(rootId)).thenReturn(Optional.of(payOsConfig()));
        when(cipher.decrypt("ENCRYPTED_BLOB"))
                .thenReturn("{\"apiKey\":\"key-123\",\"checksumKey\":\"sum-456\"}");

        var resolved = resolver.resolveFor(zoneId);

        assertThat(resolved.credentials()).containsEntry(PayOsGateway.CredentialKeys.CLIENT_ID, "client-abc");
    }

    @Test
    void resolveFor_delegatedZoneWithOwnConfig_doesNotFallBackToParent() {
        int zoneId = 100;
        stubZone(zoneId, 42, DelegatedCapability.MANAGE_PAYMENT_PROVIDER);
        when(repository.findByPartnerId(zoneId)).thenReturn(Optional.of(zoneConfig(zoneId)));
        stubDecrypt("ZONE_BLOB", "{\"apiKey\":\"zone-key\",\"checksumKey\":\"zone-sum\"}");

        var resolved = resolver.resolveFor(zoneId);

        assertThat(resolved.credentials()).containsEntry(PayOsGateway.CredentialKeys.CLIENT_ID, "zone-client");
        verify(repository, never()).findByPartnerId(42);
    }

    /**
     * L2: root gỡ quyền MANAGE_PAYMENT_PROVIDER → link thanh toán MỚI phải dùng cổng
     * root, dù dòng cấu hình cũ của chi nhánh vẫn còn trong DB.
     */
    @Test
    void resolveFor_revokedZoneWithOwnConfig_collectsThroughRootGateway() {
        int zoneId = 100;
        stubZone(zoneId, 42); // không còn MANAGE_PAYMENT_PROVIDER
        when(repository.findByPartnerId(zoneId)).thenReturn(Optional.of(zoneConfig(zoneId)));
        when(repository.findByPartnerId(42)).thenReturn(Optional.of(payOsConfig()));
        stubDecrypt("ENCRYPTED_BLOB", "{\"apiKey\":\"key-123\",\"checksumKey\":\"sum-456\"}");

        var resolved = resolver.resolveFor(zoneId);

        assertThat(resolved.credentials()).containsEntry(PayOsGateway.CredentialKeys.CLIENT_ID, "client-abc");
        verify(cipher, never()).decrypt("ZONE_BLOB");
    }

    /**
     * Webhook báo tiền ĐÃ vào merchant của chi nhánh (link tạo trước khi bị gỡ quyền) →
     * vẫn phải verify bằng credential của chi nhánh, nếu không giao dịch đã thu bị bỏ.
     */
    @Test
    void resolveForWebhook_revokedZone_stillVerifiesWithItsOwnCredentials() {
        int zoneId = 100;
        stubZone(zoneId, 42);
        when(repository.findByPartnerId(zoneId)).thenReturn(Optional.of(zoneConfig(zoneId)));
        stubDecrypt("ZONE_BLOB", "{\"apiKey\":\"zone-key\",\"checksumKey\":\"zone-sum\"}");

        var resolved = resolver.resolveForWebhook(zoneId);

        assertThat(resolved.credentials()).containsEntry(PayOsGateway.CredentialKeys.CLIENT_ID, "zone-client");
    }

    private PartnerPaymentProvider zoneConfig(int zoneId) {
        PartnerPaymentProvider p = new PartnerPaymentProvider();
        p.setPartnerId(zoneId);
        p.setProvider(TuitionPaymentProvider.PAYOS);
        p.setClientId("zone-client");
        p.setCredentialsEnc("ZONE_BLOB");
        p.setStatus("ACTIVE");
        return p;
    }

    @Test
    void resolveFor_rootPartner_noParent_throwsWithoutFallback() {
        int rootId = 42;
        Partner root = new Partner();
        root.setId(rootId);
        root.setParentId(null);
        when(repository.findByPartnerId(rootId)).thenReturn(Optional.empty());
        when(partnerRepository.findById(rootId)).thenReturn(Optional.of(root));

        assertThatThrownBy(() -> resolver.resolveFor(rootId)).isInstanceOf(BusinessException.class);
        verify(repository, times(1)).findByPartnerId(rootId);
    }
}
