package com.moovpark.moovparkbackend.models.enums;

import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The custody queries spell the "cash equals gross" sources as JPQL literals. This keeps them in step with
 * {@link RevenueSourceType#cashEqualsGross()}, which the ledger writers use for their default.
 */
class RevenueSourceTypeCashTest {
    @Test
    void custodyQueriesFallBackToGrossForExactlyTheSourcesThatCannotReuseCredit() throws Exception {
        for (var method : new String[]{"custodyByBranchComplex", "custodyZone"}) {
            var query = Arrays.stream(RevenueLedgerRepository.class.getMethods())
                    .filter(m -> m.getName().equals(method)).findFirst().orElseThrow()
                    .getAnnotation(Query.class).value();
            var fallbackPart = query.substring(query.indexOf("WHEN r.sourceType IN"), query.indexOf("THEN r.grossAmount"));
            for (var type : RevenueSourceType.values()) {
                assertThat(fallbackPart.contains("RevenueSourceType." + type.name() + ",")
                        || fallbackPart.contains("RevenueSourceType." + type.name() + ")"))
                        .as("%s fallback list contains %s", method, type)
                        .isEqualTo(type.cashEqualsGross());
            }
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
