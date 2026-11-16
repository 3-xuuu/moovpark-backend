package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import com.moovpark.moovparkbackend.services.ParentConsentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Retest production 16/11 (TC-G-13): phụ huynh có AI_PROCESSING=false vẫn nhận tên, lớp và lịch của con trong chat AI.
 * {@code /api/app/ai-context/me} phải không trả dữ liệu trẻ khi chưa có đồng ý.
 */
class AiParentContextConsentIT extends RoleAuditTestSupport {

    @Autowired ParentConsentService consentService;

    private String contextOf(User parentUser) throws Exception {
        return mockMvc.perform(get("/api/app/ai-context/me").header("Authorization", bearer(parentUser)))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("G-13: chưa đồng ý AI_PROCESSING → không có con, không có lịch, childDataConsent=false")
    void noChildDataWithoutConsent() throws Exception {
        Partner root = rootCenter("G13a");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        consentService.record(parentId, ConsentPurpose.AI_PROCESSING, false, "APP", null, null);

        String body = contextOf(parentUser);

        assertThat(body).contains("\"childDataConsent\":false");
        assertThat(body).contains("\"children\":[]").contains("\"sessions\":[]");
        assertThat(body).doesNotContain(child.getFullName());
    }

    @Test
    @DisplayName("G-13: đã đồng ý → trả con như cũ, childDataConsent=true")
    void childDataReturnedWithConsent() throws Exception {
        Partner root = rootCenter("G13b");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        consentService.record(parentId, ConsentPurpose.AI_PROCESSING, true, "APP", null, null);

        String body = contextOf(parentUser);

        assertThat(body).contains("\"childDataConsent\":true");
        assertThat(body).contains(child.getFullName());
    }
}
