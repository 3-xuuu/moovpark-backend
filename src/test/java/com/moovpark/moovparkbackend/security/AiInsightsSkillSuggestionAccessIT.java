package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full HTTP + PostgreSQL contract for the staged A3 review lifecycle. */
class AiInsightsSkillSuggestionAccessIT extends RoleAuditTestSupport {

    @Autowired ReportTemplateRepository templateRepository;
    @Autowired ObjectMapper objectMapper;
    @MockBean AiServiceClient aiServiceClient;

    @Test
    void academic_generatesPendingSuggestion_thenExplicitlyAcceptsIt() throws Exception {
        Partner root = rootCenter("A3-suggestion");
        User academic = staffOf(root, StaffRole.ACADEMIC);
        User reception = staffOf(root, StaffRole.RECEPTION);
        ReportTemplate template = templateRepository.saveAndFlush(template(root));
        Integer sectionId = template.getSections().getFirst().getId();
        when(aiServiceClient.suggestSkillMappings(any())).thenReturn(objectMapper.readTree("""
                {"suggestions":[{"section_id":%d,"skill_key":"logic","confidence":0.93,
                "reason":"Pattern and sequence criteria dominate."}],"model":"contract-model"}
                """.formatted(sectionId)));

        mockMvc.perform(post("/api/report-templates/{id}/skill-suggestions", template.getId())
                        .header("Authorization", bearer(reception)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/report-templates/{id}/skill-suggestions", template.getId())
                        .header("Authorization", bearer(academic)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sectionId").value(sectionId))
                .andExpect(jsonPath("$[0].suggestedSkillKey").value("logic"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        assertThat(templateRepository.findWithSectionsByIdAndRootTenantId(template.getId(), root.getId()))
                .get().extracting(t -> t.getSections().getFirst().getSkillKey()).isNull();

        mockMvc.perform(get("/api/report-templates/{id}/skill-suggestions", template.getId())
                        .header("Authorization", bearer(academic)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sectionHeading").value("Cognitive development"));

        mockMvc.perform(patch("/api/report-templates/{id}/skill-suggestions", template.getId())
                        .header("Authorization", bearer(academic))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"decisions":[{"sectionId":%d,"decision":"ACCEPT"}]}
                                """.formatted(sectionId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$[0].reviewedBy").value(academic.getId()));

        assertThat(templateRepository.findWithSectionsByIdAndRootTenantId(template.getId(), root.getId()))
                .get().extracting(t -> t.getSections().getFirst().getSkillKey()).isEqualTo("logic");
    }

    private ReportTemplate template(Partner root) {
        ReportTemplateSection section = ReportTemplateSection.builder()
                .heading("Cognitive development").sortOrder(0)
                .criteria(new ArrayList<>(List.of(
                        ReportTemplateCriterion.builder().label("Builds a sequence")
                                .ratingType("CHECK").sortOrder(0).build())))
                .build();
        return ReportTemplate.builder()
                .rootTenantId(root.getId()).title("Legacy term report").status("DRAFT")
                .sections(new ArrayList<>(List.of(section))).build();
    }
}
