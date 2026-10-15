package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointBonusLot;
import com.moovpark.moovparkbackend.models.PointPayToken;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import com.moovpark.moovparkbackend.repositories.PointPayTokenRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.services.points.PointBonusExpiryJob;
import com.moovpark.moovparkbackend.services.points.PointBonusExpiryWarningJob;
import com.moovpark.moovparkbackend.services.points.PointBalanceReconciliationJob;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm W3 (docs/WALLET_POINTS_PLAN.md §3.4, §4.2, §5.2, §7.4): QR, trừ điểm, huỷ đơn, sổ doanh thu —
 * qua HTTP thật, JWT thật. Số liệu theo ví dụ §3.4: nạp 500 + 50 thưởng, nước 30, lượt khu cho thuê 100,
 * bánh 40.
 */
class PointRedemptionFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired PointWalletRepository walletRepository;
    @Autowired PointPayTokenRepository tokenRepository;
    @Autowired PointBonusLotRepository lotRepository;
    @Autowired RevenueLedgerRepository revenueRepository;
    @Autowired PointBonusExpiryJob expiryJob;
    @Autowired PointBonusExpiryWarningJob expiryWarningJob;
    @Autowired PointBalanceReconciliationJob reconciliationJob;

    /** {@code RoleAuditTestSupport} mock {@code PlanQuotaValidator} — xem {@code PointTopupFlowIT}. */
    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("CORS: preflight từ admin web cho phép header Idempotency-Key của quầy trừ điểm")
    void preflightAllowsIdempotencyKey() throws Exception {
        MvcResult r = mockMvc.perform(options("/api/partner/points/pos/orders")
                        .header("Origin", "https://admin.moovpark.com")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key"))
                .andReturn();
        assertEquals(200, r.getResponse().getStatus());
        assertThat(r.getResponse().getHeader("Access-Control-Allow-Headers")).containsIgnoringCase("idempotency-key");
    }

    @Test
    @DisplayName("Điểm nạp trả món bán; điểm thưởng chỉ đổi quà; doanh thu đúng người bán, tổng khớp tiền đã thu")
    void workedExampleFromThePlan() throws Exception {
        Shop s = shop("PtEx");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        // Món bán chỉ trừ điểm nạp.
        JsonNode drink = charge(reception, s.complex().getId(), token(parent, 200), "k1-" + uid(), s.drink(), 1, 201);
        assertThat(drink.get("pointType").asText()).isEqualTo("PAID");
        assertThat(drink.get("paidPoints").asInt()).isEqualTo(30);
        assertThat(drink.get("bonusPoints").asInt()).isZero();
        assertThat(drink.get("moneyValue").decimalValue()).isEqualByComparingTo("30000");

        // Lượt RoboKids 100 điểm, chủ khu cho thuê tự trừ: không nhận điểm thưởng.
        String robotToken = token(parent, 200);
        JsonNode preview = json(call(post("/api/partner/points/pos/resolve")
                .content("{\"token\":\"" + robotToken + "\",\"sellerNodeId\":" + s.leased().getId() + "}"),
                ownerUserOf(s.leased()), 200));
        assertThat(preview.get("usablePaidPoints").asInt()).isEqualTo(470);
        assertThat(preview.get("usableBonusPoints").asInt()).isEqualTo(50);
        JsonNode robot = charge(ownerUserOf(s.leased()), s.leased().getId(), robotToken, "k2-" + uid(), s.robot(), 1, 201);
        assertThat(robot.get("paidPoints").asInt()).isEqualTo(100);
        assertThat(robot.get("bonusPoints").asInt()).isZero();

        // Món PAID không tự rơi sang điểm thưởng.
        JsonNode cake = charge(reception, s.complex().getId(), token(parent, 200), "k3-" + uid(), s.cake(), 1, 201);
        assertThat(cake.get("bonusPoints").asInt()).isZero();
        assertThat(cake.get("paidPoints").asInt()).isEqualTo(40);

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("paidBalance").asInt()).isEqualTo(330);
        assertThat(wallet.get("bonusBalance").asInt()).isEqualTo(50);

        RevenueLedger robotRow = revenue(robot.get("id").asInt(), RevenueSourceType.POINT_REDEMPTION);
        assertThat(robotRow.getZoneId()).isEqualTo(s.leased().getId());
        assertThat(robotRow.getCustodianNodeId()).as("tiền nạp nằm ở tổ hợp").isEqualTo(s.complex().getId());
        assertThat(robotRow.getGrossAmount()).isEqualByComparingTo("100000");
        assertThat(robotRow.getComplexNet()).as("hoa hồng 15%").isEqualByComparingTo("15000");
        assertThat(robotRow.getZoneNet()).isEqualByComparingTo("85000");
        RevenueLedger cakeRow = revenue(cake.get("id").asInt(), RevenueSourceType.POINT_REDEMPTION);
        assertThat(cakeRow.getZoneId()).isNull();
        assertThat(cakeRow.getGrossAmount()).isEqualByComparingTo("40000");
        RevenueLedger drinkRow = revenue(drink.get("id").asInt(), RevenueSourceType.POINT_REDEMPTION);
        assertThat(drinkRow.getGrossAmount()).isEqualByComparingTo("30000");

        // §7.17: mỗi dòng bán trả bằng điểm có dòng bù âm ở root — doanh thu đã ghi lúc nạp.
        RevenueLedger robotOffset = revenue(robotRow.getId(), RevenueSourceType.POINT_SPEND_OFFSET);
        assertThat(robotOffset.getZoneId()).isNull();
        assertThat(robotOffset.getGrossAmount()).isEqualByComparingTo("-100000");
        assertThat(revenue(cakeRow.getId(), RevenueSourceType.POINT_SPEND_OFFSET).getGrossAmount())
                .isEqualByComparingTo("-40000");
        // Tổng doanh thu của cây = đúng tiền đã thu lúc nạp; phần của khu vẫn ở dòng bán để đối soát.
        BigDecimal total = revenueRepository.findAll().stream()
                .filter(r -> s.complex().getId().equals(r.getComplexId()))
                .map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(total).isEqualByComparingTo("500000");
    }

    @Test
    @DisplayName("PAID và REWARD không trộn: quà chỉ trừ thưởng, không fallback và không tạo doanh thu")
    void paidAndRewardStaySeparate() throws Exception {
        Shop s = shop("PtTypes");
        User parent = parentOf(s.complex());
        int topupId = topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        JsonNode topupReceipt = json(call(get("/api/app/points/topups/" + topupId + "/receipt"), parent, 200));
        assertThat(topupReceipt.get("receiptNo").asText()).matches("T\\d{2}-\\d{6}");
        assertThat(topupReceipt.get("vatRate").decimalValue()).isEqualByComparingTo("10.00");
        assertThat(topupReceipt.get("vatAmount").decimalValue()).isEqualByComparingTo("45454.55");
        call(get("/api/app/points/topups/" + topupId + "/receipt.pdf"), parent, 200);
        call(post("/api/app/points/topups/" + topupId + "/company-invoice")
                .content("{\"companyName\":\"ACME\",\"taxCode\":\"0123456789\","
                        + "\"address\":\"HCM\",\"email\":\"tax@acme.test\"}"), parent, 200);

        JsonNode gift = charge(reception, s.complex().getId(), token(parent, 100), "gift-" + uid(), s.gift(), 1, 201);
        assertThat(gift.get("pointType").asText()).isEqualTo("REWARD");
        assertThat(gift.get("paidPoints").asInt()).isZero();
        assertThat(gift.get("bonusPoints").asInt()).isEqualTo(20);
        assertThat(gift.get("moneyValue").decimalValue()).isEqualByComparingTo("0");
        assertThat(gift.get("receiptNo").asText()).matches("G\\d{2}-\\d{6}");
        JsonNode giftReceipt = json(call(get("/api/app/points/orders/" + gift.get("id").asInt() + "/receipt"), parent, 200));
        assertThat(giftReceipt.get("kind").asText()).isEqualTo("GIFT");
        assertThat(giftReceipt.get("noteCode").asText()).isEqualTo("PROMOTION_GIFT");
        assertThat(revenueRepository.existsBySourceTypeAndSourceRefId(
                RevenueSourceType.POINT_REDEMPTION, gift.get("id").asInt())).isFalse();

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("paidBalance").asInt()).isEqualTo(500);
        assertThat(wallet.get("bonusBalance").asInt()).isEqualTo(30);

        String giftCsv = call(get("/api/partner/points/gifts/export"), ownerUserOf(s.complex()), 200)
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(giftCsv).contains("reward_sources").contains("TOPUP_BONUS:20").contains("Quà lưu niệm");

        assertThat(error(charge(reception, s.complex().getId(), token(parent, 100), "no-fallback-" + uid(),
                s.gift(), 2, 400))).isEqualTo("POINT_INSUFFICIENT_BALANCE");
        JsonNode mixed = json(call(post("/api/partner/points/pos/orders").header("Idempotency-Key", "mixed-" + uid())
                .content("{\"token\":\"" + token(parent, 100) + "\",\"sellerNodeId\":" + s.complex().getId()
                        + ",\"items\":[{\"itemId\":" + s.drink() + ",\"quantity\":1},{\"itemId\":"
                        + s.gift() + ",\"quantity\":1}]}"), reception, 400));
        assertThat(error(mixed)).isEqualTo("POINT_MIXED_CART");
    }

    @Test
    @DisplayName("QR: dùng 1 lần, hết hạn bị từ chối, vượt trần bị từ chối; bấm lại cùng Idempotency-Key ra đúng 1 đơn")
    void tokenAndIdempotencyRules() throws Exception {
        Shop s = shop("PtTok");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        String t = token(parent, 100);
        String key = "dup-" + uid();
        JsonNode first = charge(reception, s.complex().getId(), t, key, s.drink(), 1, 201);
        JsonNode again = charge(reception, s.complex().getId(), t, key, s.drink(), 1, 201);
        assertThat(again.get("id").asInt()).isEqualTo(first.get("id").asInt());
        assertThat(json(call(get("/api/app/points/wallet"), parent, 200)).get("bonusBalance").asInt()).isEqualTo(50);

        assertThat(error(charge(reception, s.complex().getId(), t, "used-" + uid(), s.drink(), 1, 400)))
                .isEqualTo("POINT_TOKEN_USED");
        assertThat(error(charge(reception, s.complex().getId(), token(parent, 50), "lim-" + uid(), s.drink(), 2, 400)))
                .isEqualTo("POINT_TOKEN_LIMIT");

        String expired = token(parent, 100);
        PointPayToken row = tokenRepository.findByTokenHash(
                com.moovpark.moovparkbackend.services.points.PointRedemptionService.sha256(expired)).orElseThrow();
        row.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        tokenRepository.save(row);
        assertThat(error(charge(reception, s.complex().getId(), expired, "exp-" + uid(), s.drink(), 1, 400)))
                .isEqualTo("POINT_TOKEN_EXPIRED");

        // Món của khu khác không bán ở quầy tổ hợp.
        assertThat(error(charge(reception, s.complex().getId(), token(parent, 200), "x-" + uid(), s.robot(), 1, 400)))
                .isEqualTo("POINT_ITEM_NOT_AT_COUNTER");
    }

    @Test
    @DisplayName("Ai trừ được ở quầy nào: lễ tân gắn khu chỉ quầy khu mình; kế toán, quét cổng không trừ điểm")
    void counterScope() throws Exception {
        Shop s = shop("PtScope");
        User parent = parentOf(s.complex());
        topUp(s, parent);

        User zoneReception = staffOf(s.leased(), StaffRole.RECEPTION);
        charge(zoneReception, s.complex().getId(), token(parent, 100), "z1-" + uid(), s.drink(), 1, 403);
        charge(zoneReception, s.leased().getId(), token(parent, 200), "z2-" + uid(), s.robot(), 1, 201);
        charge(staffOf(s.complex(), StaffRole.ACCOUNTANT), s.complex().getId(), token(parent, 100), "a-" + uid(),
                s.drink(), 1, 403);
        charge(staffOf(s.complex(), StaffRole.GATE_SCANNER), s.complex().getId(), token(parent, 100), "g-" + uid(),
                s.drink(), 1, 403);
        charge(ownerUserOf(s.leased()), s.complex().getId(), token(parent, 100), "lo-" + uid(), s.drink(), 1, 403);
        // QR của tổ hợp khác: như QR không tồn tại.
        Shop other = shop("PtOther");
        assertThat(error(charge(staffOf(other.complex(), StaffRole.RECEPTION), other.complex().getId(),
                token(parent, 100), "o-" + uid(), other.drink(), 1, 400))).isEqualTo("POINT_TOKEN_INVALID");
    }

    @Test
    @DisplayName("Ca + báo cáo bán hàng (§7.18): chốt ca có món đã bán, lịch sử ca theo ngày, admin xem theo ngày / món / nhân viên")
    void shiftHistoryAndSalesReport() throws Exception {
        Shop s = shop("PtRep");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User cashier = staffOf(s.complex(), StaffRole.CASHIER);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);

        charge(cashier, s.complex().getId(), token(parent, 200), "r1-" + uid(), s.cake(), 2, 201);
        JsonNode mistake = charge(cashier, s.complex().getId(), token(parent, 200), "r2-" + uid(), s.drink(), 1, 201);
        call(post("/api/partner/points/pos/orders/" + mistake.get("id").asInt() + "/void")
                .content("{\"reason\":\"Nhầm\"}"), cashier, 200);
        charge(ownerUserOf(s.leased()), s.leased().getId(), token(parent, 200), "r4-" + uid(), s.robot(), 1, 201);

        JsonNode shift = json(call(get("/api/partner/points/pos/shift-summary"), cashier, 200));
        assertThat(shift.get("orderCount").asInt()).isEqualTo(1);
        assertThat(shift.get("voidedCount").asInt()).isEqualTo(1);
        assertThat(shift.get("items")).hasSize(1);
        assertThat(shift.get("items").get(0).get("quantity").asInt()).isEqualTo(2);
        assertThat(shift.get("firstOrderAt").isNull()).isFalse();
        assertThat(shift.get("lastOrderAt").isNull()).isFalse();

        JsonNode history = json(call(get("/api/partner/points/pos/shift-history"), cashier, 200));
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("orderCount").asInt()).isEqualTo(1);
        assertThat(history.get(0).get("voidedCount").asInt()).isEqualTo(1);
        assertThat(json(call(get("/api/partner/points/pos/shift-history?days=7"), reception, 200))).isEmpty();

        // Admin: chủ + kế toán thấy cả tổ hợp; chủ khu chỉ khu mình; lễ tân, thu ngân không có quyền.
        JsonNode all = json(call(get("/api/partner/points/reports/sales"), ownerUserOf(s.complex()), 200));
        assertThat(all.get("orderCount").asInt()).isEqualTo(2);
        assertThat(all.get("voidedCount").asInt()).isEqualTo(1);
        assertThat(all.get("byItem")).hasSize(2);
        assertThat(all.get("byDay")).hasSize(1);
        JsonNode cashierRow = null;
        for (JsonNode row : all.get("byStaff")) {
            if (row.get("userId").asInt() == cashier.getId()) cashierRow = row;
        }
        assertThat(cashierRow).isNotNull();
        assertThat(cashierRow.get("voidedCount").asInt()).isEqualTo(1);
        assertThat(cashierRow.get("orderCount").asInt()).isEqualTo(1);
        assertThat(json(call(get("/api/partner/points/reports/sales?sellerNodeId=" + s.leased().getId()),
                staffOf(s.complex(), StaffRole.ACCOUNTANT), 200)).get("orderCount").asInt()).isEqualTo(1);
        JsonNode zone = json(call(get("/api/partner/points/reports/sales"), ownerUserOf(s.leased()), 200));
        assertThat(zone.get("orderCount").asInt()).isEqualTo(1);
        assertThat(zone.get("byItem")).hasSize(1);
        call(get("/api/partner/points/reports/sales"), reception, 403);
        call(get("/api/partner/points/reports/sales"), cashier, 403);

        // Chi tiết một nhân viên: ngày, món, đơn (kể cả đơn huỷ); chủ khu không thấy đơn của khu khác.
        String staffUrl = "/api/partner/points/reports/staff/" + cashier.getId();
        JsonNode one = json(call(get(staffUrl), ownerUserOf(s.complex()), 200));
        assertThat(one.get("name").asText()).isNotBlank();
        assertThat(one.get("orderCount").asInt()).isEqualTo(1);
        assertThat(one.get("voidedCount").asInt()).isEqualTo(1);
        assertThat(one.get("byDay")).hasSize(1);
        assertThat(one.get("byItem")).hasSize(1);
        assertThat(one.get("orders")).hasSize(2);
        JsonNode otherZone = json(call(get(staffUrl), ownerUserOf(s.leased()), 200));
        assertThat(otherZone.get("orderCount").asInt()).isZero();
        assertThat(otherZone.get("name").isNull()).isTrue();
        assertThat(otherZone.get("orders")).isEmpty();
        assertThat(json(call(get("/api/partner/points/reports/staff/999999"), ownerUserOf(s.complex()), 200))
                .get("orders")).isEmpty();
        call(get(staffUrl), reception, 403);
        call(get(staffUrl), cashier, 403);

        // Danh sách đơn có tên nhân viên và lọc theo nhân viên.
        JsonNode byStaff = json(call(get("/api/partner/points/orders?staffUserId=" + cashier.getId()),
                ownerUserOf(s.complex()), 200));
        assertThat(byStaff.get("total").asInt()).isEqualTo(2);
        assertThat(byStaff.get("items").get(0).get("staffName").asText()).isNotBlank();
        assertThat(json(call(get("/api/partner/points/orders"), ownerUserOf(s.complex()), 200)).get("total").asInt())
                .isEqualTo(3);
    }

    @Test
    @DisplayName("Thu ngân (V42): trừ điểm + huỷ đơn của mình trong quầy được giao; không nạp điểm, không xem ví khách")
    void cashierRules() throws Exception {
        Shop s = shop("PtCash");
        User parent = parentOf(s.complex());
        topUp(s, parent);

        User cashier = staffOf(s.complex(), StaffRole.CASHIER);
        JsonNode order = charge(cashier, s.complex().getId(), token(parent, 200), "c1-" + uid(), s.cake(), 1, 201);
        String voidUrl = "/api/partner/points/pos/orders/" + order.get("id").asInt() + "/void";
        call(post(voidUrl).content("{\"reason\":\"Bấm nhầm\"}"), staffOf(s.complex(), StaffRole.CASHIER), 403);
        assertThat(json(call(post(voidUrl).content("{\"reason\":\"Bấm nhầm\"}"), cashier, 200)).get("status").asText())
                .isEqualTo("VOIDED");
        call(get("/api/partner/points/pos/shift-summary"), cashier, 200);

        // Phạm vi quầy: thu ngân gắn khu chỉ trừ ở quầy của khu mình.
        User zoneCashier = staffOf(s.leased(), StaffRole.CASHIER);
        charge(zoneCashier, s.complex().getId(), token(parent, 100), "c2-" + uid(), s.drink(), 1, 403);
        charge(zoneCashier, s.leased().getId(), token(parent, 200), "c3-" + uid(), s.robot(), 1, 201);

        // Đọc đủ để dựng màn quầy: chương trình + danh mục. Gói nạp, ví khách, đơn, báo cáo: không.
        call(get("/api/partner/points/program"), cashier, 200);
        call(get("/api/partner/points/catalog"), cashier, 200);
        // Danh sách khu để chọn quầy (thu ngân gắn tổ hợp thấy mọi khu; gắn khu chỉ thấy khu mình).
        call(get("/api/partners/zones"), cashier, 200);
        call(get("/api/partners/zones"), zoneCashier, 200);
        call(get("/api/partner/points/packages"), cashier, 403);
        call(get("/api/partner/points/customers?q=abc"), cashier, 403);
        call(get("/api/partner/points/orders"), cashier, 403);
        call(get("/api/partner/points/reports/summary"), cashier, 403);
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":1,\"packageId\":1,"
                + "\"paymentMethod\":\"CASH\",\"requestKey\":\"cashier-" + uid() + "\"}"), cashier, 403);
        // Ghi cấu hình vẫn chỉ tài khoản chủ.
        call(put("/api/partner/points/program").content("{}"), cashier, 403);
    }

    @Test
    @DisplayName("Huỷ đơn: lễ tân huỷ đơn của mình; thưởng về đúng lô cũ, doanh thu đảo; người khác bị chặn, kế toán hoàn được")
    void voidRules() throws Exception {
        Shop s = shop("PtVoid");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);
        Integer walletId = json(call(get("/api/app/points/wallet"), parent, 200)).get("walletId").asInt();
        LocalDateTime lotExpiry = openLot(walletId).getExpiresAt();

        JsonNode cake = charge(reception, s.complex().getId(), token(parent, 200), "v1-" + uid(), s.cake(), 2, 201);
        assertThat(cake.get("bonusPoints").asInt()).isZero();
        assertThat(cake.get("paidPoints").asInt()).isEqualTo(80);
        String voidUrl = "/api/partner/points/pos/orders/" + cake.get("id").asInt() + "/void";

        call(post(voidUrl).content("{\"reason\":\"Bấm nhầm\"}"), staffOf(s.complex(), StaffRole.RECEPTION), 403);
        JsonNode voided = json(call(post(voidUrl).content("{\"reason\":\"Bấm nhầm\"}"), reception, 200));
        assertThat(voided.get("status").asText()).isEqualTo("VOIDED");
        call(post(voidUrl).content("{\"reason\":\"Lần hai\"}"), reception, 200);

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("paidBalance").asInt()).isEqualTo(500);
        assertThat(wallet.get("bonusBalance").asInt()).isEqualTo(50);
        assertThat(openLot(walletId).getExpiresAt()).as("không gia hạn điểm thưởng").isEqualTo(lotExpiry);
        RevenueLedger reversal = revenue(cake.get("id").asInt(), RevenueSourceType.POINT_REDEMPTION_REVERSAL);
        assertThat(reversal.getGrossAmount()).isEqualByComparingTo("-80000");
        RevenueLedger cakeRow = revenue(cake.get("id").asInt(), RevenueSourceType.POINT_REDEMPTION);
        assertThat(revenue(cakeRow.getId(), RevenueSourceType.POINT_SPEND_OFFSET_REVERSAL).getGrossAmount())
                .as("đảo cả dòng bù").isEqualByComparingTo("80000");

        JsonNode robot = charge(ownerUserOf(s.leased()), s.leased().getId(), token(parent, 200), "v2-" + uid(),
                s.robot(), 1, 201);
        call(post("/api/partner/points/pos/orders/" + robot.get("id").asInt() + "/void")
                .content("{\"reason\":\"Khách trả lại\"}"), staffOf(s.complex(), StaffRole.ACCOUNTANT), 200);
        assertThat(json(call(get("/api/app/points/wallet"), parent, 200)).get("paidBalance").asInt()).isEqualTo(500);

        JsonNode shift = json(call(get("/api/partner/points/pos/shift-summary"), reception, 200));
        assertThat(shift.get("orderCount").asInt()).isZero();
        assertThat(shift.get("voidedCount").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("Huỷ đơn không trả lại điểm thưởng thuộc lần nạp đã bị huỷ")
    void voidOrderDoesNotRestoreBonusFromVoidedTopup() throws Exception {
        Shop s = shop("PtVoidLot");
        User parent = parentOf(s.complex());
        int topupId = topUp(s, parent);
        User reception = staffOf(s.complex(), StaffRole.RECEPTION);
        JsonNode order = charge(reception, s.complex().getId(), token(parent, 100),
                "void-lot-" + uid(), s.gift(), 1, 201);

        call(post("/api/partner/points/topups/" + topupId + "/void")
                .content("{\"reason\":\"Nạp nhầm\"}"), ownerUserOf(s.complex()), 200);
        call(post("/api/partner/points/pos/orders/" + order.get("id").asInt() + "/void")
                .content("{\"reason\":\"Huỷ món sau khi huỷ lần nạp\"}"), reception, 200);

        JsonNode wallet = json(call(get("/api/app/points/wallet"), parent, 200));
        assertThat(wallet.get("paidBalance").asInt()).isZero();
        assertThat(wallet.get("bonusBalance").asInt()).isZero();
    }

    @Test
    @DisplayName("PIN: QR trên trần không-PIN cần PIN; sai 5 lần thì khoá, kể cả PIN đúng")
    void pinRules() throws Exception {
        Shop s = shop("PtPin");
        User teacher = teacherOf(s.complex());
        topUp(s, teacher);

        assertThat(error(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":400}"), teacher, 400)))
                .isEqualTo("POINT_PIN_NOT_SET");
        call(put("/api/app/points/pin").content("{\"newPin\":\"2468\"}"), teacher, 200);
        assertThat(json(call(get("/api/app/points/pin"), teacher, 200)).get("pinSet").asBoolean()).isTrue();
        call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":400,\"pin\":\"2468\"}"), teacher, 201);
        call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":300}"), teacher, 201);
        call(put("/api/app/points/pin").content("{\"newPin\":\"1357\"}"), teacher, 400);

        for (int i = 0; i < 5; i++) {
            call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":400,\"pin\":\"0000\"}"), teacher, 400);
        }
        assertThat(error(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":400,\"pin\":\"2468\"}"),
                teacher, 400))).isEqualTo("POINT_PIN_LOCKED");
    }

    @Test
    @DisplayName("Job hết hạn dọn lô thưởng quá hạn của ví không ai chạm; app thấy lịch sử và danh mục")
    void expiryJobAndAppViews() throws Exception {
        Shop s = shop("PtExp");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        Integer walletId = json(call(get("/api/app/points/wallet"), parent, 200)).get("walletId").asInt();
        PointBonusLot lot = openLot(walletId);
        lot.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        lotRepository.save(lot);

        expiryJob.run();

        assertThat(walletRepository.findById(walletId).orElseThrow().getBonusBalance()).isZero();
        JsonNode ledger = json(call(get("/api/app/points/ledger"), parent, 200));
        assertThat(ledger.get(0).get("type").asText()).isEqualTo("BONUS_EXPIRE");
        JsonNode catalog = json(call(get("/api/app/points/catalog"), parent, 200));
        assertThat(catalog).hasSize(4);
        for (JsonNode item : catalog) {
            if (item.get("sellerNodeId").asInt() == s.leased().getId()) {
                assertThat(item.get("pointType").asText()).isEqualTo("PAID");
            }
        }
    }

    @Test
    @DisplayName("App thấy lô thưởng còn hạn; job báo trước hạn gửi một lần cho mỗi lô")
    void bonusLotsAndExpiryWarning() throws Exception {
        Shop s = shop("PtWarn");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        Integer walletId = json(call(get("/api/app/points/wallet"), parent, 200)).get("walletId").asInt();

        JsonNode lots = json(call(get("/api/app/points/bonus-lots"), parent, 200));
        assertThat(lots).hasSize(1);
        assertEquals(50, lots.get(0).get("remainingPoints").asInt());

        // 90 ngày còn xa: chưa báo.
        expiryWarningJob.run();
        assertThat(openLot(walletId).getExpiryWarnedAt()).isNull();

        PointBonusLot lot = openLot(walletId);
        lot.setExpiresAt(LocalDateTime.now().plusDays(3));
        lotRepository.save(lot);
        expiryWarningJob.run();
        expiryWarningJob.run();

        assertThat(openLot(walletId).getExpiryWarnedAt()).isNotNull();
        long warnings = notificationRepository.findAll().stream()
                .filter(n -> parent.getId().equals(n.getRecipientUserId()))
                .filter(n -> "Điểm thưởng sắp hết hạn".equals(n.getTitle()))
                .count();
        assertEquals(1, warnings);
    }

    @Test
    @DisplayName("Quầy huỷ đơn: khách nhận thông báo hoàn điểm; job đối soát thấy ví khớp, sửa tay lệch thì báo")
    void voidNoticeAndReconciliation() throws Exception {
        Shop s = shop("PtVoidRec");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        Integer walletId = json(call(get("/api/app/points/wallet"), parent, 200)).get("walletId").asInt();
        User owner = ownerUserOf(s.complex());
        int orderId = charge(owner, s.complex().getId(), token(parent, 100), "k-" + uid(), s.drink(), 1, 201)
                .get("id").asInt();
        call(post("/api/partner/points/pos/orders/" + orderId + "/void").content("{\"reason\":\"Nhầm món\"}"), owner, 200);

        assertThat(notificationRepository.findAll().stream()
                .filter(n -> parent.getId().equals(n.getRecipientUserId()))
                .filter(n -> "Đơn điểm đã huỷ".equals(n.getTitle()))
                .count()).isEqualTo(1);

        assertThat(reconciliationJob.run()).doesNotContain(walletId);
        PointWallet w = walletRepository.findById(walletId).orElseThrow();
        w.setPaidBalance(w.getPaidBalance() + 1);
        walletRepository.save(w);
        assertThat(reconciliationJob.run()).contains(walletId);
    }

    // ─────────────────────────── helpers ───────────────────────────

    /** Tổ hợp có chương trình (trần không-PIN 300), gói 500 + 50, quầy nước / bánh và khu cho thuê 15%. */
    private record Shop(Partner complex, Partner leased, int packageId, int drink, int cake, int robot, int gift) {}

    private Shop shop(String name) throws Exception {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90,\"noPinLimitPoints\":300,\"topupVatRate\":10}"), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201)).get("id").asInt();

        Partner leased = branchOf(complex, "RoboKids");
        leased.setOperatedBy(OperatedBy.THIRD_PARTY);
        leased.setCommissionPercent(new BigDecimal("15"));
        leased = partnerRepository.save(leased);

        int drink = item(owner, null, "Nước cam", "DRINK", 30);
        int cake = item(owner, null, "Bánh", "FOOD", 40);
        int robot = item(ownerUserOf(leased), null, "Lượt RoboKids", "PLAY", 100);
        int gift = item(owner, null, "Quà lưu niệm", "OTHER", 20, "REWARD");
        return new Shop(complex, leased, pkg, drink, cake, robot, gift);
    }

    private int item(User as, Integer sellerNodeId, String name, String category, int points) throws Exception {
        return item(as, sellerNodeId, name, category, points, "PAID");
    }

    private int item(User as, Integer sellerNodeId, String name, String category, int points, String pointType) throws Exception {
        return json(call(post("/api/partner/points/catalog").content("{"
                + (sellerNodeId != null ? "\"sellerNodeId\":" + sellerNodeId + "," : "")
                + "\"name\":\"" + name + "\",\"category\":\"" + category + "\",\"pricePoints\":" + points
                + ",\"pointType\":\"" + pointType + "\"}"),
                as, 201)).get("id").asInt();
    }

    /** Nạp gói 500 + 50 tại quầy cho phụ huynh / giáo viên đang dùng {@code customer}. */
    private int topUp(Shop s, User customer) throws Exception {
        boolean teacher = customer.getRoles().contains(UserRole.TEACHER);
        Integer ownerId = teacher ? teacherIdOf(customer)
                : parentRepository.findByUserId(customer.getId()).orElseThrow().getId();
        return json(call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"" + (teacher ? "TEACHER" : "PARENT")
                + "\",\"ownerId\":" + ownerId + ",\"packageId\":" + s.packageId()
                + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"), ownerUserOf(s.complex()), 201))
                .get("id").asInt();
    }

    private String token(User customer, int maxPoints) throws Exception {
        return json(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":" + maxPoints + "}"), customer, 201))
                .get("token").asText();
    }

    private JsonNode charge(User staff, Integer sellerNodeId, String token, String key, int itemId, int qty,
                            int expectedStatus) throws Exception {
        return json(call(post("/api/partner/points/pos/orders").header("Idempotency-Key", key)
                .content("{\"token\":\"" + token + "\",\"sellerNodeId\":" + sellerNodeId
                        + ",\"items\":[{\"itemId\":" + itemId + ",\"quantity\":" + qty + "}]}"), staff, expectedStatus));
    }

    private PointBonusLot openLot(Integer walletId) {
        List<PointBonusLot> lots = lotRepository.findByWalletIdAndRemainingPointsGreaterThanOrderByExpiresAtAscIdAsc(walletId, 0);
        assertThat(lots).hasSize(1);
        return lots.get(0);
    }

    private RevenueLedger revenue(int orderId, RevenueSourceType type) {
        List<RevenueLedger> rows = revenueRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(type, orderId);
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private static String error(JsonNode body) {
        return body.get("errorCode").asText();
    }

    private String error(MvcResult result) throws Exception {
        return error(json(result));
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
