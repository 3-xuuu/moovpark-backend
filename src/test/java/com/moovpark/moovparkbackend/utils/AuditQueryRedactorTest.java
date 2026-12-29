package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.AuditLog;
import com.moovpark.moovparkbackend.repositories.AuditLogRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AuditLogService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuditQueryRedactorTest {

    @Test
    void masksSecretValuesButKeepsParameterNames() {
        assertThat(AuditQueryRedactor.redact("token=abc.def.ghi")).isEqualTo("token=[REDACTED]");
        assertThat(AuditQueryRedactor.redact("token=EC-123&PayerID=XYZ&page=2"))
                .isEqualTo("token=[REDACTED]&PayerID=[REDACTED]&page=2");
        assertThat(AuditQueryRedactor.redact("access_token=a&resetToken=b&refresh_token=c"))
                .isEqualTo("access_token=[REDACTED]&resetToken=[REDACTED]&refresh_token=[REDACTED]");
        assertThat(AuditQueryRedactor.redact("password=hunter2&apiKey=k&signature=s&otp=123456"))
                .isEqualTo("password=[REDACTED]&apiKey=[REDACTED]&signature=[REDACTED]&otp=[REDACTED]");
    }

    @Test
    void genericNamesAreMaskedOnlyWhenExact() {
        assertThat(AuditQueryRedactor.redact("code=1234&key=abc&sig=x&auth=y"))
                .isEqualTo("code=[REDACTED]&key=[REDACTED]&sig=[REDACTED]&auth=[REDACTED]");
        assertThat(AuditQueryRedactor.redact("keyword=hello&classCode=A1&design=blue"))
                .isEqualTo("keyword=hello&classCode=A1&design=blue");
    }

    @Test
    void leavesOrdinaryQueriesAndEdgeCasesAlone() {
        assertThat(AuditQueryRedactor.redact(null)).isNull();
        assertThat(AuditQueryRedactor.redact("")).isEmpty();
        assertThat(AuditQueryRedactor.redact("page=1&size=20&sort=name,asc")).isEqualTo("page=1&size=20&sort=name,asc");
        assertThat(AuditQueryRedactor.redact("&flag&token=a&")).isEqualTo("&flag&token=[REDACTED]&");
    }

    @Test
    void auditServiceStoresTheRedactedQuery() {
        var repository = mock(AuditLogRepository.class);
        var service = new AuditLogService(repository, mock(PartnerRepository.class), null, null);

        service.record("u", "ROLE", null, "GET", "/api/auth/confirm-reset-password", "token=secret-value", 200, "1.2.3.4", null);

        ArgumentCaptor<AuditLog> saved = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getQueryString()).isEqualTo("token=[REDACTED]");
    }
}
