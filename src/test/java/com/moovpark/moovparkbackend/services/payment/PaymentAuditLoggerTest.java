package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.PaymentIpnLog;
import com.moovpark.moovparkbackend.repositories.PaymentIpnLogRepository;
import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Regression: outcome names such as CANCELLED / ALREADY_PROCESSED overflowed varchar(8) -> webhook 500. */
class PaymentAuditLoggerTest {

    @Test
    void longOutcomeNamesAreStoredWithinColumnWidth() {
        PaymentIpnLogRepository repo = mock(PaymentIpnLogRepository.class);
        PaymentAuditLogger logger = new PaymentAuditLogger(repo);

        logger.logIpnInbound("STRIPE_TUITION", "ORD1", "1.2.3.4", true, Map.of(), "CANCELLED", "msg");
        logger.logIpnInbound("STRIPE", "ORD2", "1.2.3.4", true, Map.of(), "ALREADY_PROCESSED", "msg");
        logger.logIpnInbound("X".repeat(40), "ORD3", null, true, Map.of(), "Y".repeat(60), "msg");

        ArgumentCaptor<PaymentIpnLog> cap = ArgumentCaptor.forClass(PaymentIpnLog.class);
        verify(repo, org.mockito.Mockito.times(3)).save(cap.capture());
        assertEquals("CANCELLED", cap.getAllValues().get(0).getResponseCode());
        assertEquals("ALREADY_PROCESSED", cap.getAllValues().get(1).getResponseCode());
        assertEquals(32, cap.getAllValues().get(2).getResponseCode().length());
        assertEquals(32, cap.getAllValues().get(2).getProvider().length());
    }

    @Test
    void entityAndMigrationAgreeOnWidth() throws Exception {
        Column c = PaymentIpnLog.class.getDeclaredField("responseCode").getAnnotation(Column.class);
        assertTrue(c.length() >= 32);
        String sql = Files.readString(Path.of("src/main/resources/db/migration/V197__payment_ipn_log_widen_codes.sql"));
        assertTrue(sql.contains("response_code TYPE varchar(32)"));
    }
}
