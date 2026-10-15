package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Helper dùng chung cho IT ví điểm mới (kho, yêu cầu huỷ…): dựng tổ hợp + chương trình + gói 500/50 + khu cho thuê,
 * nạp điểm, xin QR, gọi HTTP bằng JWT thật. Các IT cũ ({@code PointRedemptionFlowIT}…) giữ helper riêng của chúng.
 */
abstract class PointFlowTestSupport extends RoleAuditTestSupport {

    @Autowired protected ObjectMapper objectMapper;

    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    /** Tổ hợp có chương trình (trần không-PIN 300), gói 500 + 50 và khu cho thuê RoboKids 15%. */
    protected record Shop(Partner complex, Partner leased, int packageId) {}

    protected Shop shop(String name) throws Exception {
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

    protected static String itemJson(String name, int points, String extra) {
        return "{\"name\":\"" + name + "\",\"category\":\"FOOD\",\"pricePoints\":" + points + ",\"pointType\":\"PAID\""
                + (extra.isEmpty() ? "" : "," + extra) + "}";
    }

    protected int item(User as, String name, int points, String extra) throws Exception {
        return json(call(post("/api/partner/points/catalog").content(itemJson(name, points, extra)), as, 201)).get("id").asInt();
    }

    protected void topUp(Shop s, User customer) throws Exception {
        Integer ownerId = parentRepository.findByUserId(customer.getId()).orElseThrow().getId();
        call(post("/api/partner/points/pos/topups").content("{\"ownerType\":\"PARENT\",\"ownerId\":" + ownerId
                + ",\"packageId\":" + s.packageId() + ",\"paymentMethod\":\"CASH\",\"requestKey\":\"t-" + uid() + "\"}"),
                ownerUserOf(s.complex()), 201);
    }

    protected String token(User customer, int maxPoints) throws Exception {
        return json(call(post("/api/app/points/pay-tokens").content("{\"maxPoints\":" + maxPoints + "}"), customer, 201))
                .get("token").asText();
    }

    protected int paidBalance(User customer) throws Exception {
        return json(call(get("/api/app/points/wallet"), customer, 200)).get("paidBalance").asInt();
    }

    protected static String error(JsonNode body) {
        return body.get("errorCode").asText();
    }

    protected String error(MvcResult result) throws Exception {
        return error(json(result));
    }

    protected MvcResult call(MockHttpServletRequestBuilder request, User as, int expectedStatus) throws Exception {
        MvcResult result = mockMvc.perform(request
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON))
                .andReturn();
        String content = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(expectedStatus, result.getResponse().getStatus(), () -> "Response body: " + content);
        return result;
    }

    protected JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
