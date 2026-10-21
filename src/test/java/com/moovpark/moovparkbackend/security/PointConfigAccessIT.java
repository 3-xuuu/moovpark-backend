package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.points.PointWalletService;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Ví điểm W1 (docs/WALLET_POINTS_PLAN.md §5.2, §6): ai đọc / sửa được chương trình điểm, gói nạp và
 * danh mục món — qua HTTP thật, JWT thật.
 */
class PointConfigAccessIT extends RoleAuditTestSupport {

    @Autowired PointWalletService walletService;
    @Autowired ObjectMapper objectMapper;

    @Test
    @DisplayName("Chương trình điểm: chủ tổ hợp sửa; lễ tân, kế toán chỉ đọc; khu, phụ huynh, CENTER bị chặn")
    void programIsOwnedByTheComplexOwner() throws Exception {
        Partner complex = complexRoot("PtProg");
        User owner = ownerUserOf(complex);

        JsonNode defaults = json(call(get("/api/partner/points/program"), owner, 200));
        assertThat(defaults.get("configured").asBoolean()).isFalse();
        assertThat(defaults.get("currencyCode").asText()).isEqualTo("VND");
        assertThat(defaults.get("faceValue").decimalValue()).isEqualByComparingTo("1000");
        assertThat(defaults.get("maxBalancePoints").asInt()).isEqualTo(50000);

        call(put("/api/partner/points/program").content(programJson("1000")), owner, 200);

        User reception = staffOf(complex, StaffRole.RECEPTION);
        User accountant = staffOf(complex, StaffRole.ACCOUNTANT);
        assertThat(json(call(get("/api/partner/points/program"), reception, 200)).get("configured").asBoolean()).isTrue();
        call(get("/api/partner/points/program"), accountant, 200);
        call(put("/api/partner/points/program").content(programJson("1000")), reception, 403);

        User zoneOwner = ownerUserOf(zoneOf(complex, "Robotics", OperatedBy.ROOT));
        call(put("/api/partner/points/program").content(programJson("1000")), zoneOwner, 403);
        call(get("/api/partner/points/program"), parentOf(complex), 403);

        Partner center = rootCenter("PtCenter");
        call(get("/api/partner/points/program"), ownerUserOf(center), 403);
        call(get("/api/partner/points/program"), ownerUserOf(branchOf(center, "Q1")), 403);
    }

    @Test
    @DisplayName("Không gửi trần thì giữ nguyên; muốn xoá phải gửi cờ rõ ràng")
    void optionalProgramLimitsArePreservedAndExplicitlyCleared() throws Exception {
        Partner complex = complexRoot("PtLimits");
        User owner = ownerUserOf(complex);
        JsonNode configured = json(call(put("/api/partner/points/program").content("{\"enabled\":true,"
                + "\"unitName\":\"điểm\",\"faceValue\":1000,\"bonusExpiryDays\":90,"
                + "\"maxBalancePoints\":4321,\"noPinLimitPoints\":123}"), owner, 200));
        assertThat(configured.get("maxBalancePoints").asInt()).isEqualTo(4321);
        assertThat(configured.get("noPinLimitPoints").asInt()).isEqualTo(123);

        JsonNode preserved = json(call(put("/api/partner/points/program").content("{\"enabled\":true,"
                + "\"unitName\":\"điểm\",\"faceValue\":1000,\"bonusExpiryDays\":120}"), owner, 200));
        assertThat(preserved.get("maxBalancePoints").asInt()).isEqualTo(4321);
        assertThat(preserved.get("noPinLimitPoints").asInt()).isEqualTo(123);

        JsonNode cleared = json(call(put("/api/partner/points/program").content("{\"enabled\":true,"
                + "\"unitName\":\"điểm\",\"faceValue\":1000,\"bonusExpiryDays\":120,"
                + "\"clearMaxBalancePoints\":true,\"clearNoPinLimitPoints\":true}"), owner, 200));
        assertThat(cleared.get("maxBalancePoints").isNull()).isTrue();
        assertThat(cleared.get("noPinLimitPoints").isNull()).isTrue();
    }

    @Test
    @DisplayName("Mệnh giá khoá sau lần cộng điểm đầu tiên; các trường khác vẫn sửa được")
    void pointValueLocksOnceIssued() throws Exception {
        Partner complex = complexRoot("PtLock");
        User owner = ownerUserOf(complex);
        call(put("/api/partner/points/program").content(programJson("1000")), owner, 200);
        call(put("/api/partner/points/program").content(programJson("2000")), owner, 200);
        call(put("/api/partner/points/program").content(programJson("1000")), owner, 200);

        Integer parentId = parentRepository.findByUserId(parentOf(complex).getId()).orElseThrow().getId();
        PointWallet wallet = walletService.getOrCreate(complex.getId(), PointWalletOwnerType.PARENT, parentId);
        walletService.credit(new Credit(wallet.getId(), PointLedgerEntryType.TOPUP, 100, 0, null, null, null, null, null));

        call(put("/api/partner/points/program").content(programJson("2000")), owner, 400);
        call(put("/api/partner/points/program").content(programJson("1000")), owner, 200);
        assertThat(json(call(get("/api/partner/points/program"), owner, 200)).get("faceValueLocked").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("Gói nạp: giá = điểm nạp × mệnh giá; cần chương trình trước; lễ tân chỉ đọc")
    void packagePriceFollowsThePointValue() throws Exception {
        Partner complex = complexRoot("PtPkg");
        User owner = ownerUserOf(complex);
        String pkg = "{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}";
        call(post("/api/partner/points/packages").content(pkg), owner, 400);

        call(put("/api/partner/points/program").content(programJson("1000")), owner, 200);
        JsonNode created = json(call(post("/api/partner/points/packages").content(pkg), owner, 201));
        assertThat(created.get("price").decimalValue()).isEqualByComparingTo("500000");
        assertThat(created.get("bonusPoints").asInt()).isEqualTo(50);

        User reception = staffOf(complex, StaffRole.RECEPTION);
        assertThat(json(call(get("/api/partner/points/packages"), reception, 200))).hasSize(1);
        call(post("/api/partner/points/packages").content(pkg), reception, 403);
    }

    @Test
    @DisplayName("Danh mục: tổ hợp quản món của mình + khu tự vận hành; khu cho thuê tự quản món, không nhận điểm thưởng")
    void catalogFollowsWhoRunsTheZone() throws Exception {
        Partner complex = complexRoot("PtCat");
        User owner = ownerUserOf(complex);
        call(put("/api/partner/points/program").content(programJson("1000")), owner, 200);
        Partner selfRun = zoneOf(complex, "Robotics", OperatedBy.ROOT);
        Partner leased = zoneOf(complex, "RoboKids", OperatedBy.THIRD_PARTY);
        User leasedOwner = ownerUserOf(leased);

        call(post("/api/partner/points/catalog").content(item(null, "Nước cam", "DRINK", 30, null)), owner, 201);
        call(post("/api/partner/points/catalog").content(item(selfRun.getId(), "Lượt robot", "PLAY", 50, null)), owner, 201);
        call(post("/api/partner/points/catalog").content(item(leased.getId(), "Lượt RoboKids", "PLAY", 100, null)), owner, 403);

        JsonNode leasedItem = json(call(post("/api/partner/points/catalog")
                .content(item(null, "Lượt RoboKids", "PLAY", 100, "REWARD")), leasedOwner, 201));
        assertThat(leasedItem.get("pointType").asText()).as("món khu cho thuê chỉ dùng điểm nạp").isEqualTo("PAID");
        assertThat(leasedItem.get("sellerNodeId").asInt()).isEqualTo(leased.getId());

        call(post("/api/partner/points/catalog").content(item(null, "Bánh", "FOOD", 20, null)),
                ownerUserOf(selfRun), 403);

        assertThat(json(call(get("/api/partner/points/catalog"), leasedOwner, 200))).hasSize(1);
        assertThat(json(call(get("/api/partner/points/catalog"), owner, 200))).hasSize(3);
        JsonNode leasedView = json(call(get("/api/partner/points/catalog?zoneId=" + leased.getId()), owner, 200));
        assertThat(leasedView).hasSize(1);
        assertThat(leasedView.get(0).get("editable").asBoolean()).isFalse();

        int leasedItemId = leasedItem.get("id").asInt();
        call(put("/api/partner/points/catalog/" + leasedItemId)
                .content(item(null, "Lượt RoboKids", "PLAY", 90, null)), owner, 403);
        call(put("/api/partner/points/catalog/" + leasedItemId)
                .content(item(null, "Lượt RoboKids", "PLAY", 90, null)), leasedOwner, 200);

        User reception = staffOf(complex, StaffRole.RECEPTION);
        call(get("/api/partner/points/catalog"), reception, 200);
        call(post("/api/partner/points/catalog").content(item(null, "Kem", "FOOD", 25, null)), reception, 403);
    }

    @Test
    @DisplayName("Mặc định nước khác: 1 điểm = 1 đơn vị tiền, trần và QR không PIN theo bảng tiền tệ")
    void foreignDefaultsFollowTheCurrencyTable() throws Exception {
        Partner sg = complexRoot("PtSg");
        sg.setCountry("SG");
        partnerRepository.save(sg);
        JsonNode defaults = json(call(get("/api/partner/points/program"), ownerUserOf(sg), 200));
        assertThat(defaults.get("currencyCode").asText()).isEqualTo("SGD");
        assertThat(defaults.get("faceValue").decimalValue()).isEqualByComparingTo("1");
        assertThat(defaults.get("maxBalancePoints").asInt()).isEqualTo(2500);
        assertThat(defaults.get("noPinLimitPoints").asInt()).isEqualTo(15);
    }

    // ─────────────────────────── helpers ───────────────────────────

    private Partner complexRoot(String name) {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        return partnerRepository.save(Partner.builder()
                .name(name + "-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
    }

    private Partner zoneOf(Partner root, String name, OperatedBy operatedBy) {
        Partner zone = branchOf(root, name);
        zone.setOperatedBy(operatedBy);
        return partnerRepository.save(zone);
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User as, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(request
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON))
                .andReturn();
        String content = utf8(result);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(utf8(result));
    }

    private static String utf8(MvcResult result) throws java.io.UnsupportedEncodingException {
        return result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String programJson(String faceValue) {
        return "{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":" + faceValue
                + ",\"bonusExpiryDays\":90,\"maxBalancePoints\":5000}";
    }

    private static String item(Integer sellerNodeId, String name, String category, int pricePoints, String pointType) {
        return "{" + (sellerNodeId != null ? "\"sellerNodeId\":" + sellerNodeId + "," : "")
                + "\"name\":\"" + name + "\",\"category\":\"" + category + "\",\"pricePoints\":" + pricePoints
                + (pointType != null ? ",\"pointType\":\"" + pointType + "\"" : "") + "}";
    }
}
