package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.CriterionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SaveReportTemplateRequest;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionSkillMappingInput;
import com.moovpark.moovparkbackend.dto.request.ReportRequests.UpdateSectionSkillMappingsRequest;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReportTemplateSkillMappingTest {

    @Test
    void structuredTemplate_persistsOnlyValidatedCanonicalSkillKey() {
        ReportTemplateRepository repository = mock(ReportTemplateRepository.class);
        SkillDimensionService skillDimensionService = mock(SkillDimensionService.class);
        when(skillDimensionService.validateOptionalCanonicalKey(" Logic ")).thenReturn("logic");
        when(repository.save(any(ReportTemplate.class))).thenAnswer(invocation -> {
            ReportTemplate template = invocation.getArgument(0);
            template.setId(99);
            template.getSections().get(0).setId(100);
            return template;
        });
        ReportTemplateServiceImpl service = new ReportTemplateServiceImpl(
                repository, mock(DelegationGuard.class), mock(PlanQuotaValidator.class), skillDimensionService,
                mock(ReportTemplateUsageChecker.class));

        var result = service.createStructured(request(), 7, null);

        assertThat(result.sections()).singleElement().satisfies(section -> {
            assertThat(section.heading()).isEqualTo("Logical thinking");
            assertThat(section.skillKey()).isEqualTo("logic");
        });
        verify(skillDimensionService).validateOptionalCanonicalKey(" Logic ");
    }

    @Test
    void batchMapping_updatesOwnedSectionsWithoutRebuildingTemplate() {
        ReportTemplateRepository repository = mock(ReportTemplateRepository.class);
        SkillDimensionService skillDimensionService = mock(SkillDimensionService.class);
        ReportTemplateSection section = ReportTemplateSection.builder()
                .heading("Logical thinking").sortOrder(0).criteria(new java.util.ArrayList<>()).build();
        section.setId(100);
        ReportTemplate template = ReportTemplate.builder()
                .rootTenantId(7).title("Term report").sections(new java.util.ArrayList<>(List.of(section))).build();
        template.setId(99);
        when(repository.findWithSectionsByIdAndOwnScope(99, 7, null)).thenReturn(Optional.of(template));
        when(repository.save(template)).thenReturn(template);
        when(skillDimensionService.validateOptionalCanonicalKey("logic")).thenReturn("logic");
        ReportTemplateServiceImpl service = new ReportTemplateServiceImpl(
                repository, mock(DelegationGuard.class), mock(PlanQuotaValidator.class), skillDimensionService,
                mock(ReportTemplateUsageChecker.class));

        var result = service.updateSkillMappings(99,
                new UpdateSectionSkillMappingsRequest(List.of(new SectionSkillMappingInput(100, "logic"))),
                7, null);

        assertThat(result.sections()).singleElement().extracting(s -> s.skillKey()).isEqualTo("logic");
        assertThat(template.getSections()).singleElement().extracting(ReportTemplateSection::getSkillKey)
                .isEqualTo("logic");
    }

    private SaveReportTemplateRequest request() {
        return new SaveReportTemplateRequest(
                "Term report", null, null, null, null, null,
                null, null, null, "DRAFT",
                null, "PORTRAIT", "A4", null, null, null,
                null, null, null, null, null, null,
                List.of(new SectionInput("Logical thinking", " Logic ", null,
                        List.of(new CriterionInput("Builds a sequence", "CHECK", 0)))));
    }
}
