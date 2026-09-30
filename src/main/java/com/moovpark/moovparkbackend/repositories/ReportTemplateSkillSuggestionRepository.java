package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportTemplateSkillSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportTemplateSkillSuggestionRepository
        extends JpaRepository<ReportTemplateSkillSuggestion, Integer> {

    List<ReportTemplateSkillSuggestion> findByTemplateIdOrderBySectionIdAsc(Integer templateId);

    Optional<ReportTemplateSkillSuggestion> findByTemplateIdAndSectionId(Integer templateId, Integer sectionId);
}
