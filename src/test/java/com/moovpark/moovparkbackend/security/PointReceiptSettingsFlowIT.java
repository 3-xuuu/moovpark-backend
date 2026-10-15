package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Đợt E: những thứ kế toán tự nhập để biên nhận đúng — hồ sơ bên bán, thuế suất tiền nạp, số hoá đơn điện tử.
 */
class PointReceiptSettingsFlowIT extends PointFlowTestSupport {

    @Test
    @DisplayName("Hồ sơ bên bán + thuế suất nạp: chủ / kế toán sửa được, lễ tân thì không; biên nhận nạp in đúng hồ sơ và thuế")
    void sellerProfileAndTopupVat() throws Exception {
        Shop s = shop("RcptCfg");
        User owner = ownerUserOf(s.complex());
        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        String profile = "{\"legalName\":\"CÔNG TY ACME\",\"taxCode\":\"0123456789\",\"address\":\"1 Lê Lợi\","
                + "\"phone\":\"0900000000\",\"email\":\"acme@test.vn\",\"receiptFooter\":\"Cảm ơn quý khách\"}";
        call(put("/api/partner/finance-settings/seller-profile").content(profile), reception, 403);
        call(put("/api/partner/finance-settings/seller-profile").content(profile), accountant, 200);
        JsonNode read = json(call(get("/api/partner/finance-settings/seller-profile"), owner, 200));
        assertThat(read.get("legalName").asText()).isEqualTo("CÔNG TY ACME");
        assertThat(read.get("receiptFooter").asText()).isEqualTo("Cảm ơn quý khách");

        // Thuế suất nạp: kế toán đặt được và XOÁ được (null = chưa cấu hình → biên nhận không in dòng thuế).
        call(put("/api/partner/finance-settings/topup-vat-rate").content("{\"vatRate\":8}"), reception, 403);
        assertThat(json(call(put("/api/partner/finance-settings/topup-vat-rate").content("{\"vatRate\":8}"),
                accountant, 200)).get("topupVatRate").decimalValue()).isEqualByComparingTo("8");

        User parent = parentOf(s.complex());
        int topupId = topUpAndGetId(s, parent);
        JsonNode receipt = json(call(get("/api/partner/points/pos/topups/" + topupId + "/receipt"), owner, 200));
        assertThat(receipt.get("seller").get("legalName").asText()).isEqualTo("CÔNG TY ACME");
        assertThat(receipt.get("vatRate").decimalValue()).isEqualByComparingTo("8.00");
        // 500.000đ đã gồm thuế 8%: thuế = 500000 × 8 / 108 = 37.037,04.
        assertThat(receipt.get("vatAmount").decimalValue()).isEqualByComparingTo("37037.04");
        assertThat(receipt.get("netAmount").decimalValue()).isEqualByComparingTo("462962.96");

        call(put("/api/partner/finance-settings/topup-vat-rate").content("{\"vatRate\":null}"), accountant, 200);
        int second = topUpAndGetId(s, parent);
        JsonNode noVat = json(call(get("/api/partner/points/pos/topups/" + second + "/receipt"), owner, 200));
        assertThat(noVat.get("vatRate").isNull()).isTrue();
        assertThat(noVat.get("vatAmount").isNull()).isTrue();
    }

    @Test
    @DisplayName("Hoá đơn công ty cho lần nạp: nhân viên xin → hàng chờ kế toán → đánh dấu ISSUED bắt buộc số hoá đơn")
    void companyInvoiceAndEinvoiceNumber() throws Exception {
        Shop s = shop("RcptInv");
        User owner = ownerUserOf(s.complex());
        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);
        User parent = parentOf(s.complex());
        int topupId = topUpAndGetId(s, parent);

        String company = "{\"companyName\":\"ACME\",\"taxCode\":\"0123456789\",\"address\":\"HCM\",\"email\":\"tax@acme.test\"}";
        call(post("/api/partner/points/pos/topups/" + topupId + "/company-invoice").content("{\"companyName\":\"ACME\"}"), owner, 400);
        JsonNode requested = json(call(post("/api/partner/points/pos/topups/" + topupId + "/company-invoice").content(company), owner, 200));
        assertThat(requested.get("companyInvoice").get("requested").asBoolean()).isTrue();

        // Danh sách giao dịch cho hub: trạng thái hoá đơn công ty đi cùng dòng nạp.
        JsonNode row = topupRow(owner, topupId);
        assertThat(row.get("companyInvoiceStatus").asText()).isEqualTo("PENDING");
        assertThat(row.get("einvoiceNumber").isNull()).isTrue();

        int invoiceId = row.get("invoiceId").asInt();
        String url = "/api/partner/invoices/" + invoiceId + "/einvoice";
        call(patch(url + "?status=ISSUED"), accountant, 400); // thiếu số hoá đơn
        JsonNode issued = json(call(patch(url + "?status=ISSUED&number=1C26TAA-0000123"), accountant, 200));
        assertThat(issued.get("einvoiceStatus").asText()).isEqualTo("ISSUED");
        assertThat(issued.get("einvoiceNumber").asText()).isEqualTo("1C26TAA-0000123");

        JsonNode after = topupRow(owner, topupId);
        assertThat(after.get("companyInvoiceStatus").asText()).isEqualTo("ISSUED");
        assertThat(after.get("einvoiceNumber").asText()).isEqualTo("1C26TAA-0000123");
        // Đã xuất thì không xin lại được.
        call(post("/api/partner/points/pos/topups/" + topupId + "/company-invoice").content(company), owner, 400);
    }

    private int topUpAndGetId(Shop s, User customer) throws Exception {
        Integer ownerId = parentRepository.findByUserId(customer.getId()).orElseThrow().getId();
        return json(call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + ownerId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                ownerUserOf(s.complex()), 201)).get("id").asInt();
    }

    private JsonNode topupRow(User as, int topupId) throws Exception {
        JsonNode page = json(call(get("/api/partner/points/topups"), as, 200));
        for (JsonNode row : page.get("items")) {
            if (row.get("id").asInt() == topupId) return row;
        }
        throw new AssertionError("Top-up not listed: " + topupId);
    }
}
