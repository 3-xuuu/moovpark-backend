package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.request.ReportTemplateSkillSuggestionRequests.ReviewDecision;
import com.moovpark.moovparkbackend.dto.request.ReportTemplateSkillSuggestionRequests.ReviewRequest;
import com.moovpark.moovparkbackend.dto.response.ReportTemplateSkillSuggestionResponses.SkillSuggestionResponse;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;
import com.moovpark.moovparkbackend.models.ReportTemplateSkillSuggestion;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateSkillSuggestionRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.ReportTemplateSkillSuggestionService;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportTemplateSkillSuggestionServiceImpl implements ReportTemplateSkillSuggestionService {

    private static final Set<String> REVIEW_DECISIONS = Set.of("ACCEPT", "REJECT");

    private final ReportTemplateRepository templateRepository;
    private final ReportTemplateSkillSuggestionRepository suggestionRepository;
    private final SkillDimensionService skillDimensionService;
    private final AiServiceClient aiServiceClient;
    private final DelegationGuard delegationGuard;
    private final PlanQuotaValidator quotaValidator;

    @Override
    @Transactional
    public List<SkillSuggestionResponse> generate(Integer templateId, Integer rootTenantId, Integer branchId) {
        assertCanManage(rootTenantId, branchId);
        ReportTemplate template = ownedTemplate(templateId, rootTenantId, branchId);
        List<ReportTemplateSection> targets = template.getSections().stream()
                .filter(section -> section.getSkillKey() == null || section.getSkillKey().isBlank())
                .toList();
        Map<Integer, ReportTemplateSkillSuggestion> allBySection = suggestionRepository
                .findByTemplateIdOrderBySectionIdAsc(templateId).stream()
                .collect(Collectors.toMap(ReportTemplateSkillSuggestion::getSectionId, Function.identity(),
                        (left, right) -> left, LinkedHashMap::new));
        if (targets.isEmpty()) return toResponses(template, allBySection.values());

        var dimensions = skillDimensionService.getEffectiveDimensions(rootTenantId);
        Set<String> allowedKeys = dimensions.stream().map(d -> d.key()).collect(Collectors.toSet());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("root_id", rootTenantId);
        body.put("partner_id", branchId != null ? branchId : rootTenantId);
        body.put("skills", dimensions.stream().map(d -> Map.of("key", d.key(), "name", d.name())).toList());
        body.put("sections", targets.stream().map(section -> Map.of(
                "section_id", section.getId(),
                "heading", section.getHeading(),
                "criteria", section.getCriteria().stream().map(c -> c.getLabel()).toList()
        )).toList());

        JsonNode result = aiServiceClient.suggestSkillMappings(body);
        List<ParsedSuggestion> parsed = parseAndValidate(result, targets, allowedKeys);
        String model = result.path("model").asText(null);
        List<ReportTemplateSkillSuggestion> changed = new ArrayList<>();
        for (ParsedSuggestion item : parsed) {
            ReportTemplateSkillSuggestion suggestion = allBySection.computeIfAbsent(item.sectionId(), id ->
                    ReportTemplateSkillSuggestion.builder().templateId(templateId).sectionId(id).build());
            suggestion.setSuggestedSkillKey(item.skillKey());
            suggestion.setConfidence(item.confidence());
            suggestion.setReason(item.reason());
            suggestion.setStatus("PENDING");
            suggestion.setModel(model);
            suggestion.setReviewedBy(null);
            suggestion.setReviewedAt(null);
            changed.add(suggestion);
        }
        suggestionRepository.saveAll(changed);
        return toResponses(template, allBySection.values());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SkillSuggestionResponse> list(Integer templateId, Integer rootTenantId, Integer branchId) {
        ReportTemplate template = ownedTemplate(templateId, rootTenantId, branchId);
        return toResponses(template, suggestionRepository.findByTemplateIdOrderBySectionIdAsc(templateId));
    }

    @Override
    @Transactional
    public List<SkillSuggestionResponse> review(Integer templateId, ReviewRequest request,
                                                Integer rootTenantId, Integer branchId, Integer reviewerId) {
        assertCanManage(rootTenantId, branchId);
        ReportTemplate template = ownedTemplate(templateId, rootTenantId, branchId);
        Map<Integer, ReportTemplateSection> sections = template.getSections().stream()
                .collect(Collectors.toMap(ReportTemplateSection::getId, Function.identity()));
        Map<Integer, ReportTemplateSkillSuggestion> suggestions = suggestionRepository
                .findByTemplateIdOrderBySectionIdAsc(templateId).stream()
                .collect(Collectors.toMap(ReportTemplateSkillSuggestion::getSectionId, Function.identity()));

        Set<Integer> seen = new HashSet<>();
        LocalDateTime reviewedAt = LocalDateTime.now();
        for (ReviewDecision item : request.decisions()) {
            if (!seen.add(item.sectionId())) {
                throw new BusinessException("Duplicate skill suggestion review: " + item.sectionId());
            }
            ReportTemplateSection section = sections.get(item.sectionId());
            ReportTemplateSkillSuggestion suggestion = suggestions.get(item.sectionId());
            if (section == null || suggestion == null) {
                throw new BusinessException("No skill suggestion for template section: " + item.sectionId());
            }
            if (!"PENDING".equals(suggestion.getStatus())) {
                throw new BusinessException("Skill suggestion was already reviewed: " + item.sectionId());
            }
            String decision = item.decision().trim().toUpperCase(Locale.ROOT);
            if (!REVIEW_DECISIONS.contains(decision)) {
                throw new BusinessException("Skill suggestion decision must be ACCEPT or REJECT.");
            }
            if ("ACCEPT".equals(decision)) {
                String selected = item.skillKey() == null || item.skillKey().isBlank()
                        ? suggestion.getSuggestedSkillKey() : item.skillKey();
                if (selected == null || selected.isBlank()) {
                    throw new BusinessException("A skill key is required to accept an ambiguous suggestion.");
                }
                String canonical = skillDimensionService.validateOptionalCanonicalKey(selected);
                section.setSkillKey(canonical);
                suggestion.setSuggestedSkillKey(canonical);
                suggestion.setStatus("ACCEPTED");
            } else {
                if (item.skillKey() != null && !item.skillKey().isBlank()) {
                    throw new BusinessException("skillKey is only allowed when accepting a suggestion.");
                }
                suggestion.setStatus("REJECTED");
            }
            suggestion.setReviewedBy(reviewerId);
            suggestion.setReviewedAt(reviewedAt);
        }
        // The authoritative mapping is written only here, after an explicit ACCEPT decision.
        templateRepository.save(template);
        suggestionRepository.saveAll(seen.stream().map(suggestions::get).toList());
        return toResponses(template, suggestions.values());
    }

    private List<ParsedSuggestion> parseAndValidate(JsonNode result, List<ReportTemplateSection> targets,
                                                     Set<String> allowedKeys) {
        JsonNode rows = result == null ? null : result.get("suggestions");
        if (rows == null || !rows.isArray()) throw AiServiceException.providerFailed("AI skill mapping returned an invalid response.");
        Set<Integer> expected = targets.stream().map(ReportTemplateSection::getId).collect(Collectors.toSet());
        Set<Integer> seen = new HashSet<>();
        List<ParsedSuggestion> parsed = new ArrayList<>();
        for (JsonNode row : rows) {
            int sectionId = row.path("section_id").asInt(Integer.MIN_VALUE);
            if (!expected.contains(sectionId) || !seen.add(sectionId)) {
                throw AiServiceException.providerFailed("AI skill mapping returned an unknown or duplicate section: " + sectionId);
            }
            String key = row.hasNonNull("skill_key") ? row.get("skill_key").asText() : null;
            if (key != null && !allowedKeys.contains(key)) {
                throw AiServiceException.providerFailed("AI skill mapping returned an unknown canonical key: " + key);
            }
            double confidence = row.path("confidence").asDouble(-1);
            String reason = row.path("reason").asText("").trim();
            if (confidence < 0 || confidence > 1 || reason.isEmpty() || reason.length() > 500) {
                throw AiServiceException.providerFailed("AI skill mapping returned invalid confidence or reason.");
            }
            parsed.add(new ParsedSuggestion(sectionId, key, BigDecimal.valueOf(confidence), reason));
        }
        if (!seen.equals(expected)) throw new BusinessException("AI skill mapping did not cover every template section.");
        return parsed;
    }

    private void assertCanManage(Integer rootTenantId, Integer branchId) {
        quotaValidator.assertFeatureAllowed(PlanFeature.ADVANCED_REPORTS, rootTenantId);
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_REPORTS);
    }

    private ReportTemplate ownedTemplate(Integer templateId, Integer rootTenantId, Integer branchId) {
        return templateRepository.findWithSectionsByIdAndOwnScope(templateId, rootTenantId, branchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Report template not found or not editable: " + templateId));
    }

    private List<SkillSuggestionResponse> toResponses(ReportTemplate template,
                                                       java.util.Collection<ReportTemplateSkillSuggestion> suggestions) {
        Map<Integer, String> headings = template.getSections().stream()
                .collect(Collectors.toMap(ReportTemplateSection::getId, ReportTemplateSection::getHeading));
        return suggestions.stream()
                .sorted(Comparator.comparing(ReportTemplateSkillSuggestion::getSectionId))
                .map(s -> new SkillSuggestionResponse(
                        s.getId(), s.getSectionId(), headings.get(s.getSectionId()), s.getSuggestedSkillKey(),
                        s.getConfidence(), s.getReason(), s.getStatus(), s.getModel(), s.getReviewedBy(), s.getReviewedAt()))
                .toList();
    }

    private record ParsedSuggestion(Integer sectionId, String skillKey, BigDecimal confidence, String reason) {}
}
