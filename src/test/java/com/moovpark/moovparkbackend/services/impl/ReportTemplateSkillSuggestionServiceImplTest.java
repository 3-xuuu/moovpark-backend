package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.ReportTemplateSkillSuggestionRequests.ReviewDecision;
import com.moovpark.moovparkbackend.dto.request.ReportTemplateSkillSuggestionRequests.ReviewRequest;
import com.moovpark.moovparkbackend.dto.response.SkillDimensionResponses.SkillDimensionResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.models.ReportTemplateSkillSuggestion;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateSkillSuggestionRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReportTemplateSkillSuggestionServiceImplTest {

    private final ReportTemplateRepository templateRepository = mock(ReportTemplateRepository.class);
    private final ReportTemplateSkillSuggestionRepository suggestionRepository =
            mock(ReportTemplateSkillSuggestionRepository.class);
    private final SkillDimensionService skillDimensionService = mock(SkillDimensionService.class);
    private final AiServiceClient aiServiceClient = mock(AiServiceClient.class);
    private final ReportTemplateSkillSuggestionServiceImpl service = new ReportTemplateSkillSuggestionServiceImpl(
            templateRepository, suggestionRepository, skillDimensionService, aiServiceClient,
            mock(DelegationGuard.class), mock(PlanQuotaValidator.class));
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void generate_stagesSuggestionWithoutChangingAuthoritativeSkillKey() throws Exception {
        ReportTemplate template = template();
        when(templateRepository.findWithSectionsByIdAndOwnScope(90, 7, null)).thenReturn(Optional.of(template));
        when(suggestionRepository.findByTemplateIdOrderBySectionIdAsc(90)).thenReturn(List.of());
        when(skillDimensionService.getEffectiveDimensions(7)).thenReturn(List.of(
                new SkillDimensionResponse(1, "logic", "Logical thinking", Map.of(), 10, false)));
        when(aiServiceClient.suggestSkillMappings(any())).thenReturn(objectMapper.readTree("""
                {"suggestions":[{"section_id":100,"skill_key":"logic","confidence":0.91,
                "reason":"Sequence criteria dominate."}],"model":"mock-eval"}
                """));

        var result = service.generate(90, 7, null);

        assertThat(template.getSections().getFirst().getSkillKey()).isNull();
        assertThat(result).singleElement().satisfies(row -> {
            assertThat(row.sectionId()).isEqualTo(100);
            assertThat(row.suggestedSkillKey()).isEqualTo("logic");
            assertThat(row.status()).isEqualTo("PENDING");
        });
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ReportTemplateSkillSuggestion>> captor = ArgumentCaptor.forClass(List.class);
        verify(suggestionRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).singleElement().satisfies(saved -> {
            assertThat(saved.getStatus()).isEqualTo("PENDING");
            assertThat(saved.getModel()).isEqualTo("mock-eval");
        });
        verify(templateRepository, never()).save(any());
    }

    @Test
    void generate_rejectsAiKeyOutsideCanonicalTaxonomy() throws Exception {
        ReportTemplate template = template();
        when(templateRepository.findWithSectionsByIdAndOwnScope(90, 7, null)).thenReturn(Optional.of(template));
        when(suggestionRepository.findByTemplateIdOrderBySectionIdAsc(90)).thenReturn(List.of());
        when(skillDimensionService.getEffectiveDimensions(7)).thenReturn(List.of(
                new SkillDimensionResponse(1, "logic", "Logical thinking", Map.of(), 10, false)));
        when(aiServiceClient.suggestSkillMappings(any())).thenReturn(objectMapper.readTree("""
                {"suggestions":[{"section_id":100,"skill_key":"invented","confidence":0.8,"reason":"No"}]}
                """));

        assertThatThrownBy(() -> service.generate(90, 7, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("unknown canonical key");
        verify(suggestionRepository, never()).saveAll(any());
        assertThat(template.getSections().getFirst().getSkillKey()).isNull();
    }

    @Test
    void review_acceptCopiesKeyWhileRejectLeavesMappingUntouched() {
        ReportTemplate template = templateWithTwoSections();
        var accepted = suggestion(100, "logic");
        var rejected = suggestion(101, "collaboration");
        when(templateRepository.findWithSectionsByIdAndOwnScope(90, 7, null)).thenReturn(Optional.of(template));
        when(suggestionRepository.findByTemplateIdOrderBySectionIdAsc(90))
                .thenReturn(List.of(accepted, rejected));
        when(skillDimensionService.validateOptionalCanonicalKey("logic")).thenReturn("logic");

        var result = service.review(90, new ReviewRequest(List.of(
                new ReviewDecision(100, "ACCEPT", null),
                new ReviewDecision(101, "REJECT", null)
        )), 7, null, 501);

        assertThat(template.getSections().get(0).getSkillKey()).isEqualTo("logic");
        assertThat(template.getSections().get(1).getSkillKey()).isNull();
        assertThat(result).extracting(row -> row.status()).containsExactly("ACCEPTED", "REJECTED");
        assertThat(result).allSatisfy(row -> assertThat(row.reviewedBy()).isEqualTo(501));
        verify(templateRepository).save(template);
    }

    @Test
    void review_ambiguousSuggestionRequiresAnExplicitCanonicalOverride() {
        ReportTemplate template = template();
        var ambiguous = suggestion(100, null);
        when(templateRepository.findWithSectionsByIdAndOwnScope(90, 7, null)).thenReturn(Optional.of(template));
        when(suggestionRepository.findByTemplateIdOrderBySectionIdAsc(90)).thenReturn(List.of(ambiguous));

        assertThatThrownBy(() -> service.review(90,
                new ReviewRequest(List.of(new ReviewDecision(100, "ACCEPT", null))),
                7, null, 501))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("required to accept an ambiguous suggestion");
        verify(templateRepository, never()).save(any());

        when(skillDimensionService.validateOptionalCanonicalKey("confidence")).thenReturn("confidence");
        var reviewed = service.review(90,
                new ReviewRequest(List.of(new ReviewDecision(100, "ACCEPT", "confidence"))),
                7, null, 501);

        assertThat(template.getSections().getFirst().getSkillKey()).isEqualTo("confidence");
        assertThat(reviewed).singleElement().satisfies(row -> {
            assertThat(row.suggestedSkillKey()).isEqualTo("confidence");
            assertThat(row.status()).isEqualTo("ACCEPTED");
        });
    }

    @Test
    void review_rejectsAlreadyReviewedSuggestionToKeepStatusAndMappingConsistent() {
        ReportTemplate template = template();
        template.getSections().getFirst().setSkillKey("logic");
        var accepted = suggestion(100, "logic");
        accepted.setStatus("ACCEPTED");
        when(templateRepository.findWithSectionsByIdAndOwnScope(90, 7, null)).thenReturn(Optional.of(template));
        when(suggestionRepository.findByTemplateIdOrderBySectionIdAsc(90)).thenReturn(List.of(accepted));

        assertThatThrownBy(() -> service.review(90,
                new ReviewRequest(List.of(new ReviewDecision(100, "REJECT", null))),
                7, null, 501))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already reviewed");

        assertThat(template.getSections().getFirst().getSkillKey()).isEqualTo("logic");
        assertThat(accepted.getStatus()).isEqualTo("ACCEPTED");
        verify(templateRepository, never()).save(any());
        verify(suggestionRepository, never()).saveAll(any());
    }

    private ReportTemplate template() {
        ReportTemplateSection section = ReportTemplateSection.builder()
                .heading("Thinking").sortOrder(0)
                .criteria(new ArrayList<>(List.of(ReportTemplateCriterion.builder()
                        .label("Builds a sequence").ratingType("CHECK").sortOrder(0).build())))
                .build();
        section.setId(100);
        ReportTemplate template = ReportTemplate.builder().rootTenantId(7).title("Legacy")
                .sections(new ArrayList<>(List.of(section))).build();
        template.setId(90);
        return template;
    }

    private ReportTemplate templateWithTwoSections() {
        ReportTemplate template = template();
        ReportTemplateSection second = ReportTemplateSection.builder()
                .heading("Teamwork").sortOrder(1).criteria(new ArrayList<>()).build();
        second.setId(101);
        template.getSections().add(second);
        return template;
    }

    private ReportTemplateSkillSuggestion suggestion(int sectionId, String key) {
        return ReportTemplateSkillSuggestion.builder()
                .templateId(90).sectionId(sectionId).suggestedSkillKey(key)
                .confidence(new BigDecimal("0.900")).reason("Evidence").status("PENDING").build();
    }
}
