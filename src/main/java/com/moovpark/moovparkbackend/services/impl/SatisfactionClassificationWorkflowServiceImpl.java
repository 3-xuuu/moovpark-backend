package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Review;
import com.moovpark.moovparkbackend.models.SatisfactionFeedbackClassification;
import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSentiment;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSourceType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionFeedbackClassificationRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.TestimonialRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.SatisfactionClassificationWorkflowService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class SatisfactionClassificationWorkflowServiceImpl implements SatisfactionClassificationWorkflowService {

    private static final int BATCH_SIZE = 20;
    private static final int REVIEW_CANDIDATE_LIMIT = 500;
    private static final int CHAT_PAGE_SIZE = 200;
    private static final int CHAT_CANDIDATE_LIMIT = 200;
    private static final Set<String> TOPICS = Set.of(
            "TEACHER", "CURRICULUM", "FACILITIES", "SCHEDULE", "TUITION", "COMMUNICATION", "SAFETY", "OTHER");
    private static final Set<String> LANGUAGES = Set.of("vi", "en", "th", "id", "ms", "zh", "fr", "es");

    private final SatisfactionFeedbackClassificationRepository classificationRepository;
    private final ReviewRepository reviewRepository;
    private final TestimonialRepository testimonialRepository;
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;
    private final AiServiceClient aiServiceClient;
    private final NotificationService notificationService;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    @Override
    public BatchResult runAll(LocalDateTime from) {
        BatchResult total = new BatchResult(0, 0, 0, 0, 0);
        for (Partner root : partnerRepository.findByParentIdIsNull()) {
            try {
                total = total.plus(runRoot(root.getId(), from));
            } catch (RuntimeException error) {
                log.warn("Satisfaction batch failed for root {}: {}", root.getId(), error.getMessage());
                total = total.plus(new BatchResult(0, 0, 0, 0, 1));
            }
        }
        return total;
    }

    @Override
    public BatchResult runRoot(Integer rootTenantId, LocalDateTime from) {
        Partner root = partnerRepository.findById(rootTenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Root tenant not found."));
        List<Integer> partnerIds = new ArrayList<>();
        partnerIds.add(rootTenantId);
        partnerIds.addAll(partnerRepository.findIdsByParentId(rootTenantId));
        List<Candidate> candidates = collectCandidates(rootTenantId, partnerIds, from);
        Map<Integer, List<Candidate>> byNode = new LinkedHashMap<>();
        candidates.forEach(candidate -> byNode.computeIfAbsent(candidate.branchId(), ignored -> new ArrayList<>()).add(candidate));

        int classified = 0;
        int skipped = 0;
        int alerts = 0;
        int failed = 0;
        String lang = normalizeLanguage(root.getSourceLang());
        for (var entry : byNode.entrySet()) {
            List<Candidate> nodeCandidates = entry.getValue();
            for (int offset = 0; offset < nodeCandidates.size(); offset += BATCH_SIZE) {
                List<Candidate> batch = nodeCandidates.subList(offset, Math.min(offset + BATCH_SIZE, nodeCandidates.size()));
                List<Claim> claims = new ArrayList<>();
                for (Candidate candidate : batch) {
                    SatisfactionFeedbackClassification claim = claim(rootTenantId, candidate);
                    if (claim == null) skipped++;
                    else claims.add(new Claim(candidate, claim));
                }
                if (claims.isEmpty()) continue;
                JsonNode response;
                try {
                    response = aiServiceClient.satisfactionClassification(aiBody(rootTenantId, entry.getKey(), lang, claims));
                } catch (RuntimeException error) {
                    classificationRepository.deleteAll(claims.stream().map(Claim::entity).toList());
                    failed += claims.size();
                    if (error instanceof BusinessException business
                            && "AI_CREDITS_EXHAUSTED".equals(business.getErrorCode())) {
                        return new BatchResult(candidates.size(), classified, skipped, alerts, failed);
                    }
                    continue;
                }
                try {
                    int batchAlerts = complete(claims, response);
                    classificationRepository.saveAllAndFlush(claims.stream().map(Claim::entity).toList());
                    classified += claims.size();
                    alerts += batchAlerts;
                    if (batchAlerts > 0) notifyManagers(rootTenantId, entry.getKey(), lang, batchAlerts);
                } catch (RuntimeException error) {
                    failed += claims.size();
                    log.error("Could not persist satisfaction classification for root {}: {}", rootTenantId, error.getMessage());
                }
            }
        }
        return new BatchResult(candidates.size(), classified, skipped, alerts, failed);
    }

    private List<Candidate> collectCandidates(Integer rootId, List<Integer> partnerIds, LocalDateTime from) {
        List<Candidate> result = new ArrayList<>();
        for (Review review : reviewRepository.findUnclassifiedSatisfactionCandidates(
                rootId, from, PageRequest.of(0, REVIEW_CANDIDATE_LIMIT))) {
            result.add(new Candidate(SatisfactionSourceType.REVIEW, String.valueOf(review.getId()),
                    review.getBranchId() == null ? rootId : review.getBranchId(), review.getRating(),
                    review.getComment(), review.getCreatedAt(), review.getTargetType().name(), review.getTargetId()));
        }
        for (Testimonial item : testimonialRepository
                .findByPartnerIdInAndSourceAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(partnerIds, "CUSTOMER", from)) {
            result.add(new Candidate(SatisfactionSourceType.TESTIMONIAL, String.valueOf(item.getId()),
                    item.getPartnerId(), item.getRating(), item.getContent(), item.getCreatedAt(), null, null));
        }
        collectChatCandidates(rootId, partnerIds, from, result);
        collectSurveyCandidates(rootId, from, result);
        return result;
    }

    /**
     * Khảo sát cuối khóa đã trả lời (§6.2 mục 6). Không có góp ý thì dựng câu tóm tắt từ 3 câu trả lời
     * để classifier vẫn gán được sentiment; rating = mức hài lòng chung. Gắn về CLASS như review lớp.
     */
    private void collectSurveyCandidates(Integer rootId, LocalDateTime from, List<Candidate> result) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT s.id, COALESCE(s.branch_id, s.root_tenant_id), s.overall_rating, s.teacher_rating,
                       s.continue_intent, s.comment, s.answered_at, s.class_id
                FROM course_end_surveys s
                WHERE s.root_tenant_id = :rootId AND s.status = 'ANSWERED' AND s.answered_at >= :from
                  AND NOT EXISTS (SELECT 1 FROM satisfaction_feedback_classifications c
                                  WHERE c.source_type = 'COURSE_SURVEY' AND c.source_id = CAST(s.id AS varchar))
                ORDER BY s.answered_at, s.id
                LIMIT :limit
                """).setParameter("rootId", rootId).setParameter("from", from)
                .setParameter("limit", REVIEW_CANDIDATE_LIMIT).getResultList();
        for (Object[] row : rows) {
            int overall = ((Number) row[2]).intValue();
            String comment = textOrNull(row[5] == null ? null : com.fasterxml.jackson.databind.node.TextNode.valueOf((String) row[5]));
            String text = "Course-end survey: overall " + overall + "/5, teacher " + ((Number) row[3]).intValue()
                    + "/5, plans to continue: " + row[4] + (comment == null ? "." : ". Comment: " + comment);
            LocalDateTime answeredAt = row[6] instanceof java.sql.Timestamp ts ? ts.toLocalDateTime() : (LocalDateTime) row[6];
            result.add(new Candidate(SatisfactionSourceType.COURSE_SURVEY, String.valueOf(((Number) row[0]).intValue()),
                    ((Number) row[1]).intValue(), overall, text, answeredAt, "CLASS", ((Number) row[7]).intValue()));
        }
    }

    private void collectChatCandidates(Integer rootId, List<Integer> partnerIds, LocalDateTime from,
                                       List<Candidate> result) {
        Long afterId = null;
        int collected = 0;
        while (collected < CHAT_CANDIDATE_LIMIT) {
            JsonNode feedback;
            try {
                feedback = aiServiceClient.satisfactionFeedback(
                        rootId, partnerIds, from, CHAT_PAGE_SIZE, afterId).path("items");
            } catch (RuntimeException error) {
                log.warn("Could not collect AI chat feedback for root {}: {}", rootId, error.getMessage());
                return;
            }
            if (!feedback.isArray() || feedback.isEmpty()) return;

            List<String> sourceIds = new ArrayList<>();
            long pageLastId = afterId == null ? 0L : afterId;
            for (JsonNode item : feedback) {
                long itemId = item.path("id").asLong(0L);
                if (itemId > 0L) {
                    sourceIds.add(String.valueOf(itemId));
                    pageLastId = Math.max(pageLastId, itemId);
                }
            }
            if (sourceIds.isEmpty() || (afterId != null && pageLastId <= afterId)) return;

            Set<String> existing = new LinkedHashSet<>(classificationRepository.findExistingSourceIds(
                    SatisfactionSourceType.CHAT_FEEDBACK, sourceIds));
            for (JsonNode item : feedback) {
                String sourceId = item.path("id").asText();
                if (existing.contains(sourceId) || !sourceIds.contains(sourceId)) continue;
                String text = textOrNull(item.get("comment"));
                String thumbs = item.path("thumbs").asText();
                if (text == null) {
                    text = "down".equals(thumbs)
                            ? "Negative AI chat feedback." : "Positive AI chat feedback.";
                }
                result.add(new Candidate(SatisfactionSourceType.CHAT_FEEDBACK, sourceId,
                        item.path("partnerId").asInt(rootId), "down".equals(thumbs) ? 1 : 5,
                        text, parseDateTime(item.path("createdAt").asText()), null, null));
                collected++;
                if (collected == CHAT_CANDIDATE_LIMIT) break;
            }
            afterId = pageLastId;
            if (feedback.size() < CHAT_PAGE_SIZE) return;
        }
    }

    private SatisfactionFeedbackClassification claim(Integer rootId, Candidate candidate) {
        if (classificationRepository.existsBySourceTypeAndSourceId(candidate.sourceType(), candidate.sourceId())) return null;
        try {
            return classificationRepository.saveAndFlush(SatisfactionFeedbackClassification.builder()
                    .rootTenantId(rootId).branchId(candidate.branchId()).sourceType(candidate.sourceType())
                    .sourceId(candidate.sourceId()).rating(candidate.rating()).feedbackAt(candidate.feedbackAt())
                    .targetType(candidate.targetType()).targetId(candidate.targetId())
                    .status("GENERATING").build());
        } catch (DataIntegrityViolationException duplicate) {
            return null;
        }
    }

    private Map<String, Object> aiBody(Integer rootId, Integer branchId, String lang, List<Claim> claims) {
        return Map.of(
                "root_id", rootId,
                "partner_id", branchId,
                "output_lang", lang,
                "items", claims.stream().map(claim -> Map.of(
                        "id", claim.candidate().sourceType() + ":" + claim.candidate().sourceId(),
                        "source", claim.candidate().sourceType().name(),
                        "rating", claim.candidate().rating(),
                        "text", claim.candidate().text())).toList());
    }

    private int complete(List<Claim> claims, JsonNode response) {
        JsonNode results = response.path("classifications");
        if (!results.isArray() || results.size() != claims.size()) {
            throw new BusinessException("AI satisfaction response changed batch coverage.");
        }
        String model = textOrNull(response.get("model"));
        Integer promptTokens = integerOrNull(response.path("usage").get("promptTokens"));
        Integer completionTokens = integerOrNull(response.path("usage").get("completionTokens"));
        int alerts = 0;
        for (int index = 0; index < claims.size(); index++) {
            Claim claim = claims.get(index);
            JsonNode output = results.get(index);
            String expectedId = claim.candidate().sourceType() + ":" + claim.candidate().sourceId();
            if (!expectedId.equals(output.path("id").asText())) {
                throw new BusinessException("AI satisfaction response changed source ids.");
            }
            List<String> topics = new ArrayList<>();
            output.path("topics").forEach(topic -> topics.add(topic.asText()));
            if (topics.isEmpty() || !TOPICS.containsAll(topics)) {
                throw new BusinessException("AI satisfaction response used an unknown topic.");
            }
            SatisfactionSentiment sentiment = SatisfactionSentiment.valueOf(output.path("sentiment").asText());
            SatisfactionFeedbackClassification entity = claim.entity();
            entity.setTopics(List.copyOf(topics));
            entity.setSentiment(sentiment);
            entity.setSummary(requiredText(output.get("summary")));
            entity.setStatus("CLASSIFIED");
            entity.setModel(model);
            entity.setPromptTokens(promptTokens);
            entity.setCompletionTokens(completionTokens);
            if (mustAlert(entity)) {
                entity.setAlertedAt(LocalDateTime.now());
                alerts++;
            }
        }
        return alerts;
    }

    private boolean mustAlert(SatisfactionFeedbackClassification entity) {
        return (entity.getRating() != null && entity.getRating() <= 2)
                || (entity.getSentiment() == SatisfactionSentiment.NEGATIVE
                && entity.getTopics().stream().anyMatch(Set.of("SAFETY", "TEACHER")::contains));
    }

    private void notifyManagers(Integer rootId, Integer nodeId, String lang, int count) {
        Set<Integer> recipients = new LinkedHashSet<>();
        partnerRepository.findById(nodeId).map(Partner::getUserId).ifPresent(recipients::add);
        staffRepository.findActiveWithUserByPartnerId(nodeId).stream()
                .filter(staff -> staff.getRole() == StaffRole.ACADEMIC)
                .map(staff -> staff.getUserId()).forEach(recipients::add);
        String subject = count == 1 ? "1 feedback needs attention" : count + " feedback items need attention";
        recipients.forEach(userId -> notificationService.notifyStaffUser(
                rootId, userId, StaffNotice.SATISFACTION_ALERT, subject, "/admin/satisfaction-insights"));
    }

    private String normalizeLanguage(String lang) {
        String value = lang == null ? "en" : lang.trim().toLowerCase(Locale.ROOT);
        return LANGUAGES.contains(value) ? value : "en";
    }

    private String requiredText(JsonNode node) {
        String value = textOrNull(node);
        if (value == null) throw AiServiceException.providerFailed("AI satisfaction response is missing summary.");
        return value;
    }

    private String textOrNull(JsonNode node) {
        return node == null || node.isNull() || node.asText().isBlank() ? null : node.asText().trim();
    }

    private Integer integerOrNull(JsonNode node) {
        return node == null || !node.isNumber() ? null : node.asInt();
    }

    private LocalDateTime parseDateTime(String value) {
        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (RuntimeException ignored) {
            return LocalDateTime.parse(value);
        }
    }

    private record Candidate(SatisfactionSourceType sourceType, String sourceId, Integer branchId,
                             Integer rating, String text, LocalDateTime feedbackAt, String targetType, Integer targetId) {}
    private record Claim(Candidate candidate, SatisfactionFeedbackClassification entity) {}
}
