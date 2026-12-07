package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm W4 (docs/WALLET_POINTS_PLAN.md §5.1, §5.2, §4.3): tìm khách, ví khách, khoá, điều chỉnh, huỷ lần nạp nhầm
 * (§7.17), danh sách đơn, bảng kê CSV, tổng quan, điểm phúc lợi giáo viên — qua HTTP thật, JWT thật.
 */
class PointAdminFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired RevenueLedgerRepository revenueRepository;
    @Autowired InvoiceRepository invoiceRepository;

    /** {@code RoleAuditTestSupport} mock {@code PlanQuotaValidator} — xem {@code PointTopupFlowIT}. */
    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Tìm khách: quầy tổ hợp thấy số dư; lễ tân gắn khu bị chặn; giáo viên cũng tìm được")
    void customerSearch() throws Exception {
        Shop s = shop("PaFind");
        User parent = parentOf(s.complex());
        String parentName = parentRepository.findByUserId(parent.getId()).orElseThrow().getFullName();
        topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        JsonNode found = json(call(get("/api/partner/points/customers?q=" + parentName), reception, 200));
        assertThat(found).hasSize(1);
        assertThat(found.get(0).get("paidBalance").asInt()).isEqualTo(500);
        assertThat(found.get(0).get("walletId").isNull()).isFalse();

        User teacher = teacherOf(s.complex());
        String teacherName = teacherRepository.findByUserId(teacher.getId()).orElseThrow().getFullName();
        JsonNode t = json(call(get("/api/partner/points/customers?q=" + teacherName), reception, 200));
        assertThat(t.get(0).get("ownerType").asText()).isEqualTo("TEACHER");
        assertThat(t.get(0).get("walletId").isNull()).as("chưa nạp: chưa có ví").isTrue();

        call(get("/api/partner/points/customers?q=" + parentName), staffOf(s.leased(), StaffRole.RECEPTION), 403);
        call(get("/api/partner/points/customers?q=" + parentName), ownerUserOf(s.leased()), 403);
    }

    @Test
    @DisplayName("Ví khách: chủ và kế toán cộng điểm nạp; kế toán cộng thưởng / trừ điểm; lễ tân chỉ khoá / mở")
    void walletOperations() throws Exception {
        Shop s = shop("PaWal");
        User parent = parentOf(s.complex());
        int topupId = topUp(s, parent);
        int walletId = json(call(get("/api/app/points/wallet"), parent, 200)).get("walletId").asInt();
        String w = "/api/partner/points/wallets/" + walletId;
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);
        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);

        call(get(w), reception, 403);
        JsonNode detail = json(call(get(w), accountant, 200));
        assertThat(detail.get("ledger").get(0).get("type").asText()).isEqualTo("TOPUP");

        call(post(w + "/lock").content("{\"reason\":\"Mất điện thoại\"}"), reception, 200);
        assertThat(error(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":100}"), parent, 400)))
                .isEqualTo("POINT_WALLET_LOCKED");
        call(post(w + "/unlock").content("{\"reason\":\"Đã tìm lại\"}"), reception, 200);
        call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":100}"), parent, 201);

        call(post(w + "/adjustments").content("{\"points\":10,\"bonus\":false,\"reason\":\"Quầy nhập thiếu\"}"), reception, 403);
        // UAT 9.8: ACCOUNTANT được điều chỉnh điểm nạp (trước đây chỉ owner).
        assertThat(json(call(post(w + "/adjustments").content("{\"points\":10,\"bonus\":false,\"reason\":\"Quầy nhập thiếu\"}"),
                accountant, 200)).get("paidBalance").asInt()).isEqualTo(510);
        assertThat(json(call(post(w + "/adjustments").content("{\"points\":10,\"bonus\":false,\"reason\":\"Quầy nhập thiếu\"}"),
                ownerUserOf(s.complex()), 200)).get("paidBalance").asInt()).isEqualTo(520);
        assertThat(json(call(post(w + "/adjustments").content("{\"points\":20,\"bonus\":true,\"reason\":\"Bồi thường\"}"),
                accountant, 200)).get("bonusBalance").asInt()).isEqualTo(70);
        assertThat(json(call(post(w + "/adjustments").content("{\"points\":-20,\"bonus\":false,\"reason\":\"Sửa lại\"}"),
                accountant, 200)).get("paidBalance").asInt()).isEqualTo(500);

        // §7.17: nạp là bán — doanh thu ghi ngay lần nạp.
        assertThat(revenueRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_TOPUP, topupId))
                .singleElement().satisfies(r -> assertThat(r.getGrossAmount()).isEqualByComparingTo("500000"));

        // Huỷ lần nạp nhầm: lễ tân không được; kế toán huỷ → trừ 500 điểm nạp + 50 thưởng của gói, còn 20 thưởng tặng riêng.
        String v = "/api/partner/points/topups/" + topupId + "/void";
        String reason = "{\"reason\":\"Nạp nhầm người\"}";
        call(post(v).content(reason), reception, 403);
        JsonNode voided = json(call(post(v).content(reason), accountant, 200));
        assertThat(voided.get("status").asText()).isEqualTo("VOIDED");
        assertThat(voided.get("voidReason").asText()).isEqualTo("Nạp nhầm người");
        JsonNode after = json(call(get(w), accountant, 200)).get("customer");
        assertThat(after.get("paidBalance").asInt()).isZero();
        assertThat(after.get("bonusBalance").asInt()).isEqualTo(20);
        assertThat(invoiceRepository.findByPointTopupIdIn(java.util.List.of(topupId)))
                .singleElement().satisfies(i -> assertThat(i.getStatus()).isEqualTo(InvoiceStatus.REJECTED));
        assertThat(revenueRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_TOPUP_VOID, topupId))
                .singleElement().satisfies(r -> assertThat(r.getGrossAmount()).isEqualByComparingTo("-500000"));
        // Bấm lại: không trừ lần hai.
        assertThat(json(call(post(v).content(reason), accountant, 200)).get("status").asText()).isEqualTo("VOIDED");
        assertThat(json(call(get(w), accountant, 200)).get("customer").get("bonusBalance").asInt()).isEqualTo(20);

        String csv = new String(call(get("/api/partner/points/topups/export"), accountant, 200).getResponse()
                .getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csv).contains("topup_id,invoice_id,paid_at,payer").contains(",VOIDED,").contains("\"Nạp nhầm người\"");
    }

    @Test
    @DisplayName("Huỷ lần nạp: khách đã tiêu điểm nạp của lần nạp thì từ chối")
    void voidTopupAfterSpendingIsRefused() throws Exception {
        Shop s = shop("PaVoid");
        User parent = parentOf(s.complex());
        int topupId = topUp(s, parent);
        charge(ownerUserOf(s.leased()), s.leased().getId(), token(parent, 200),
                "[{\"itemId\":" + s.robot() + ",\"quantity\":1}]");
        assertThat(error(call(post("/api/partner/points/topups/" + topupId + "/void")
                .content("{\"reason\":\"Nạp nhầm\"}"), ownerUserOf(s.complex()), 400))).isEqualTo("POINT_TOPUP_SPENT");
    }

    @Test
    @DisplayName("Điểm phúc lợi giáo viên: chủ bật, phát một lần mỗi tháng, là điểm thưởng; kế toán tải bảng kê")
    void staffAllowance() throws Exception {
        Shop s = shop("PaStaff");
        User owner = ownerUserOf(s.complex());
        User teacher = teacherOf(s.complex());
        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);
        String settings = "{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,\"bonusExpiryDays\":90,"
                + "\"staffAllowancePoints\":%d}";

        assertThat(error(call(post("/api/partner/points/staff-allowance/run"), owner, 400)))
                .isEqualTo("POINT_STAFF_ALLOWANCE_OFF");
        JsonNode program = json(call(put("/api/partner/points/program").content(settings.formatted(200)), owner, 200));
        assertThat(program.get("staffAllowancePoints").asInt()).isEqualTo(200);
        call(post("/api/partner/points/staff-allowance/run"), accountant, 403);

        assertThat(json(call(post("/api/partner/points/staff-allowance/run"), owner, 200)).get("granted").asInt())
                .isEqualTo(1);
        assertThat(json(call(post("/api/partner/points/staff-allowance/run"), owner, 200)).get("granted").asInt())
                .as("chạy lại trong tháng: không phát lần hai").isZero();

        JsonNode wallet = json(call(get("/api/app/points/wallet"), teacher, 200));
        assertThat(wallet.get("paidBalance").asInt()).isZero();
        assertThat(wallet.get("bonusBalance").asInt()).isEqualTo(200);

        String csv = new String(call(get("/api/partner/points/staff-allowance/export"), accountant, 200).getResponse()
                .getContentAsByteArray(), StandardCharsets.UTF_8);
        String teacherName = teacherRepository.findByUserId(teacher.getId()).orElseThrow().getFullName();
        assertThat(csv).contains("granted_at,teacher_id,teacher,points,value,currency")
                .contains(teacherName).contains(",200,200000.00,VND");

        assertThat(json(call(put("/api/partner/points/program").content(settings.formatted(0)), owner, 200))
                .get("staffAllowancePoints").isNull()).as("0 = tắt").isTrue();
    }

    @Test
    @DisplayName("Đơn + bảng kê CSV + tổng quan: tài chính thấy mọi quầy, chủ khu chỉ khu mình, lễ tân không xem")
    void ordersStatementAndSummary() throws Exception {
        Shop s = shop("PaRep");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);
        // Ba món PAID: 2 nước (60) + 1 bánh (40) + 1 lượt khu thuê (100) = 200 điểm nạp.
        charge(reception, s.complex().getId(), token(parent, 200), "[{\"itemId\":" + s.drink() + ",\"quantity\":2},"
                + "{\"itemId\":" + s.cake() + ",\"quantity\":1}]");
        charge(ownerUserOf(s.leased()), s.leased().getId(), token(parent, 200),
                "[{\"itemId\":" + s.robot() + ",\"quantity\":1}]");
        User owner = ownerUserOf(s.complex());

        assertThat(json(call(get("/api/partner/points/orders"), owner, 200)).get("total").asInt()).isEqualTo(2);
        JsonNode zoneOrders = json(call(get("/api/partner/points/orders?sellerNodeId=" + s.complex().getId()),
                ownerUserOf(s.leased()), 200));
        assertThat(zoneOrders.get("total").asInt()).as("chủ khu bị khoá vào khu mình").isEqualTo(1);
        assertThat(zoneOrders.get("items").get(0).get("sellerNodeId").asInt()).isEqualTo(s.leased().getId());
        call(get("/api/partner/points/orders"), reception, 403);

        String csv = new String(call(get("/api/partner/points/orders/export"), owner, 200).getResponse()
                .getContentAsByteArray(), StandardCharsets.UTF_8);
        String[] rows = csv.replace("﻿", "").trim().split("\n");
        assertThat(rows).hasSize(4);
        assertThat(rows[0]).startsWith("receipt_no,order_id,created_at,seller,item");
        assertThat(rows[0]).contains("point_type,options,note,vat_rate,money_value,currency");
        assertThat(rows[1]).contains("\"Nước cam\"").contains(",2,30,60,PAID,").endsWith(",60000.00,VND");
        assertThat(rows[2]).contains("\"Bánh\"").contains(",1,40,40,PAID,").endsWith(",40000.00,VND");
        assertThat(rows[3]).contains("\"Lượt RoboKids\"").contains(",1,100,100,PAID,").endsWith(",100000.00,VND");
        String zoneCsv = new String(call(get("/api/partner/points/orders/export"), ownerUserOf(s.leased()), 200)
                .getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(zoneCsv.trim().split("\n")).hasSize(2);

        JsonNode summary = json(call(get("/api/partner/points/reports/summary"), staffOf(s.complex(), StaffRole.ACCOUNTANT), 200));
        assertThat(summary.get("outstandingPaidPoints").asLong()).isEqualTo(300);
        assertThat(summary.get("outstandingValue").decimalValue()).isEqualByComparingTo("300000");
        assertThat(summary.get("topupAmount").decimalValue()).isEqualByComparingTo("500000");
        assertThat(summary.get("bonusSpentPoints").asInt()).isZero();
        assertThat(summary.get("spentValue").decimalValue()).isEqualByComparingTo("200000");
        assertThat(summary.get("bySeller")).hasSize(2);
        call(get("/api/partner/points/reports/summary"), reception, 403);
    }

    // ─────────────────────────── helpers (cùng dữ liệu với PointRedemptionFlowIT) ───────────────────────────

    private record Shop(Partner complex, Partner leased, int packageId, int drink, int cake, int robot) {}

    private Shop shop(String name) throws Exception {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90,\"noPinLimitPoints\":300}"), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201)).get("id").asInt();
        Partner leased = branchOf(complex, "RoboKids");
        leased.setOperatedBy(OperatedBy.THIRD_PARTY);
        leased.setCommissionPercent(new BigDecimal("15"));
        leased = partnerRepository.save(leased);
        return new Shop(complex, leased, pkg, item(owner, "Nước cam", "DRINK", 30), item(owner, "Bánh", "FOOD", 40),
                item(ownerUserOf(leased), "Lượt RoboKids", "PLAY", 100));
    }

    private int item(User as, String name, String category, int points) throws Exception {
        return json(call(post("/api/partner/points/catalog").content("{\"name\":\"" + name + "\",\"category\":\""
                + category + "\",\"pricePoints\":" + points + "}"), as, 201)).get("id").asInt();
    }

    private int topUp(Shop s, User parent) throws Exception {
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        return json(call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + parentId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                ownerUserOf(s.complex()), 201)).get("id").asInt();
    }

    private String token(User customer, int maxPoints) throws Exception {
        return json(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":" + maxPoints + "}"), customer, 201))
                .get("token").asText();
    }

    private void charge(User staff, Integer sellerNodeId, String token, String itemsJson) throws Exception {
        call(post("/api/partner/points/pos/orders").header("Idempotency-Key", "o-" + uid())
                .content("{\"token\":\"" + token + "\",\"sellerNodeId\":" + sellerNodeId + ",\"items\":" + itemsJson + "}"),
                staff, 201);
    }

    private String error(MvcResult result) throws Exception {
        return json(result).get("errorCode").asText();
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User as, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(request
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON))
                .andReturn();
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
