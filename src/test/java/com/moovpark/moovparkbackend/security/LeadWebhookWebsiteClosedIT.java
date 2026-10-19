package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Audit A1-02: webhook fanpage / Zalo không bị chặn khi website của tenant không mở; form trên website thì có. */
class LeadWebhookWebsiteClosedIT extends RoleAuditTestSupport {

    @Autowired com.moovpark.moovparkbackend.repositories.LeadRepository leadRepository;

    private static final String SECRET = "intake-secret-for-test";
    private static final String BODY = "{\"parentName\":\"Webhook Parent\",\"parentPhone\":\"0912345678\","
            + "\"childName\":\"Be\",\"source\":\"FACEBOOK\"}";

    private Partner closedSite() {
        Partner root = rootCenter("WH" + uid());
        root.setSlug("wh-" + uid().toLowerCase());
        root.setIsTrial(true); // gói Trial không có trang public
        root.setIntakeToken(SECRET);
        return partnerRepository.save(root);
    }

    private static String sign(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("A1-02: website đóng → webhook có chữ ký vẫn tạo lead; form công khai trả 404")
    void signedWebhookStillCreatesTheLeadWhenTheWebsiteIsClosed() throws Exception {
        Partner root = closedSite();
        String base = "/api/public/tenants/" + root.getSlug() + "/leads";

        MvcResult webhook = mockMvc.perform(post(base + "/webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .header(com.moovpark.moovparkbackend.services.LeadService.SIGNATURE_HEADER, sign(BODY))
                .content(BODY)).andReturn();
        assertThat(webhook.getResponse().getStatus()).as(body(webhook)).isEqualTo(200);
        assertThat(leadRepository.findAll()).anyMatch(l -> "Webhook Parent".equals(l.getParentName())
                && root.getId().equals(l.getPartnerId()));

        MvcResult form = mockMvc.perform(post(base).contentType(MediaType.APPLICATION_JSON).content(BODY)).andReturn();
        assertThat(form.getResponse().getStatus()).as(body(form)).isEqualTo(404);
    }

    @Test
    @DisplayName("A1-02: webhook sai chữ ký vẫn bị chặn dù website đóng")
    void badSignatureIsStillRejected() throws Exception {
        Partner root = closedSite();
        MvcResult webhook = mockMvc.perform(post("/api/public/tenants/" + root.getSlug() + "/leads/webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .header(com.moovpark.moovparkbackend.services.LeadService.SIGNATURE_HEADER, "deadbeef")
                .content(BODY)).andReturn();
        assertThat(webhook.getResponse().getStatus()).isEqualTo(403);
    }
}
