package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SessionPurchasePricingTest {
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final TuitionChargeRepository charges = mock(TuitionChargeRepository.class);
    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final SessionPurchasePricing pricing = new SessionPurchasePricing(invoices, charges, partners);
    private final MoovPassKey key = MoovPassKey.builder().id(1).partnerId(2).build();

    @Test void registrationUsesConfirmedReceiptAfterDiscountAndSnapshotCurrency() {
        when(invoices.findByRegistrationRequestId(10)).thenReturn(List.of(
                Invoice.builder().amount(new BigDecimal("900000")).status(InvoiceStatus.CONFIRMED).build(),
                Invoice.builder().amount(new BigDecimal("500000")).status(InvoiceStatus.PENDING).build()));
        when(charges.findFirstByRegistrationRequestIdOrderByCreatedAtDesc(10)).thenReturn(Optional.of(
                TuitionCharge.builder().currencyCode("VND").totalAmount(new BigDecimal("1000000")).build()));
        var price = pricing.atPurchase(key, "REGISTRATION", 10);
        assertThat(price.amount()).isEqualByComparingTo("900000");
        assertThat(price.currency()).isEqualTo("VND");
        verifyNoInteractions(partners);
    }

    @Test void unknownEvidenceIsNotMistakenForAFreeLot() {
        when(invoices.findByRegistrationRequestId(10)).thenReturn(List.of());
        assertThat(pricing.atPurchase(key, "REGISTRATION", 10).amount()).isNull();
        assertThat(pricing.atPurchase(key, "LEGACY_KEY", 1).amount()).isNull();
        assertThat(pricing.atPurchase(key, "TOPUP_STAFF_FREE", 1).amount()).isZero();
    }

    @Test void standaloneUsesIssueSnapshotAndInheritedCountry() {
        key.setIssuePrice(new BigDecimal("300000"));
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().parentId(3).build()));
        when(partners.findById(3)).thenReturn(Optional.of(Partner.builder().country("VN").build()));
        var price = pricing.atPurchase(key, "STANDALONE", 1);
        assertThat(price.amount()).isEqualByComparingTo("300000");
        assertThat(price.currency()).isEqualTo("VND");
    }
}
