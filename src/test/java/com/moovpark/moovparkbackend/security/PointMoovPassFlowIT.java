package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm W6 (docs/WALLET_POINTS_PLAN.md §7.12): con tiêu bằng thẻ MoovPass (QR tĩnh, hạn mức ngày do phụ huynh
 * bật) và trả yêu cầu nạp buổi MoovPass bằng điểm nạp.
 */
class PointMoovPassFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired MoovPassTopUpRequestRepository topUpRequestRepository;
    @Autowired RevenueLedgerRepository revenueRepository;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired PointWalletRepository walletRepository;

    /** {@code RoleAuditTestSupport} mock {@code PlanQuotaValidator} — xem {@code PointTopupFlowIT}. */
    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Thẻ của học viên đã đăng ký (child_name trống): app phụ huynh và quầy thấy tên học viên")
    void cardOfEnrolledStudentShowsStudentName() throws Exception {
        Shop s = shop("PtCardStu");
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        Student student = studentOf(s.complex(), parentId);
        MoovPassKey card = card(s.complex(), parentId, null);
        card.setStudentId(student.getId());
        keyRepository.save(card);

        JsonNode cards = json(call(get("/api/app/points/cards"), parent, 200));
        assertEquals(student.getFullName(), cards.get(0).get("childName").asText());

        call(put("/api/app/points/cards/" + card.getId()).content("{\"enabled\":true,\"dailyLimitPoints\":50}"), parent, 200);
        JsonNode preview = json(call(post("/api/partner/points/pos/resolve")
                .content(resolveBody(card.getKeyCode(), s)), staffOf(s.complex(), StaffRole.RECEPTION), 200));
        assertEquals(student.getFullName(), preview.get("childName").asText());
    }

    @Test
    @DisplayName("Thẻ MoovPass: mặc định tắt; phụ huynh bật + hạn mức ngày; quầy quét mã thẻ trừ vào ví bố mẹ")
    void childPaysWithMoovPassCard() throws Exception {
        Shop s = shop("PtCard");
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        topUp(s, parentId);
        MoovPassKey card = card(s.complex(), parentId, "Bé Na");
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        // Chưa bật: quầy được báo rõ, không phải "QR sai".
        assertEquals("POINT_CARD_NOT_ENABLED", json(call(post("/api/partner/points/pos/resolve")
                .content(resolveBody(card.getKeyCode(), s)), reception, 400)).get("errorCode").asText());

        JsonNode cards = json(call(get("/api/app/points/cards"), parent, 200));
        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).get("enabled").asBoolean()).isFalse();
        assertEquals(300, cards.get(0).get("maxDailyLimitPoints").asInt());

        call(put("/api/app/points/cards/" + card.getId()).content("{\"enabled\":true,\"dailyLimitPoints\":301}"), parent, 400);
        call(put("/api/app/points/cards/" + card.getId()).content("{\"enabled\":true,\"dailyLimitPoints\":50}"),
                parentOf(s.complex()), 404);
        call(put("/api/app/points/cards/" + card.getId()).content("{\"enabled\":true,\"dailyLimitPoints\":50}"), parent, 200);

        JsonNode preview = json(call(post("/api/partner/points/pos/resolve")
                .content(resolveBody(card.getKeyCode(), s)), reception, 200));
        assertEquals("Bé Na", preview.get("childName").asText());
        assertEquals(50, preview.get("tokenMaxPoints").asInt());

        charge(reception, s, card.getKeyCode(), s.drink(), 1, 201);              // 30 điểm nạp
        JsonNode gift = charge(reception, s, card.getKeyCode(), s.gift(), 1, 201); // 20 điểm thưởng
        assertEquals("REWARD", gift.get("pointType").asText());
        assertEquals(20, gift.get("bonusPoints").asInt());
        assertEquals("POINT_CARD_LIMIT", charge(reception, s, card.getKeyCode(), s.drink(), 1, 400)
                .get("errorCode").asText());                                       // đã dùng đủ hạn mức 50
        JsonNode after = json(call(get("/api/app/points/cards"), parent, 200));
        assertEquals(50, after.get(0).get("usedTodayPoints").asInt());
        JsonNode walletAfterGift = json(call(get("/api/app/points/wallet"), parent, 200));
        assertEquals(470, walletAfterGift.get("paidBalance").asInt());
        assertEquals(30, walletAfterGift.get("bonusBalance").asInt());

        var wallet = walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(
                s.complex().getId(), PointWalletOwnerType.PARENT, parentId).orElseThrow();
        wallet.setStatus(PointWalletStatus.LOCKED);
        walletRepository.save(wallet);
        assertEquals("POINT_WALLET_LOCKED", json(call(post("/api/partner/points/pos/resolve")
                .content(resolveBody(card.getKeyCode(), s)), reception, 400)).get("errorCode").asText());
        wallet.setStatus(PointWalletStatus.ACTIVE);
        walletRepository.save(wallet);

        call(put("/api/app/points/cards/" + card.getId()).content("{\"enabled\":false,\"dailyLimitPoints\":50}"), parent, 200);
        assertEquals("POINT_CARD_NOT_ENABLED", charge(reception, s, card.getKeyCode(), s.drink(), 1, 400)
                .get("errorCode").asText());
    }

    @Test
    @DisplayName("Trả yêu cầu nạp buổi đã duyệt bằng điểm nạp: cộng buổi, doanh thu ghi một lần, đơn không huỷ được")
    void payApprovedSessionTopUpWithPoints() throws Exception {
        Shop s = shop("PtMpTopup");
        User parent = parentOf(s.complex());
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        topUp(s, parentId);                                                        // 500 nạp + 50 thưởng
        MoovPassKey card = card(s.complex(), parentId, "Bé Na");
        MoovPassTopUpRequest request = topUpRequestRepository.save(MoovPassTopUpRequest.builder()
                .partnerId(s.complex().getId()).moovPassKeyId(card.getId()).parentId(parentId)
                .requestedSessions(4).approvedSessions(4).unitPrice(new BigDecimal("50000"))
                .baseAmount(new BigDecimal("200000")).totalAmount(new BigDecimal("200000")).currencyCode("VND")
                .status(MoovPassTopUpRequestStatus.APPROVED).requestedAt(LocalDateTime.now()).build());

        assertEquals(200, json(call(get("/api/app/points/moovpass-topups/" + request.getId() + "/quote"), parent, 200))
                .get("points").asInt());
        JsonNode paid = json(call(post("/api/app/points/moovpass-topups/" + request.getId() + "/pay"), parent, 200));
        assertEquals(4, paid.get("sessions").asInt());
        assertEquals(300, paid.get("paidBalanceAfter").asInt());

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertEquals(300, wallet.get("paidBalance").asInt());
        assertEquals(50, wallet.get("bonusBalance").asInt());                      // thưởng không đụng tới
        assertEquals(14, keyRepository.findById(card.getId()).orElseThrow().getRemainingSessions());
        assertEquals(MoovPassTopUpRequestStatus.PAID, topUpRequestRepository.findById(request.getId()).orElseThrow().getStatus());

        var sale = revenueRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.MOOVPASS_TOPUP, card.getId());
        assertThat(sale).hasSize(1);
        // §7.17: tiền đã thành doanh thu lúc nạp điểm — dòng bù âm ở root, chứng từ POINTS không tính lại.
        assertThat(revenueRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_SPEND_OFFSET,
                sale.get(0).getId())).singleElement()
                .satisfies(r -> assertThat(r.getGrossAmount()).isEqualByComparingTo(sale.get(0).getGrossAmount().negate()));
        List<Invoice> receipts = invoiceRepository.findByPartnerId(s.complex().getId()).stream()
                .filter(i -> card.getId().equals(i.getMoovPassKeyId())).toList();
        assertThat(receipts).hasSize(1);
        assertEquals(InvoicePaymentMethod.POINTS, receipts.get(0).getPaymentMethod());
        assertThat(invoiceRepository.findConfirmedInRange(List.of(s.complex().getId(), card.getPartnerId()),
                com.moovpark.moovparkbackend.models.enums.InvoiceStatus.CONFIRMED,
                java.time.LocalDateTime.now().minusHours(1), java.time.LocalDateTime.now().plusHours(1)))
                .noneMatch(i -> i.getId().equals(receipts.get(0).getId()));

        assertEquals("POINT_MP_TOPUP_NOT_PAYABLE", json(call(post("/api/app/points/moovpass-topups/" + request.getId() + "/pay"),
                parent, 400)).get("errorCode").asText());
        int orderId = json(call(get("/api/partner/points/orders"), ownerUserOf(s.complex()), 200))
                .get("items").get(0).get("id").asInt();
        assertEquals("POINT_ORDER_NOT_VOIDABLE", json(call(post("/api/partner/points/pos/orders/" + orderId + "/void")
                .content("{\"reason\":\"Thử\"}"), ownerUserOf(s.complex()), 400)).get("errorCode").asText());
    }

    // ─────────────────────────── helpers ───────────────────────────

    private record Shop(Partner complex, int packageId, int drink, int gift) {}

    private Shop shop(String name) throws Exception {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90,\"noPinLimitPoints\":300}"), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201)).get("id").asInt();
        int drink = json(call(post("/api/partner/points/catalog")
                .content("{\"name\":\"Nước cam\",\"category\":\"DRINK\",\"pricePoints\":30}"), owner, 201)).get("id").asInt();
        int gift = json(call(post("/api/partner/points/catalog")
                .content("{\"name\":\"Quà đổi\",\"category\":\"TOY\",\"pricePoints\":20,\"pointType\":\"REWARD\"}"),
                owner, 201)).get("id").asInt();
        return new Shop(complex, pkg, drink, gift);
    }

    private void topUp(Shop s, Integer parentId) throws Exception {
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + parentId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                ownerUserOf(s.complex()), 201);
    }

    private MoovPassKey card(Partner partner, Integer parentId, String childName) {
        return keyRepository.save(MoovPassKey.builder()
                .partnerId(partner.getId()).parentId(parentId).childName(childName)
                .source(MoovPassSource.STANDALONE_PURCHASE).issuePrice(BigDecimal.ZERO)
                .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                .keyCode("MP-" + uid()).generatedAt(LocalDateTime.now())
                .build());
    }

    private static String resolveBody(String code, Shop s) {
        return "{\"token\":\"" + code + "\",\"sellerNodeId\":" + s.complex().getId() + "}";
    }

    private JsonNode charge(User staff, Shop s, String code, int itemId, int qty, int expectedStatus) throws Exception {
        return json(call(post("/api/partner/points/pos/orders").header("Idempotency-Key", "k-" + uid())
                .content("{\"token\":\"" + code + "\",\"sellerNodeId\":" + s.complex().getId()
                        + ",\"items\":[{\"itemId\":" + itemId + ",\"quantity\":" + qty + "}]}"), staff, expectedStatus));
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User as, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(request
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON))
                .andReturn();
        String content = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}
