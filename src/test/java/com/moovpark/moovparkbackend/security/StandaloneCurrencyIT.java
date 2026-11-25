package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

class StandaloneCurrencyIT extends RoleAuditTestSupport {
    @Autowired CenterKeyConfigRepository configs;
    @Autowired MoovPassKeyRepository keys;
    @Autowired RevenueLedgerRepository revenue;
    @Autowired SessionLedgerRepository sessions;
    @Autowired MoovPassKeyService issuance;

    @Test
    void sessionSaleKeepsUsdAcrossKeyLotAndRevenueOnVnRoot() {
        var root = root(); config(root, 3, "USD");
        var parentUser = parentOf(root);
        var parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        var child = studentOf(root, parent.getId()); var clazz = classOf(root);
        var result = issuance.generateKeys(new GenerateMoovPassRequest("stu-" + child.getId(),
                clazz.getId(), 3, 3, 1, null, null), root.getId());
        var key = keys.findById(result.keys().getFirst().id()).orElseThrow();
        assertThat(key.getIssueCurrencyCode()).isEqualTo("USD");
        assertThat(key.getIssuePrice()).isEqualByComparingTo("30");
        var rows = sessions.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(child.getId(), clazz.getId());
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.getLotCurrency()).isEqualTo("USD");
            assertThat(row.getLotAmount()).isEqualByComparingTo("30");
            assertThat(row.getQuantity()).isEqualTo(3);
        });
        assertThat(revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(
                RevenueSourceType.MOOVPASS_STANDALONE, key.getId())).singleElement().satisfies(row -> {
            assertThat(row.getCurrencyCode()).isEqualTo("USD");
            assertThat(row.getGrossAmount()).isEqualByComparingTo("30");
            assertThat(row.getCustodianNodeId()).isEqualTo(root.getId());
        });
    }

    @Test
    void invalidPaidConfigLeavesNoKeyOrRevenue() {
        var root = root(); config(root, 1, "");
        assertThatThrownBy(() -> issuance.generateKeys(new GenerateMoovPassRequest(
                null, null, 1, 1, 1, "Child", null), root.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo("STANDALONE_CURRENCY_REQUIRED"));
        assertThat(keys.findWithDetailsByPartnerId(root.getId())).isEmpty();
    }

    private Partner root() {
        var root = rootCenter("standalone-currency"); root.setCountry("VN"); root.setType(PartnerType.COMPLEX);
        return partnerRepository.save(root);
    }

    private void config(Partner root, int type, String currency) {
        configs.saveAndFlush(CenterKeyConfig.builder().centerId(root.getId()).partnerId(root.getId())
                .passType(type)
                // Session Pass: price là TỔNG của defaultSessions (xem MoovPassIssuePriceTest), nên 3 buổi = 30.
                .price(type == 3 ? BigDecimal.valueOf(30) : BigDecimal.TEN)
                .defaultSessions(type == 3 ? 3 : null).currencyCode(currency).effectiveFrom(LocalDateTime.now()).build());
    }
}
