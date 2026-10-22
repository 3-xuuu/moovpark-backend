package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/** Resolve only evidence available at purchase time; never infer a historic lot from today's tuition price. */
@Service
@RequiredArgsConstructor
public class SessionPurchasePricing {
    public record Price(BigDecimal amount, String currency) {}
    private final InvoiceRepository invoices;
    private final TuitionChargeRepository charges;
    private final PartnerRepository partners;

    public Price atPurchase(MoovPassKey key, String refType, Integer refId) {
        if ("TOPUP_STAFF_FREE".equals(refType)) return new Price(BigDecimal.ZERO, null);
        if ("STANDALONE".equals(refType)) return new Price(key.getIssuePrice(), currencyOf(key));
        if ("REGISTRATION".equals(refType) && refId != null) {
            var confirmed = invoices.findByRegistrationRequestId(refId).stream()
                    .filter(i -> i.getStatus() == InvoiceStatus.CONFIRMED && i.getAmount() != null).toList();
            if (confirmed.isEmpty()) return new Price(null, null);
            String currency = charges.findFirstByRegistrationRequestIdOrderByCreatedAtDesc(refId)
                    .map(c -> c.getCurrencyCode()).orElseGet(() -> currencyOf(key));
            return new Price(confirmed.stream().map(i -> i.getAmount()).reduce(BigDecimal.ZERO, BigDecimal::add), currency);
        }
        return new Price(null, null);
    }

    public String currencyOf(MoovPassKey key) {
        var partner = partners.findById(key.getPartnerId()).orElse(null);
        if (partner == null) return null;
        String country = partner.getCountry();
        if ((country == null || country.isBlank()) && partner.getParentId() != null) {
            country = partners.findById(partner.getParentId()).map(p -> p.getCountry()).orElse(null);
        }
        return CurrencyResolver.fromCountry(country);
    }
}
