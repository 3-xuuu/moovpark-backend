package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.DataDeletionRequestService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** TC-A-02 / TC-A-14: failed sign-ins and sensitive changes are visible in the tenant's audit log. */
class AuditSensitiveActionIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired RegistrationService registrationService;
    @Autowired DataDeletionRequestService deletions;

    private JsonNode awaitRow(User owner, Predicate<JsonNode> wanted) throws Exception {
        String last = "";
        for (int i = 0; i < 60; i++) {
            MvcResult r = mockMvc.perform(get("/api/partner/audit-logs?size=100")
                    .header("Authorization", bearer(owner))).andReturn();
            assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(200);
            last = body(r);
            for (JsonNode item : JSON.readTree(last).get("items")) {
                if (wanted.test(item)) return item;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no matching audit row in " + last);
    }

    private static boolean signIn(JsonNode row, String username, String reason) {
        return username.equals(row.path("actorUsername").asText())
                && reason.equals(row.path("changes").path("signIn").path("after").asText());
    }

    @Test
    void failedAndBlockedSignInsAreAuditedWithoutThePassword() throws Exception {
        Partner root = rootCenter("AuditSignIn");
        User owner = ownerUserOf(root);
        User staff = staffOf(root, com.moovpark.moovparkbackend.models.enums.StaffRole.RECEPTION);
        String wrong = "{\"username\":\"" + staff.getUsername() + "\",\"password\":\"Wrong-Secret-9\"}";

        for (int i = 0; i < 6; i++) {
            mockMvc.perform(post("/api/auth/web/login").contentType(MediaType.APPLICATION_JSON).content(wrong)).andReturn();
        }

        JsonNode failed = awaitRow(owner, row -> signIn(row, staff.getUsername(), "INVALID_CREDENTIALS"));
        assertThat(failed.get("path").asText()).isEqualTo("/api/auth/web/login");
        assertThat(failed.toString()).doesNotContain("Wrong-Secret-9");
        JsonNode blocked = awaitRow(owner, row -> signIn(row, staff.getUsername(), "TOO_MANY_ATTEMPTS"));
        assertThat(blocked.get("statusCode").asInt()).isEqualTo(429);
    }

    @Test
    void tuitionPriceChangeCarriesBeforeAfter() throws Exception {
        Partner root = rootCenter("AuditPrice");
        User owner = ownerUserOf(root);
        User branchOwner = ownerUserOf(branchOf(root, "b"));
        MvcResult created = mockMvc.perform(post("/api/partner/tuition-plans").header("Authorization", bearer(branchOwner))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Plan","chargeType":"ONE_TIME","sessions":10,"price":1000000,"currencyCode":"VND"}""")).andReturn();
        assertThat(created.getResponse().getStatus()).as(body(created)).isBetween(200, 201);
        int id = JSON.readTree(body(created)).get("id").asInt();

        MvcResult updated = mockMvc.perform(post("/api/partner/tuition-plans").header("Authorization", bearer(branchOwner))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"id":%d,"name":"Plan","chargeType":"ONE_TIME","sessions":10,"price":1200000,"currencyCode":"VND"}"""
                        .formatted(id))).andReturn();
        assertThat(updated.getResponse().getStatus()).as(body(updated)).isBetween(200, 201);

        JsonNode row = awaitRow(owner, r -> r.path("changes").has("tuitionPlan.price"));
        assertThat(row.path("changes").path("tuitionPlan.price").path("before").asInt()).isEqualTo(1000000);
        assertThat(row.path("changes").path("tuitionPlan.price").path("after").asInt()).isEqualTo(1200000);
    }

    @Test
    void paymentConfirmationCarriesBeforeAfter() throws Exception {
        Partner root = rootCenter("AuditPay");
        User owner = ownerUserOf(root);
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        Student student = studentOf(root, parent.getId());
        ClassEntity clazz = classOf(root);
        RegistrationRequest reg = registrationService.registerClass(student.getId(), clazz.getId(), parent.getId());
        registrationService.approve(reg.getId(), root.getId());

        MvcResult r = mockMvc.perform(multipart("/api/partner/registrations/confirm-invoice")
                .file(new MockMultipartFile("invoice", "", MediaType.APPLICATION_JSON_VALUE, """
                        {"registrationRequestId":%d,"amount":500000,"paymentMethod":"CASH"}""".formatted(reg.getId()).getBytes()))
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(200);

        JsonNode row = awaitRow(owner, item -> item.path("changes").has("payment.amount"));
        assertThat(row.path("changes").path("payment.amount").path("after").asInt()).isEqualTo(500000);
        assertThat(row.path("changes").path("registration.status").path("after").asText()).isEqualTo("CONFIRMED");
    }

    @Test
    void approvedDataDeletionCarriesBeforeAfter() throws Exception {
        Partner root = rootCenter("AuditErase");
        User owner = ownerUserOf(root);
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        Student student = studentOf(root, parent.getId());
        var request = deletions.submit(parentUser.getId(), student.getId(), "please");

        MvcResult r = mockMvc.perform(post("/api/partner/data-deletion-requests/" + request.getId() + "/approve")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(200);

        JsonNode row = awaitRow(owner, item -> item.path("changes").has("dataDeletion.status"));
        assertThat(row.path("changes").path("dataDeletion.status").path("before").asText()).isEqualTo("PENDING");
    }
}
