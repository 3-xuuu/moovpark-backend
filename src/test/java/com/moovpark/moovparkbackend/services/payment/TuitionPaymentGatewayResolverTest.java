package com.moovpark.moovparkbackend.services.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.PartnerPaymentProviderRepository;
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
    private TokenCipher cipher;
    private PayOsGateway payOsGateway;
    private TuitionPaymentGatewayResolver resolver;

    @BeforeEach
    void setUp() {
        repository = mock(PartnerPaymentProviderRepository.class);
        cipher = mock(TokenCipher.class);
        payOsGateway = new PayOsGateway();
        resolver = new TuitionPaymentGatewayResolver(
                List.of(payOsGateway), repository, cipher, new ObjectMapper());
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
        when(repository.findByPartnerId(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolveFor(99)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(cipher);
    }

    @Test
    void resolveFor_throws_whenStatusNotActive() {
        PartnerPaymentProvider inactive = payOsConfig();
        inactive.setStatus("INACTIVE");
        when(repository.findByPartnerId(42)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> resolver.resolveFor(42)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(cipher);
    }
}
