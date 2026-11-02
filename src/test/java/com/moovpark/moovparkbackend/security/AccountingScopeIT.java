package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Kế toán theo vùng (Phase K): hoá đơn và doanh thu chỉ của tenant ở nước có dòng vùng SYSTEM_ACCOUNTANT, đi qua toàn bộ
 * filter chain với JWT thật. Mọi hoá đơn có orderId riêng và ngày thanh toán ở năm 2031 để không lẫn dữ liệu của test khác.
 */
@TestPropertySource(properties = "app.accounting.scope-enabled=true")
class AccountingScopeIT extends RoleAuditTestSupport {

    private static final String INVOICES = "/api/admin/subscription/invoices";

    @Autowired InvoiceSubscriptionRepository invoiceRepository;
    @Autowired StaffTerritoryRepository territoryRepository;

    private Partner tenant(String country) {
        User owner = user("owner", UserRole.COMPLEX);
        return partnerRepository.save(Partner.builder().name("KT-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").country(country).build());
    }

    private InvoiceSubscription invoice(Partner p, String prefix, String currency, long amount) {
        return invoice(p, prefix, currency, amount, LocalDateTime.of(2031, 3, 15, 10, 0));
    }

    /** Mỗi test về doanh thu dùng một ngày thanh toán riêng để số tiền không cộng lẫn với hoá đơn của test khác. */
    private InvoiceSubscription invoice(Partner p, String prefix, String currency, long amount, LocalDateTime paid) {
        return invoiceRepository.save(InvoiceSubscription.builder().partnerId(p.getId()).orderId(prefix + "-" + uid())
                .email("o@test.local").fullName("Owner").totalAmount(BigDecimal.valueOf(amount)).currency(currency)
                .planName("PRO").billingPeriod(BillingPeriod.MONTHLY).purchaseType("UPGRADE").paymentStatus("PAID")
                .paymentDate(paid).createdAt(LocalDateTime.now())
                .invoiceRequested(true).einvoiceStatus("PENDING").build());
    }

    private User accountant(String... countries) {
        User u = user("acc", UserRole.SYSTEM_ACCOUNTANT);
        for (String c : countries) {
            territoryRepository.save(StaffTerritory.builder().userId(u.getId().longValue()).country(c)
                    .role("SYSTEM_ACCOUNTANT").createdAt(LocalDateTime.now()).build());
        }
        return u;
    }

    @Test
    @DisplayName("Kế toán VN chỉ thấy hoá đơn của tenant VN; admin thấy cả hai")
    void listIsLimitedToTheAccountantsCountries() throws Exception {
        String prefix = "ACC" + uid();
        InvoiceSubscription vn = invoice(tenant("VN"), prefix, "VND", 2_400_000);
        InvoiceSubscription sg = invoice(tenant("SG"), prefix, "SGD", 12000);

        mockMvc.perform(get(INVOICES).param("search", prefix).header("Authorization", bearer(accountant("VN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].orderId").value(vn.getOrderId()));
        mockMvc.perform(get(INVOICES).param("search", prefix).header("Authorization", bearer(user("admin", UserRole.SYSTEM_ADMIN))))
                .andExpect(jsonPath("$.items[*].orderId", containsInAnyOrder(vn.getOrderId(), sg.getOrderId())));
    }

    @Test
    @DisplayName("Đánh dấu e-invoice cho hoá đơn SG bằng kế toán VN → 404 và không đổi; hoá đơn VN → 200")
    void markingAnInvoiceOutsideTheScopeIs404() throws Exception {
        String prefix = "ACC" + uid();
        InvoiceSubscription vn = invoice(tenant("VN"), prefix, "VND", 1000);
        InvoiceSubscription sg = invoice(tenant("SG"), prefix, "SGD", 1000);
        String token = bearer(accountant("VN"));

        mockMvc.perform(patch(INVOICES + "/" + sg.getOrderId() + "/einvoice").param("status", "ISSUED").header("Authorization", token))
                .andExpect(status().isNotFound());
        assertEquals("PENDING", invoiceRepository.findByOrderId(sg.getOrderId()).orElseThrow().getEinvoiceStatus());
        mockMvc.perform(patch(INVOICES + "/" + vn.getOrderId() + "/einvoice").param("status", "ISSUED").header("Authorization", token))
                .andExpect(status().isOk());
        assertEquals("ISSUED", invoiceRepository.findByOrderId(vn.getOrderId()).orElseThrow().getEinvoiceStatus());
    }

    @Test
    @DisplayName("Kế toán chưa có vùng: danh sách rỗng, số đếm 0, phạm vi báo rỗng; hoá đơn không có tenant cũng không thấy")
    void accountantWithoutTerritorySeesNothing() throws Exception {
        String prefix = "ACC" + uid();
        invoice(tenant("VN"), prefix, "VND", 1000);
        String token = bearer(accountant());

        mockMvc.perform(get(INVOICES).param("search", prefix).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        mockMvc.perform(get(INVOICES + "/stats").header("Authorization", token))
                .andExpect(jsonPath("$.pendingEinvoice").value(0));
        mockMvc.perform(get(INVOICES + "/scope").header("Authorization", token))
                .andExpect(jsonPath("$.restricted").value(true)).andExpect(jsonPath("$.empty").value(true));
    }

    @Test
    @DisplayName("Doanh thu: kế toán VN chỉ có dòng VND, kế toán SG chỉ có dòng SGD (đã quy về đơn vị chính), admin có cả hai")
    void revenueFollowsTheScopeAndKeepsCurrenciesApart() throws Exception {
        invoice(tenant("VN"), "REV" + uid(), "VND", 2_400_000);
        invoice(tenant("SG"), "REV" + uid(), "SGD", 12000);
        String day = "fromDate=2031-03-15&toDate=2031-03-15";

        mockMvc.perform(get("/api/admin/revenue?" + day).header("Authorization", bearer(accountant("VN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subscriptions", hasSize(1)))
                .andExpect(jsonPath("$.subscriptions[0].currency").value("VND"));
        mockMvc.perform(get("/api/admin/revenue?" + day).header("Authorization", bearer(accountant("SG"))))
                .andExpect(jsonPath("$.subscriptions", hasSize(1)))
                .andExpect(jsonPath("$.subscriptions[0].currency").value("SGD"))
                .andExpect(jsonPath("$.subscriptions[0].totalAmount").value(120.0));
        mockMvc.perform(get("/api/admin/revenue?" + day).header("Authorization", bearer(user("admin", UserRole.SYSTEM_ADMIN))))
                .andExpect(jsonPath("$.subscriptions", hasSize(2)));
        mockMvc.perform(get("/api/admin/revenue?" + day).header("Authorization", bearer(accountant())))
                .andExpect(jsonPath("$.subscriptions", hasSize(0)));
    }

    @Test
    @DisplayName("Bộ lọc nước: mã sai → 400; chọn nước ngoài vùng → rỗng (không mở rộng quyền); chọn nước trong vùng → đúng nước đó")
    void countryFilterNeverWidensTheScope() throws Exception {
        String prefix = "ACC" + uid();
        LocalDateTime other = LocalDateTime.of(2031, 4, 2, 10, 0);
        InvoiceSubscription vn = invoice(tenant("VN"), prefix, "VND", 1000, other);
        invoice(tenant("SG"), prefix, "SGD", 1000, other);
        String both = bearer(accountant("VN", "SG"));
        String vnOnly = bearer(accountant("VN"));

        mockMvc.perform(get("/api/admin/revenue").param("country", "Vietnam").header("Authorization", both))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(INVOICES).param("search", prefix).param("country", "vn").header("Authorization", both))
                .andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.items[0].orderId").value(vn.getOrderId()));
        mockMvc.perform(get(INVOICES).param("search", prefix).param("country", "SG").header("Authorization", vnOnly))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
    }
}
