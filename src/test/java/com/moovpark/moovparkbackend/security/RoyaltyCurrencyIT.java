package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RoyaltyCurrencyIT extends RoleAuditTestSupport {
    @Autowired RevenueLedgerRepository revenue;
    @Autowired RoyaltyPeriodRepository royaltyPeriods;
    @Autowired RoyaltyAdjustmentRepository royaltyAdjustments;
    @Autowired RoyaltyService royalty;
    private static final String PERIOD = "2026-09";
    private static final String ERROR = "ROYALTY_CURRENCY_REVIEW_REQUIRED";

    @Test
    void estimateAndDraftUseRefundCurrencyOnVnRoot() throws Exception {
        var root = root(); entry(root, "USD", "-40");
        read(root).andExpect(status().isOk())
                .andExpect(jsonPath("$.current.currencyCode").value("USD"))
                .andExpect(jsonPath("$.current.grossSnapshot").value(-40))
                .andExpect(jsonPath("$.current.feeAmount").value(0));
        assertThat(royaltyPeriods.findByPartnerIdAndPeriod(root.getId(), PERIOD)).isEmpty();
        var draft = royalty.getOrRefreshDraft(root.getId(), PERIOD);
        assertThat(draft.getCurrency()).isEqualTo("USD");
        assertThat(draft.getGrossSnapshot()).isEqualTo(-40L);
        assertThat(draft.getFeeAmount()).isZero();
    }

    @Test
    void unknownEvidenceKeepsReadAndDraftRunning() throws Exception {
        var root = root(); entry(root, null, "0");
        read(root).andExpect(status().isOk())
                .andExpect(jsonPath("$.current.reviewRequired").value(true));
        var draft = royalty.getOrRefreshDraft(root.getId(), PERIOD);
        assertThat(draft.isReviewRequired()).isTrue();
        read(root).andExpect(status().isOk())
                .andExpect(jsonPath("$.current.reviewRequired").value(true));
        assertThat(royaltyPeriods.findByPartnerIdAndPeriod(root.getId(), PERIOD)).isPresent();
    }

    @Test
    void reviewRequiredPeriodCanBeAdjustedButNotClosed() {
        var root = root();
        var draft = royaltyPeriods.saveAndFlush(RoyaltyPeriod.builder()
                .partnerId(root.getId()).period(PERIOD).currency("VND").build());
        entry(root, "USD", "-40"); entry(root, "VND", "0");
        royalty.addAdjustment(draft.getId(), 10, "correction", null);
        assertThat(royaltyAdjustments.findAllByPeriodIdOrderByCreatedAtDesc(draft.getId())).hasSize(1);
        // UAT 17.6: nguồn tiền tệ chưa đối soát thì không được chốt sổ.
        assertThatThrownBy(() -> royalty.closePeriod(draft.getId(), null))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ERROR));
        var stored = royaltyPeriods.findById(draft.getId()).orElseThrow();
        assertThat(stored.getStatus()).isEqualTo(RoyaltyPeriodStatus.DRAFT);
        assertThat(stored.getClosedAt()).isNull();
    }

    @Test
    void closedSnapshotDoesNotAdoptUnknownLiveCurrency() throws Exception {
        var root = root();
        royaltyPeriods.saveAndFlush(RoyaltyPeriod.builder().partnerId(root.getId()).period(PERIOD)
                .currency("SGD").grossSnapshot(120L).feeAmount(6L).status(RoyaltyPeriodStatus.CLOSED).build());
        entry(root, null, "0");
        read(root).andExpect(status().isOk()).andExpect(jsonPath("$.current.currencyCode").value("SGD"))
                .andExpect(jsonPath("$.current.grossSnapshot").value(120))
                .andExpect(jsonPath("$.current.feeAmount").value(6));
    }

    private Partner root() {
        var root = rootCenter("royalty-currency"); root.setCountry("VN");
        root.setPlanName(PlanType.HYPER_LICENSE.getDisplayName()); return partnerRepository.save(root);
    }

    private void entry(Partner root, String currency, String amount) {
        var gross = new BigDecimal(amount);
        revenue.saveAndFlush(RevenueLedger.builder().complexId(root.getId()).custodianNodeId(root.getId())
                .occurredAt(LocalDateTime.of(2026, 9, 10, 12, 0)).sourceType(RevenueSourceType.POINT_REFUND)
                .sourceRefId(1).grossAmount(gross).complexNet(BigDecimal.ZERO).zoneNet(gross)
                .currencyCode(currency).build());
    }

    private org.springframework.test.web.servlet.ResultActions read(Partner root) throws Exception {
        return mockMvc.perform(get("/api/partner/settlements/royalty").param("period", PERIOD)
                .header("Authorization", bearer(ownerUserOf(root))));
    }

    private void review(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ERROR));
    }
}
