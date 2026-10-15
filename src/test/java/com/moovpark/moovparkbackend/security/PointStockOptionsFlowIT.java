package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Đợt D của docs/WALLET_RECEIPTS_VAT_PLAN.md: kho, mã vạch / SKU, size / topping, ghi chú món — qua HTTP thật,
 * JWT thật, Postgres nhúng chạy đúng migration V80.
 */
class PointStockOptionsFlowIT extends RoleAuditTestSupport {

    /** Size bắt buộc (M +0, L +10) và topping tối đa 2 (trân châu +5, thạch +5). */
    private static final String MILK_TEA_OPTIONS = "[{\"id\":\"size\",\"name\":\"Size\",\"required\":true,\"maxSelect\":1,"
            + "\"choices\":[{\"id\":\"M\",\"name\":\"M\",\"extraPoints\":0},{\"id\":\"L\",\"name\":\"L\",\"extraPoints\":10}]},"
            + "{\"id\":\"topping\",\"name\":\"Topping\",\"required\":false,\"maxSelect\":2,"
            + "\"choices\":[{\"id\":\"pearl\",\"name\":\"Trân châu\",\"extraPoints\":5},"
            + "{\"id\":\"jelly\",\"name\":\"Thạch\",\"extraPoints\":5},{\"id\":\"foam\",\"name\":\"Kem\",\"extraPoints\":8}]}]";

    @Autowired ObjectMapper objectMapper;

    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Size / topping: máy chủ tự cộng điểm, lưu snapshot + ghi chú; thiếu nhóm bắt buộc, lựa chọn lạ, quá maxSelect bị chặn")
    void optionsPriceSnapshotAndValidation() throws Exception {
        Shop s = shop("OptPrice");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User owner = ownerUserOf(s.complex());
        int tea = item(owner, "Trà sữa", 30, "\"optionGroups\":" + MILK_TEA_OPTIONS);

        // 30 + L(10) + trân châu(5) + thạch(5) = 50 / ly, 2 ly = 100. Client KHÔNG gửi được số điểm.
        JsonNode order = charge(owner, s.complex().getId(), token(parent, 200), "o1-" + uid(),
                line(tea, 2, "{\"size\":[\"L\"],\"topping\":[\"pearl\",\"jelly\"]}", "ít đá"), 201);
        assertThat(order.get("totalPoints").asInt()).isEqualTo(100);
        JsonNode orderLine = order.get("items").get(0);
        assertThat(orderLine.get("unitPoints").asInt()).isEqualTo(50);
        assertThat(orderLine.get("note").asText()).isEqualTo("ít đá");
        assertThat(orderLine.get("options")).hasSize(2);
        assertThat(orderLine.get("options").get(0).get("choices").get(0).get("name").asText()).isEqualTo("L");

        // Bảng kê đơn xuất tuỳ chọn + ghi chú của từng dòng để kế toán đối chiếu.
        String csv = call(get("/api/partner/points/orders/export"), owner, 200).getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("\"Size: L | Topping: Trân châu, Thạch\"").contains("\"ít đá\"");

        // Sửa giá topping sau đó không đổi đơn đã bán (snapshot).
        JsonNode edited = editOptions(owner, tea, MILK_TEA_OPTIONS.replace("\"extraPoints\":10", "\"extraPoints\":99"));
        assertThat(edited.get("optionGroups").get(0).get("choices").get(1).get("extraPoints").asInt()).isEqualTo(99);
        JsonNode receipt = json(call(get("/api/partner/points/pos/orders/" + order.get("id").asInt() + "/receipt"), owner, 200));
        JsonNode receiptLine = receipt.get("lines").get(0);
        assertThat(receiptLine.get("unitPoints").asInt()).isEqualTo(50);
        assertThat(receiptLine.get("options").get(0).asText()).isEqualTo("Size: L");
        assertThat(receiptLine.get("options").get(1).asText()).isEqualTo("Topping: Trân châu, Thạch");
        assertThat(receiptLine.get("note").asText()).isEqualTo("ít đá");

        // Dùng bảng giá mới: 30 + 99 = 129.
        JsonNode repriced = charge(owner, s.complex().getId(), token(parent, 300), "o2-" + uid(),
                line(tea, 1, "{\"size\":[\"L\"]}", null), 201);
        assertThat(repriced.get("totalPoints").asInt()).isEqualTo(129);

        String t = token(parent, 100);
        assertThat(error(charge(owner, s.complex().getId(), t, "r1-" + uid(), line(tea, 1, null, null), 400)))
                .as("thiếu size bắt buộc").isEqualTo("POINT_OPTIONS_REQUIRED");
        assertThat(error(charge(owner, s.complex().getId(), t, "r2-" + uid(),
                line(tea, 1, "{\"size\":[\"XXL\"]}", null), 400))).as("lựa chọn lạ").isEqualTo("POINT_OPTIONS_INVALID");
        assertThat(error(charge(owner, s.complex().getId(), t, "r3-" + uid(),
                line(tea, 1, "{\"size\":[\"M\"],\"topping\":[\"pearl\",\"jelly\",\"foam\"]}", null), 400)))
                .as("quá maxSelect").isEqualTo("POINT_OPTIONS_INVALID");
        assertThat(error(charge(owner, s.complex().getId(), t, "r4-" + uid(),
                line(tea, 1, "{\"size\":[\"M\"],\"topping\":[\"pearl\",\"pearl\"]}", null), 400)))
                .as("lặp lựa chọn").isEqualTo("POINT_OPTIONS_INVALID");
        assertThat(error(charge(owner, s.complex().getId(), t, "r5-" + uid(),
                line(tea, 1, "{\"sugar\":[\"50\"]}", null), 400))).as("nhóm lạ").isEqualTo("POINT_OPTIONS_INVALID");

        // Món không có nhóm tuỳ chọn mà client vẫn gửi → từ chối (client lệch bản danh mục).
        int plain = item(owner, "Bánh", 40, "");
        assertThat(error(charge(owner, s.complex().getId(), t, "r6-" + uid(),
                line(plain, 1, "{\"size\":[\"L\"]}", null), 400))).isEqualTo("POINT_OPTIONS_INVALID");

        // Danh mục sai (điểm cộng âm) → chặn ngay lúc lưu món, không để lọt tới lúc bán.
        assertThat(error(call(post("/api/partner/points/catalog").content(itemJson("Hỏng", 10,
                "\"optionGroups\":[{\"id\":\"g\",\"name\":\"G\",\"maxSelect\":1,\"choices\":"
                        + "[{\"id\":\"c\",\"name\":\"C\",\"extraPoints\":-5}]}]")), owner, 400)))
                .isEqualTo("POINT_OPTIONS_INVALID");
    }

    @Test
    @DisplayName("Kho: nhập → bán trừ kho + sổ SALE → hết hàng chặn và rollback cả điểm → huỷ hoàn kho đúng 1 lần")
    void stockSaleVoidAndRollback() throws Exception {
        Shop s = shop("Stock");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User owner = ownerUserOf(s.complex());
        int cake = item(owner, "Bánh kho", 40, "\"sku\":\"CAKE-1\",\"barcode\":\"893000000001\","
                + "\"trackStock\":true,\"lowStockThreshold\":2");

        JsonNode in = json(call(post("/api/partner/points/catalog/" + cake + "/stock")
                .content("{\"quantityDelta\":4,\"note\":\"Nhập lô 1\"}"), owner, 200));
        assertThat(in.get("type").asText()).isEqualTo("IN");
        assertThat(in.get("quantityAfter").asInt()).isEqualTo(4);

        JsonNode order = charge(owner, s.complex().getId(), token(parent, 200), "s1-" + uid(), line(cake, 3, null, null), 201);
        assertThat(stockOf(owner, cake)).isEqualTo(1);
        JsonNode movements = json(call(get("/api/partner/points/catalog/" + cake + "/stock-movements"), owner, 200));
        assertThat(movements.get(0).get("type").asText()).isEqualTo("SALE");
        assertThat(movements.get(0).get("quantityDelta").asInt()).isEqualTo(-3);
        assertThat(movements.get(0).get("orderId").asInt()).isEqualTo(order.get("id").asInt());

        // Chạm ngưỡng (4 → 1, ngưỡng 2): chủ nhận đúng 1 thông báo.
        assertThat(lowStockNotices(owner)).isEqualTo(1);

        // Còn 1, mua 2 → chặn; ví KHÔNG bị trừ (rollback cả đơn) và kho giữ nguyên.
        int paidBefore = paidBalance(parent);
        assertThat(error(charge(owner, s.complex().getId(), token(parent, 200), "s2-" + uid(),
                line(cake, 2, null, null), 400))).isEqualTo("POINT_OUT_OF_STOCK");
        assertThat(paidBalance(parent)).isEqualTo(paidBefore);
        assertThat(stockOf(owner, cake)).isEqualTo(1);

        // Bán nốt → hết hàng: outOfStock = true; vẫn chỉ 1 thông báo vì món đã nằm dưới ngưỡng từ trước.
        charge(owner, s.complex().getId(), token(parent, 200), "s3-" + uid(), line(cake, 1, null, null), 201);
        assertThat(catalogItem(owner, cake).get("outOfStock").asBoolean()).isTrue();
        assertThat(lowStockNotices(owner)).as("đã báo lúc vượt ngưỡng, không báo lại mỗi đơn").isEqualTo(1);

        // Huỷ đơn 3 cái → kho +3; huỷ lần hai không hoàn thêm.
        call(post("/api/partner/points/pos/orders/" + order.get("id").asInt() + "/void")
                .content("{\"reason\":\"Nhầm\"}"), owner, 200);
        assertThat(stockOf(owner, cake)).isEqualTo(3);
        call(post("/api/partner/points/pos/orders/" + order.get("id").asInt() + "/void")
                .content("{\"reason\":\"Nhầm\"}"), owner, 200);
        assertThat(stockOf(owner, cake)).isEqualTo(3);
        assertThat(json(call(get("/api/partner/points/catalog/" + cake + "/stock-movements"), owner, 200))
                .get(0).get("type").asText()).isEqualTo("VOID_RETURN");

        // Điều chỉnh âm quá số tồn bị chặn; điều chỉnh hợp lệ ghi ADJUST.
        assertThat(error(call(post("/api/partner/points/catalog/" + cake + "/stock")
                .content("{\"quantityDelta\":-9,\"note\":\"Kiểm kê\"}"), owner, 400))).isEqualTo("POINT_OUT_OF_STOCK");
        assertThat(json(call(post("/api/partner/points/catalog/" + cake + "/stock")
                .content("{\"quantityDelta\":-1,\"note\":\"Hỏng\"}"), owner, 200)).get("type").asText()).isEqualTo("ADJUST");
    }

    @Test
    @DisplayName("Món không quản kho bán thoải mái; topping không trừ kho riêng")
    void untrackedItemsIgnoreStock() throws Exception {
        Shop s = shop("NoTrack");
        User parent = parentOf(s.complex());
        topUp(s, parent);
        User owner = ownerUserOf(s.complex());
        int tea = item(owner, "Trà", 30, "\"trackStock\":false,\"optionGroups\":" + MILK_TEA_OPTIONS);
        charge(owner, s.complex().getId(), token(parent, 200), "u1-" + uid(),
                line(tea, 5, "{\"size\":[\"M\"],\"topping\":[\"pearl\"]}", null), 201);
        assertThat(stockOf(owner, tea)).isZero();
        assertThat(json(call(get("/api/partner/points/catalog/" + tea + "/stock-movements"), owner, 200))).isEmpty();
    }

    @Test
    @DisplayName("2 quầy tranh món cuối cùng: đúng 1 đơn thành công, kho về 0 không âm, người thua không bị trừ điểm")
    void lastItemRace() throws Exception {
        Shop s = shop("Race");
        User owner = ownerUserOf(s.complex());
        User parentA = parentOf(s.complex());
        User parentB = parentOf(s.complex());
        topUp(s, parentA);
        topUp(s, parentB);
        int cake = item(owner, "Bánh cuối", 40, "\"trackStock\":true");
        call(post("/api/partner/points/catalog/" + cake + "/stock").content("{\"quantityDelta\":1,\"note\":\"Nhập\"}"), owner, 200);

        String tokenA = token(parentA, 100);
        String tokenB = token(parentB, 100);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> a = pool.submit(raceCharge(go, owner, s, tokenA, "ra-" + uid(), cake));
            Future<Integer> b = pool.submit(raceCharge(go, owner, s, tokenB, "rb-" + uid(), cake));
            go.countDown();
            List<Integer> statuses = List.of(a.get(), b.get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 400);
        } finally {
            pool.shutdownNow();
        }
        assertThat(stockOf(owner, cake)).isZero();
        // Đúng một trong hai ví bị trừ 40 điểm nạp.
        assertThat(paidBalance(parentA) + paidBalance(parentB)).isEqualTo(500 + 500 - 40);
    }

    @Test
    @DisplayName("SKU / mã vạch: trùng trong tổ hợp bị chặn, tự sửa chính món vẫn được; trống thì không đụng nhau")
    void skuAndBarcodeUniqueness() throws Exception {
        Shop s = shop("Sku");
        User owner = ownerUserOf(s.complex());
        int first = item(owner, "A", 10, "\"sku\":\"SKU-1\",\"barcode\":\"111\"");
        assertThat(error(call(post("/api/partner/points/catalog").content(itemJson("B", 10, "\"sku\":\"SKU-1\"")),
                owner, 400))).isEqualTo("POINT_SKU_DUPLICATE");
        assertThat(error(call(post("/api/partner/points/catalog").content(itemJson("B", 10, "\"barcode\":\"111\"")),
                owner, 400))).isEqualTo("POINT_BARCODE_DUPLICATE");
        // Hai món không SKU / mã vạch (chuỗi trống) không coi là trùng.
        item(owner, "C", 10, "\"sku\":\"\",\"barcode\":\" \"");
        item(owner, "D", 10, "\"sku\":\"\",\"barcode\":\" \"");
        // Lưu lại chính món đầu với cùng SKU: không tự đụng mình.
        call(put("/api/partner/points/catalog/" + first).content(itemJson("A2", 12, "\"sku\":\"SKU-1\",\"barcode\":\"111\"")),
                owner, 200);
    }

    @Test
    @DisplayName("Quyền kho: thu ngân / lễ tân không đổi kho; chủ tổ hợp không đụng kho khu cho thuê, chủ khu tự quản")
    void stockPermissions() throws Exception {
        Shop s = shop("StockAcl");
        User owner = ownerUserOf(s.complex());
        User leasedOwner = ownerUserOf(s.leased());
        int cake = item(owner, "Bánh", 40, "\"trackStock\":true");
        int robot = json(call(post("/api/partner/points/catalog").content(itemJson("Lượt", 100,
                "\"sellerNodeId\":" + s.leased().getId() + ",\"trackStock\":true")), leasedOwner, 201)).get("id").asInt();

        String delta = "{\"quantityDelta\":5,\"note\":\"Nhập\"}";
        call(post("/api/partner/points/catalog/" + cake + "/stock").content(delta), staffOf(s.complex(), StaffRole.CASHIER), 403);
        call(post("/api/partner/points/catalog/" + cake + "/stock").content(delta), staffOf(s.complex(), StaffRole.RECEPTION), 403);
        call(get("/api/partner/points/catalog/" + cake + "/stock-movements"), staffOf(s.complex(), StaffRole.CASHIER), 403);

        call(post("/api/partner/points/catalog/" + robot + "/stock").content(delta), owner, 403);
        call(post("/api/partner/points/catalog/" + robot + "/stock").content(delta), leasedOwner, 200);
        call(post("/api/partner/points/catalog/" + cake + "/stock").content(delta), leasedOwner, 403);
        // Phải có lý do và không được bằng 0.
        call(post("/api/partner/points/catalog/" + cake + "/stock").content("{\"quantityDelta\":0,\"note\":\"x\"}"), owner, 400);
        call(post("/api/partner/points/catalog/" + cake + "/stock").content("{\"quantityDelta\":1,\"note\":\" \"}"), owner, 400);
    }

    // ─────────────────────────── helpers ───────────────────────────

    private record Shop(Partner complex, Partner leased, int packageId) {}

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
        return new Shop(complex, leased, pkg);
    }

    private static String itemJson(String name, int points, String extra) {
        return "{\"name\":\"" + name + "\",\"category\":\"FOOD\",\"pricePoints\":" + points + ",\"pointType\":\"PAID\""
                + (extra.isEmpty() ? "" : "," + extra) + "}";
    }

    private int item(User as, String name, int points, String extra) throws Exception {
        return json(call(post("/api/partner/points/catalog").content(itemJson(name, points, extra)), as, 201)).get("id").asInt();
    }

    private JsonNode editOptions(User as, int itemId, String optionGroups) throws Exception {
        return json(call(put("/api/partner/points/catalog/" + itemId)
                .content(itemJson("Trà sữa", 30, "\"optionGroups\":" + optionGroups)), as, 200));
    }

    private JsonNode catalogItem(User as, int itemId) throws Exception {
        for (JsonNode item : json(call(get("/api/partner/points/catalog"), as, 200))) {
            if (item.get("id").asInt() == itemId) return item;
        }
        throw new AssertionError("Item not in catalog: " + itemId);
    }

    private int stockOf(User as, int itemId) throws Exception {
        return catalogItem(as, itemId).get("stockQty").asInt();
    }

    private String line(int itemId, int qty, String options, String note) {
        return "{\"itemId\":" + itemId + ",\"quantity\":" + qty
                + (options != null ? ",\"options\":" + options : "")
                + (note != null ? ",\"note\":\"" + note + "\"" : "") + "}";
    }

    private void topUp(Shop s, User customer) throws Exception {
        Integer ownerId = parentRepository.findByUserId(customer.getId()).orElseThrow().getId();
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + ownerId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                ownerUserOf(s.complex()), 201);
    }

    private String token(User customer, int maxPoints) throws Exception {
        return json(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":" + maxPoints + "}"), customer, 201))
                .get("token").asText();
    }

    private int paidBalance(User customer) throws Exception {
        return json(call(get("/api/app/points/wallet"), customer, 200)).get("paidBalance").asInt();
    }

    private long lowStockNotices(User recipient) {
        return notificationRepository.findAll().stream()
                .filter(n -> recipient.getId().equals(n.getRecipientUserId()))
                .filter(n -> "Món sắp hết hàng ở quầy điểm".equals(n.getTitle()))
                .count();
    }

    private JsonNode charge(User staff, Integer sellerNodeId, String token, String key, String lineJson,
                            int expectedStatus) throws Exception {
        return json(call(post("/api/partner/points/pos/orders").header("Idempotency-Key", key)
                .content("{\"token\":\"" + token + "\",\"sellerNodeId\":" + sellerNodeId
                        + ",\"items\":[" + lineJson + "]}"), staff, expectedStatus));
    }

    /** Hai luồng cùng chờ {@code go} rồi trừ cùng một món — trả HTTP status của từng luồng. */
    private Callable<Integer> raceCharge(CountDownLatch go, User staff, Shop s, String token, String key, int itemId) {
        return () -> {
            go.await();
            MvcResult r = mockMvc.perform(post("/api/partner/points/pos/orders").header("Idempotency-Key", key)
                            .header("Authorization", bearer(staff)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"token\":\"" + token + "\",\"sellerNodeId\":" + s.complex().getId()
                                    + ",\"items\":[" + line(itemId, 1, null, null) + "]}"))
                    .andReturn();
            return r.getResponse().getStatus();
        };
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
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
