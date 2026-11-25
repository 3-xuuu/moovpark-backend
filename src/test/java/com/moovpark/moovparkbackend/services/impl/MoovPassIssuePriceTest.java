package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * TC-C-12: issue_price snapshot của Session Pass. config.price là TỔNG cho defaultSessions
 * (admin nhập pricePerSession x defaultSessions) nên KHÔNG được nhân thêm với số buổi;
 * chỉ pro-rate khi quantity khác defaultSessions. Entry/Day vẫn nhân theo sessions.
 */
@ExtendWith(MockitoExtension.class)
class MoovPassIssuePriceTest {

    @Mock MoovPassKeyRepository keyRepository;
    @Mock QRCodeService qrCodeService;
    @Mock RevenueLedgerService revenueLedgerService;
    @Mock SessionLedgerService sessionLedgerService;

    @InjectMocks MoovPassKeyServiceImpl service;

    private MoovPassKey issue(int passType, int quantity, CenterKeyConfig cfg) throws Exception {
        when(keyRepository.existsByKeyCode(any())).thenReturn(false);
        when(qrCodeService.generateQrCode(any())).thenReturn("qr");
        when(keyRepository.save(any(MoovPassKey.class))).thenAnswer(inv -> inv.getArgument(0));
        GenerateMoovPassRequest req = new GenerateMoovPassRequest(null, null, quantity, passType, 1, "Be Na", null);
        Class<?> parsed = Class.forName(MoovPassKeyServiceImpl.class.getName() + "$ParsedUserId");
        Constructor<?> pc = parsed.getDeclaredConstructors()[0];
        pc.setAccessible(true);
        Object none = pc.newInstance(null, null);
        Method m = MoovPassKeyServiceImpl.class.getDeclaredMethod("buildAndSaveKey",
                GenerateMoovPassRequest.class, Partner.class, parsed, Optional.class);
        m.setAccessible(true);
        return (MoovPassKey) m.invoke(service, req, Partner.builder().id(7).build(), none, Optional.of(cfg));
    }

    private static CenterKeyConfig config(String price, int defaultSessions) {
        return CenterKeyConfig.builder().price(new BigDecimal(price)).defaultSessions(defaultSessions)
                .durationDays(1).currencyCode("VND").build();
    }

    @Test
    void sessionPassFullBundleChargesConfigPriceOnce() throws Exception {
        MoovPassKey k = issue(3, 8, config("400000", 8));
        assertThat(k.getIssuePrice()).isEqualByComparingTo("400000");
        assertThat(k.getTotalSessions()).isEqualTo(8);
    }

    @Test
    void sessionPassPartialBundleIsProRated() throws Exception {
        MoovPassKey k = issue(3, 4, config("400000", 8));
        assertThat(k.getIssuePrice()).isEqualByComparingTo("200000");
    }

    @Test
    void entryPassMultipliesUnitPriceBySessions() throws Exception {
        MoovPassKey k = issue(1, 5, config("50000", 8));
        assertThat(k.getIssuePrice()).isEqualByComparingTo("50000"); // sessions fixed at 1
        assertThat(k.getTotalSessions()).isEqualTo(1);
    }

    @Test
    void dayPassMultipliesUnitPriceBySessions() throws Exception {
        MoovPassKey k = issue(2, 5, config("70000", 8));
        assertThat(k.getIssuePrice()).isEqualByComparingTo("70000");
        assertThat(k.getTotalSessions()).isEqualTo(1);
    }
}
