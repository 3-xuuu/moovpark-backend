package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KeyConfigRequests.SaveKeyConfigRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.PassTypePolicy;
import com.moovpark.moovparkbackend.services.RevalidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KeyConfigCurrencyTest {
    private CenterKeyConfigRepository configs;
    private KeyConfigServiceImpl service;

    @BeforeEach
    void setup() {
        configs = mock(CenterKeyConfigRepository.class);
        PartnerRepository partners = mock(PartnerRepository.class);
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).country("VN").build()));
        service = new KeyConfigServiceImpl(configs, partners, mock(ApplicationEventPublisher.class),
                mock(RevalidationService.class), mock(PassTypePolicy.class));
    }

    @Test
    void savesCountryCurrencyInsteadOfClientCurrency() {
        var result = service.saveConfig(request("usd"));
        var saved = org.mockito.ArgumentCaptor.forClass(CenterKeyConfig.class);
        verify(configs).save(saved.capture());
        assertThat(saved.getValue().getCurrencyCode()).isEqualTo("VND");
        assertThat(result.currencyCode()).isEqualTo("VND");
    }

    @Test
    void missingClientCurrencyStillUsesCountryCurrency() {
        var result = service.saveConfig(request(null));
        assertThat(result.currencyCode()).isEqualTo("VND");
    }

    @Test
    void unsupportedClientCurrencyIsIgnored() {
        var result = service.saveConfig(request("KWD"));
        assertThat(result.currencyCode()).isEqualTo("VND");
    }

    private SaveKeyConfigRequest request(String currency) {
        return new SaveKeyConfigRequest(null, 1, null, 3, currency, null, null, null, null,
                2, new BigDecimal("10"), null, null);
    }
}
