package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cờ {@code app.accounting.scope-enabled} tắt (mặc định): kế toán thấy mọi hoá đơn như trước khi có Phase K. */
class AccountingScopeFlagOffIT extends RoleAuditTestSupport {

    @Autowired InvoiceSubscriptionRepository invoiceRepository;

    @Test
    @DisplayName("Cờ tắt: kế toán chưa có vùng vẫn thấy hoá đơn của mọi nước")
    void flagOffKeepsTheOldBehaviour() throws Exception {
        User owner = user("owner", UserRole.COMPLEX);
        Partner sg = partnerRepository.save(Partner.builder().name("KT-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").country("SG").build());
        String prefix = "OFF" + uid();
        invoiceRepository.save(InvoiceSubscription.builder().partnerId(sg.getId()).orderId(prefix + "-1").email("o@test.local")
                .fullName("Owner").totalAmount(BigDecimal.valueOf(12000)).currency("SGD").planName("PRO")
                .billingPeriod(BillingPeriod.MONTHLY).purchaseType("UPGRADE").paymentStatus("PAID")
                .createdAt(LocalDateTime.now()).build());

        mockMvc.perform(get("/api/admin/subscription/invoices").param("search", prefix)
                        .header("Authorization", bearer(user("acc", UserRole.SYSTEM_ACCOUNTANT))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(1)));
    }
}
