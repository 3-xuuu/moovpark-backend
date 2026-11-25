package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The custody queries take one shared "cash equals gross" list. This keeps them in step with
 * {@link RevenueSourceType#cashEqualsGross()}, which the ledger writers use for their default.
 */
class RevenueSourceTypeCashTest {
    @Test
    void custodyQueriesUseTheSharedFallbackList() {
        assertThat(com.moovpark.moovparkbackend.services.impl.RevenueLedgerServiceImpl.CASH_SOURCES)
                .containsExactlyInAnyOrderElementsOf(
                        Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::cashEqualsGross).toList());
        for (var method : new String[]{"custodyByBranchComplex", "custodyZone"}) {
            var query = Arrays.stream(RevenueLedgerRepository.class.getMethods())
                    .filter(m -> m.getName().equals(method) && m.isAnnotationPresent(Query.class)).findFirst().orElseThrow()
                    .getAnnotation(Query.class).value();
            assertThat(query)
                    .as("%s uses the shared :cashSources parameter", method)
                    .contains("IN :cashSources")
                    .contains("NOT IN :cashSources");
        }
    }

    @Test
    void creditCapableSourcesMustStateTheirCashExplicitly() {
        assertThat(Arrays.stream(RevenueSourceType.values()).filter(RevenueSourceType::cashEqualsGross))
                .doesNotContain(RevenueSourceType.REGISTRATION_FEE, RevenueSourceType.MOOVPASS_TOPUP,
                        RevenueSourceType.ENROLLMENT_TRANSFER_IN, RevenueSourceType.ENROLLMENT_TRANSFER_OUT,
                        RevenueSourceType.ENROLLMENT_REFUND, RevenueSourceType.POINT_CREDIT_MIGRATION);
    }
}
