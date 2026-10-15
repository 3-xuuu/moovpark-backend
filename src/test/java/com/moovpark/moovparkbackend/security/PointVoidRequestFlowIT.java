package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Đợt E (docs/WALLET_RECEIPTS_VAT_PLAN.md): huỷ đơn điểm quá 15 phút phải qua yêu cầu — thu ngân gửi, quản lý duyệt.
 */
class PointVoidRequestFlowIT extends PointFlowTestSupport {

    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("Thu ngân gửi yêu cầu sau 15 phút → từ chối giữ nguyên đơn → duyệt hoàn điểm + kho; quyền và trùng lặp bị chặn")
    void requestRejectApproveFlow() throws Exception {
        Shop s = shop("VoidReq");
        User owner = ownerUserOf(s.complex());
        User cashier = staffOf(s.complex(), StaffRole.CASHIER);
        User accountant = staffOf(s.complex(), StaffRole.ACCOUNTANT);
        User parent = parentOf(s.complex());
        topUp(s, parent);
        int cake = item(owner, "Bánh", 40, "\"trackStock\":true");
        call(post("/api/partner/points/catalog/" + cake + "/stock").content("{\"quantityDelta\":5,\"note\":\"Nhập\"}"), owner, 200);

        int orderId = charge(cashier, s.complex().getId(), token(parent, 200), "vr-" + uid(), cake, 2).get("id").asInt();
        assertThat(paidBalance(parent)).isEqualTo(420);
        String requestUrl = "/api/partner/points/pos/orders/" + orderId + "/void-requests";
        String reason = "{\"reason\":\"Khách trả lại món\"}";

        // Còn trong 15 phút: tự huỷ trực tiếp, không cần xin.
        assertThat(error(call(post(requestUrl).content(reason), cashier, 400))).isEqualTo("POINT_VOID_DIRECT_ALLOWED");

        ageOrder(orderId, 20);
        String voidUrl = "/api/partner/points/pos/orders/" + orderId + "/void";
        call(post(voidUrl).content("{\"reason\":\"Quá giờ\"}"), cashier, 403);
        // Chủ / kế toán huỷ thẳng được nên không cần yêu cầu; thu ngân khác không xin hộ được.
        assertThat(error(call(post(requestUrl).content(reason), owner, 400))).isEqualTo("POINT_VOID_DIRECT_ALLOWED");
        call(post(requestUrl).content(reason), staffOf(s.complex(), StaffRole.CASHIER), 403);
        call(post(requestUrl).content("{\"reason\":\" \"}"), cashier, 400);

        JsonNode req = json(call(post(requestUrl).content(reason), cashier, 201));
        int requestId = req.get("id").asInt();
        assertThat(req.get("status").asText()).isEqualTo("PENDING");
        assertThat(req.get("receiptNo").asText()).matches("S\\d{2}-\\d{6}");
        assertThat(error(call(post(requestUrl).content(reason), cashier, 400))).isEqualTo("POINT_VOID_REQUEST_EXISTS");
        assertThat(notices(owner, "Có yêu cầu huỷ đơn điểm chờ duyệt")).isEqualTo(1);

        // Thu ngân không xem hàng chờ duyệt, nhưng thấy yêu cầu của mình.
        call(get("/api/partner/points/void-requests"), cashier, 403);
        assertThat(json(call(get("/api/partner/points/pos/void-requests/mine"), cashier, 200))).hasSize(1);
        assertThat(json(call(get("/api/partner/points/void-requests?status=PENDING"), owner, 200))).hasSize(1);

        // Từ chối: bắt buộc ghi chú, thu ngân không tự duyệt, đơn giữ nguyên.
        String decide = "/api/partner/points/void-requests/" + requestId;
        assertThat(error(call(post(decide + "/reject").content("{}"), owner, 400))).isEqualTo("POINT_VOID_NOTE_REQUIRED");
        call(post(decide + "/approve").content("{}"), cashier, 403);
        JsonNode rejected = json(call(post(decide + "/reject").content("{\"note\":\"Đã giao món\"}"), owner, 200));
        assertThat(rejected.get("status").asText()).isEqualTo("REJECTED");
        assertThat(rejected.get("decisionNote").asText()).isEqualTo("Đã giao món");
        assertThat(paidBalance(parent)).isEqualTo(420);
        assertThat(notices(cashier, "Yêu cầu huỷ đơn điểm bị từ chối")).isEqualTo(1);
        assertThat(error(call(post(decide + "/approve").content("{}"), owner, 400))).isEqualTo("POINT_VOID_REQUEST_DECIDED");

        // Gửi lại được sau khi bị từ chối; kế toán duyệt → hoàn điểm + kho, thu ngân được báo.
        int second = json(call(post(requestUrl).content(reason), cashier, 201)).get("id").asInt();
        JsonNode approved = json(call(post("/api/partner/points/void-requests/" + second + "/approve")
                .content("{\"note\":\"OK\"}"), accountant, 200));
        assertThat(approved.get("status").asText()).isEqualTo("APPROVED");
        assertThat(approved.get("orderStatus").asText()).isEqualTo("VOIDED");
        assertThat(paidBalance(parent)).isEqualTo(500);
        assertThat(json(call(get("/api/partner/points/catalog"), owner, 200)).findValues("stockQty").get(0).asInt())
                .as("kho hoàn về 5").isEqualTo(5);
        assertThat(notices(cashier, "Yêu cầu huỷ đơn điểm đã được duyệt")).isEqualTo(1);
        assertThat(error(call(post(requestUrl).content(reason), cashier, 400))).isEqualTo("POINT_ORDER_ALREADY_VOIDED");
    }

    @Test
    @DisplayName("Chủ khu cho thuê chỉ thấy và duyệt yêu cầu của khu mình, kể cả đơn quá 15 phút")
    void zoneOwnerScope() throws Exception {
        Shop s = shop("VoidZone");
        User owner = ownerUserOf(s.complex());
        User zoneOwner = ownerUserOf(s.leased());
        User cashier = staffOf(s.complex(), StaffRole.CASHIER);
        User parent = parentOf(s.complex());
        topUp(s, parent);
        int cake = item(owner, "Bánh", 40, "");
        int robot = json(call(post("/api/partner/points/catalog").content(itemJson("Lượt", 100,
                "\"sellerNodeId\":" + s.leased().getId())), zoneOwner, 201)).get("id").asInt();

        int complexOrder = charge(cashier, s.complex().getId(), token(parent, 200), "z1-" + uid(), cake, 1).get("id").asInt();
        int zoneOrder = charge(zoneOwner, s.leased().getId(), token(parent, 200), "z2-" + uid(), robot, 1).get("id").asInt();
        ageOrder(complexOrder, 30);
        ageOrder(zoneOrder, 30);

        // Chủ khu tự xin cho đơn khu mình (quá 15 phút), thu ngân tổ hợp xin cho đơn tổ hợp.
        int zoneReq = json(call(post("/api/partner/points/pos/orders/" + zoneOrder + "/void-requests")
                .content("{\"reason\":\"Khách bỏ\"}"), zoneOwner, 201)).get("id").asInt();
        int complexReq = json(call(post("/api/partner/points/pos/orders/" + complexOrder + "/void-requests")
                .content("{\"reason\":\"Nhầm\"}"), cashier, 201)).get("id").asInt();

        JsonNode zoneList = json(call(get("/api/partner/points/void-requests"), zoneOwner, 200));
        assertThat(zoneList).hasSize(1);
        assertThat(zoneList.get(0).get("id").asInt()).isEqualTo(zoneReq);
        assertThat(json(call(get("/api/partner/points/void-requests"), owner, 200))).hasSize(2);

        call(post("/api/partner/points/void-requests/" + complexReq + "/approve").content("{}"), zoneOwner, 403);
        call(post("/api/partner/points/void-requests/" + zoneReq + "/approve").content("{}"), zoneOwner, 200);
        assertThat(paidBalance(parent)).as("chỉ đơn khu được hoàn").isEqualTo(500 - 40);
    }

    // ─────────────────────────── helpers ───────────────────────────

    /** Lùi giờ tạo đơn — `created_at` không sửa được qua JPA (updatable=false). */
    private void ageOrder(int orderId, int minutes) {
        jdbc.update("UPDATE point_orders SET created_at = created_at - (? * INTERVAL '1 minute') WHERE id = ?", minutes, orderId);
    }

    private long notices(User recipient, String title) {
        return notificationRepository.findAll().stream()
                .filter(n -> recipient.getId().equals(n.getRecipientUserId()))
                .filter(n -> title.equals(n.getTitle()))
                .count();
    }

    private JsonNode charge(User staff, Integer sellerNodeId, String token, String key, int itemId, int qty) throws Exception {
        return json(call(post("/api/partner/points/pos/orders").header("Idempotency-Key", key)
                .content("{\"token\":\"" + token + "\",\"sellerNodeId\":" + sellerNodeId
                        + ",\"items\":[{\"itemId\":" + itemId + ",\"quantity\":" + qty + "}]}"), staff, 201));
    }
}
