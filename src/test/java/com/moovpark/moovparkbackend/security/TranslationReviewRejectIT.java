package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** TC-F-10: rejecting a translation with a reason used to 500 because translation_reviews_status_check lacked REJECTED. */
class TranslationReviewRejectIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    private TranslationReview review(Partner root) {
        TranslationReview review = new TranslationReview();
        review.setEntityType("partner");
        review.setEntityId(root.getId());
        review.setFieldName("introduction");
        review.setPartnerId(root.getId());
        review.setSourceLang("vi");
        review.setSourceText("Xin chao " + uid());
        review.setStatus(TranslationStatus.NEEDS_REVIEW);
        review.setDraftI18n(Map.of("en", "Hello"));
        return translationReviewRepository.save(review);
    }

    private MvcResult reject(User caller, Integer id, String reason) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/translation-reviews/" + id + "/reject")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"" + reason + "\"}")
                .header("Authorization", bearer(caller))).andReturn();
    }

    @Test
    void ownerRejectsWithReasonAndHistoryKeepsTheDecision() throws Exception {
        Partner root = rootCenter("TrReject");
        User owner = ownerUserOf(root);
        TranslationReview row = review(root);

        MvcResult empty = reject(owner, row.getId(), " ");
        assertThat(empty.getResponse().getStatus()).as(body(empty)).isEqualTo(400);

        MvcResult rejected = reject(owner, row.getId(), "Thieu dau tieng Viet");
        assertThat(rejected.getResponse().getStatus()).as(body(rejected)).isEqualTo(200);
        JsonNode json = JSON.readTree(body(rejected));
        assertThat(json.get("status").asText()).isEqualTo("REJECTED");
        assertThat(json.get("rejectionReason").asText()).isEqualTo("Thieu dau tieng Viet");

        MvcResult list = mockMvc.perform(MockMvcRequestBuilders.get("/api/translation-reviews")
                .param("status", "REJECTED").header("Authorization", bearer(owner))).andReturn();
        assertThat(list.getResponse().getStatus()).as(body(list)).isEqualTo(200);
        assertThat(body(list)).contains("\"id\":" + row.getId());

        MvcResult history = mockMvc.perform(MockMvcRequestBuilders.get(
                "/api/translation-reviews/" + row.getId() + "/history")
                .header("Authorization", bearer(owner))).andReturn();
        assertThat(history.getResponse().getStatus()).as(body(history)).isEqualTo(200);
        JsonNode versions = JSON.readTree(body(history));
        assertThat(versions).hasSize(1);
        assertThat(versions.get(0).get("status").asText()).isEqualTo("REJECTED");
        assertThat(versions.get(0).get("rejectionReason").asText()).isEqualTo("Thieu dau tieng Viet");
    }
}
