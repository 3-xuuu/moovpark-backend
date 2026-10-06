package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PointCatalogItemRepository;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupPackageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Ví điểm §7.16: app đọc tên đơn vị, gói, món theo {@code ?lang=}; thiếu bản dịch / không gửi lang thì tên gốc. */
class PointNameI18nFlowIT extends RoleAuditTestSupport {

    @Autowired ObjectMapper objectMapper;
    @Autowired PointProgramRepository programRepository;
    @Autowired PointTopupPackageRepository packageRepository;
    @Autowired PointCatalogItemRepository catalogRepository;
    @Autowired TransactionTemplate tx;

    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Tên theo ?lang=: có bản dịch thì dịch, thiếu thì tên gốc, không gửi lang thì tên gốc")
    void namesFollowLang() throws Exception {
        User owner = user("owner-PtI18n", UserRole.COMPLEX);
        Partner complex = partnerRepository.save(Partner.builder()
                .name("PtI18n-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("Hyper License").country("VN").build());
        call(put("/api/partner/points/program").content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,"
                + "\"bonusExpiryDays\":90}"), owner, 200);
        int pkg = json(call(post("/api/partner/points/packages")
                .content("{\"name\":\"Gói 500k\",\"paidPoints\":500,\"bonusPoints\":50}"), owner, 201)).get("id").asInt();
        int item = json(call(post("/api/partner/points/catalog")
                .content("{\"name\":\"Nước cam\",\"category\":\"FOOD\",\"pricePoints\":30}"), owner, 201)).get("id").asInt();
        Integer programId = programRepository.findByRootPartnerId(complex.getId()).orElseThrow().getId();
        // Listener dịch chạy nền sau commit và ghi cột i18n (môi trường test không có Azure → chỉ bản gốc). Chờ nó xong
        // rồi mới đặt bản dịch giả, kẻo listener ghi đè.
        awaitI18n(() -> programRepository.findById(programId).orElseThrow().getUnitNameI18n());
        awaitI18n(() -> packageRepository.findById(pkg).orElseThrow().getNameI18n());
        awaitI18n(() -> catalogRepository.findById(item).orElseThrow().getNameI18n());
        tx.executeWithoutResult(s -> {
            programRepository.updateUnitNameI18n(programId, Map.of("vi", "điểm", "en", "points"));
            packageRepository.updateNameI18n(pkg, Map.of("vi", "Gói 500k", "en", "500k pack"));
            catalogRepository.updateNameI18n(item, Map.of("vi", "Nước cam", "en", "Orange juice"));
        });
        User parent = parentOf(complex);

        assertEquals("points", json(call(get("/api/app/points/wallet?lang=en"), parent, 200)).get("unitName").asText());
        assertEquals("500k pack", json(call(get("/api/app/points/packages?lang=en"), parent, 200)).get(0).get("name").asText());
        assertEquals("Orange juice", json(call(get("/api/app/points/catalog?lang=en"), parent, 200)).get(0).get("name").asText());
        // Chưa có tiếng Pháp → tên gốc; không gửi lang → tên gốc như trước.
        assertEquals("Gói 500k", json(call(get("/api/app/points/packages?lang=fr"), parent, 200)).get(0).get("name").asText());
        assertEquals("Nước cam", json(call(get("/api/app/points/catalog"), parent, 200)).get(0).get("name").asText());
    }

    private static void awaitI18n(java.util.function.Supplier<Map<String, String>> read) throws InterruptedException {
        for (int i = 0; i < 100 && (read.get() == null || read.get().isEmpty()); i++) Thread.sleep(100);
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
