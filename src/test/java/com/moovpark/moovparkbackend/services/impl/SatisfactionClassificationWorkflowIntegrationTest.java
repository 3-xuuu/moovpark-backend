package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Review;
import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.models.SatisfactionFeedbackClassification;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSentiment;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSourceType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionFeedbackClassificationRepository;
import com.moovpark.moovparkbackend.repositories.TestimonialRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionMonthlySummaryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.SatisfactionClassificationWorkflowService;
import com.moovpark.moovparkbackend.services.SatisfactionInsightService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SatisfactionClassificationWorkflowIntegrationTest {

    @Autowired SatisfactionClassificationWorkflowService workflowService;
    @Autowired SatisfactionFeedbackClassificationRepository classificationRepository;
    @Autowired SatisfactionMonthlySummaryRepository monthlySummaryRepository;
    @Autowired SatisfactionInsightService satisfactionInsightService;
    @Autowired PartnerRepository partnerRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired TestimonialRepository testimonialRepository;
    @Autowired UserRepository userRepository;
    @Autowired ObjectMapper objectMapper;
    @MockBean AiServiceClient aiServiceClient;
    @MockBean NotificationService notificationService;

    @Test
    void classifiesAllSourcesOnceAndSendsSameDayAlert() throws Exception {
        Fixture fixture = fixture();
        Testimonial testimonial = testimonialRepository.saveAndFlush(Testimonial.builder()
                .partnerId(fixture.branch().getId()).customerName("Parent")
                .rating(1).content("Teacher safety concern").source("CUSTOMER").build());
        when(aiServiceClient.satisfactionFeedback(eq(fixture.root().getId()), any(), any(), eq(200), isNull()))
                .thenReturn(objectMapper.readTree("""
                        {"items":[{"id":501,"partnerId":%d,"thumbs":"down",
                        "comment":"Unsafe pickup phone 0901234567","createdAt":"2026-10-03T08:00:00Z"}]}
                        """.formatted(fixture.branch().getId())));
        when(aiServiceClient.satisfactionClassification(any())).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) ((Map<?, ?>) invocation.getArgument(0)).get("items");
            String firstId = (String) items.get(0).get("id");
            String secondId = (String) items.get(1).get("id");
            return objectMapper.readTree("""
                    {"classifications":[
                    {"id":"%s","topics":["TEACHER"],"sentiment":"NEGATIVE","summary":"Teacher concern."},
                    {"id":"%s","topics":["SAFETY"],"sentiment":"NEGATIVE","summary":"Pickup safety concern."}],
                    "model":"mock-satisfaction","usage":{"promptTokens":200,"completionTokens":50}}
                    """.formatted(firstId, secondId));
        });

        var first = workflowService.runRoot(fixture.root().getId(), LocalDateTime.of(2026, 1, 1, 0, 0));
        var second = workflowService.runRoot(fixture.root().getId(), LocalDateTime.of(2026, 1, 1, 0, 0));

        assertThat(first.classified()).isEqualTo(2);
        assertThat(first.alerts()).isEqualTo(2);
        assertThat(second.skipped()).isEqualTo(1);
        verify(aiServiceClient, times(1)).satisfactionClassification(any());
        verify(notificationService).notifyStaffUser(fixture.root().getId(), fixture.branchOwner().getId(),
                StaffNotice.SATISFACTION_ALERT, "2 feedback items need attention", "/admin/satisfaction-insights");

        assertThat(classificationRepository.findAll()).hasSize(2).allSatisfy(item -> {
            assertThat(item.getStatus()).isEqualTo("CLASSIFIED");
            assertThat(item.getSentiment()).isEqualTo(SatisfactionSentiment.NEGATIVE);
            assertThat(item.getAlertedAt()).isNotNull();
            assertThat(item.getModel()).isEqualTo("mock-satisfaction");
        });

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(aiServiceClient).satisfactionClassification(body.capture());
        assertThat(body.getValue()).containsEntry("root_id", fixture.root().getId())
                .containsEntry("partner_id", fixture.branch().getId());
        assertThat((List<Map<String, Object>>) body.getValue().get("items"))
                .extracting(item -> item.get("id"))
                .containsExactly("TESTIMONIAL:" + testimonial.getId(), "CHAT_FEEDBACK:501");
    }

    @Test
    void dashboardComputesNumbersAndMonthlySummaryChargesOnlyOnce() throws Exception {
        Fixture fixture = fixture();
        classificationRepository.saveAllAndFlush(IntStream.rangeClosed(1, 10)
                .mapToObj(index -> classified(fixture, String.valueOf(index), index <= 5 ? 5 : 1,
                        index <= 5 ? SatisfactionSentiment.POSITIVE : SatisfactionSentiment.NEGATIVE,
                        index <= 5 ? "Teacher support was valued." : "Communication needs attention."))
                .toList());
        when(aiServiceClient.satisfactionSummary(any())).thenReturn(objectMapper.readTree("""
                {"top_praises":["Families value teacher support."],
                "recurring_issues":["Communication needs follow-up."],
                "representative_quote_ids":["REVIEW:1","REVIEW:2"],
                "model":"mock-summary","usage":{"promptTokens":300,"completionTokens":60}}
                """));

        var dashboard = satisfactionInsightService.dashboard(fixture.root().getId(), null,
                fixture.branch().getId(), java.time.LocalDate.of(2026, 9, 1), java.time.LocalDate.of(2026, 9, 30));
        var first = satisfactionInsightService.generateMonthlySummary(fixture.root().getId(), null,
                fixture.branch().getId(), java.time.LocalDate.of(2026, 9, 1));
        var second = satisfactionInsightService.generateMonthlySummary(fixture.root().getId(), null,
                fixture.branch().getId(), java.time.LocalDate.of(2026, 9, 20));

        assertThat(dashboard.total()).isEqualTo(10);
        assertThat(dashboard.averageRating()).isEqualTo(3.0);
        assertThat(dashboard.positive()).isEqualTo(5);
        assertThat(dashboard.negative()).isEqualTo(5);
        assertThat(first.id()).isEqualTo(second.id());
        assertThat(monthlySummaryRepository.findAll()).hasSize(1);
        verify(aiServiceClient, times(1)).satisfactionSummary(any());
    }

    @Test
    void monthlySummaryRejectsTheMonthStillInProgress() {
        Fixture fixture = fixture();
        java.time.LocalDate currentMonth = java.time.LocalDate.now().withDayOfMonth(1);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> satisfactionInsightService.generateMonthlySummary(
                        fixture.root().getId(), null, fixture.branch().getId(), currentMonth))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class)
                .hasMessageContaining("completed month");
        verify(aiServiceClient, times(0)).satisfactionSummary(any());
    }

    @Test
    void reviewCandidateQueryMovesPastFiveHundredClassifiedRows() {
        Fixture fixture = fixture();
        List<Review> pendingReviews = IntStream.rangeClosed(1, 501)
                .<Review>mapToObj(index -> Review.builder()
                        .partnerId(fixture.root().getId()).branchId(fixture.branch().getId())
                        .parentId(index).studentId(index).targetType(ReviewTargetType.CLASS).targetId(index)
                        .rating(5).comment("Review " + index).build())
                .toList();
        List<Review> reviews = reviewRepository.saveAllAndFlush(pendingReviews);
        classificationRepository.saveAllAndFlush(reviews.subList(0, 500).stream()
                .map(review -> SatisfactionFeedbackClassification.builder()
                        .rootTenantId(fixture.root().getId()).branchId(fixture.branch().getId())
                        .sourceType(SatisfactionSourceType.REVIEW).sourceId(String.valueOf(review.getId()))
                        .rating(5).feedbackAt(review.getCreatedAt()).topics(List.of("TEACHER"))
                        .sentiment(SatisfactionSentiment.POSITIVE).summary("Done").status("CLASSIFIED").build())
                .toList());

        var candidates = reviewRepository.findUnclassifiedSatisfactionCandidates(
                fixture.root().getId(), LocalDateTime.now().minusDays(1), PageRequest.of(0, 500));

        assertThat(candidates).extracting(Review::getId).containsExactly(reviews.get(500).getId());
    }

    @Test
    void chatCollectionContinuesAfterFirstTwoHundredClassifiedRows() throws Exception {
        Fixture fixture = fixture();
        classificationRepository.saveAllAndFlush(IntStream.rangeClosed(1, 200)
                .mapToObj(index -> SatisfactionFeedbackClassification.builder()
                        .rootTenantId(fixture.root().getId()).branchId(fixture.branch().getId())
                        .sourceType(SatisfactionSourceType.CHAT_FEEDBACK).sourceId(String.valueOf(index))
                        .rating(5).feedbackAt(LocalDateTime.of(2026, 10, 1, 8, 0))
                        .topics(List.of("TEACHER")).sentiment(SatisfactionSentiment.POSITIVE)
                        .summary("Done").status("CLASSIFIED").build())
                .toList());
        var firstPage = objectMapper.createArrayNode();
        IntStream.rangeClosed(1, 200).forEach(index -> firstPage.addObject()
                .put("id", index).put("partnerId", fixture.branch().getId()).put("thumbs", "up")
                .put("comment", "Existing").put("createdAt", "2026-10-03T08:00:00Z"));
        var secondPage = objectMapper.createArrayNode();
        secondPage.addObject().put("id", 201).put("partnerId", fixture.branch().getId()).put("thumbs", "up")
                .put("comment", "New feedback").put("createdAt", "2026-10-03T09:00:00Z");
        when(aiServiceClient.satisfactionFeedback(eq(fixture.root().getId()), any(), any(), eq(200), isNull()))
                .thenReturn(objectMapper.createObjectNode().set("items", firstPage));
        when(aiServiceClient.satisfactionFeedback(eq(fixture.root().getId()), any(), any(), eq(200), eq(200L)))
                .thenReturn(objectMapper.createObjectNode().set("items", secondPage));
        when(aiServiceClient.satisfactionClassification(any())).thenReturn(objectMapper.readTree("""
                {"classifications":[{"id":"CHAT_FEEDBACK:201","topics":["TEACHER"],
                "sentiment":"POSITIVE","summary":"Helpful answer."}],
                "model":"mock-satisfaction","usage":{"promptTokens":20,"completionTokens":5}}
                """));

        var result = workflowService.runRoot(fixture.root().getId(), LocalDateTime.of(2026, 1, 1, 0, 0));

        assertThat(result.classified()).isEqualTo(1);
        assertThat(result.skipped()).isZero();
        assertThat(classificationRepository.existsBySourceTypeAndSourceId(
                SatisfactionSourceType.CHAT_FEEDBACK, "201")).isTrue();
        verify(aiServiceClient).satisfactionFeedback(
                eq(fixture.root().getId()), any(), any(), eq(200), eq(200L));
    }

    private SatisfactionFeedbackClassification classified(Fixture fixture, String id, int rating,
                                                            SatisfactionSentiment sentiment, String summary) {
        return SatisfactionFeedbackClassification.builder().rootTenantId(fixture.root().getId())
                .branchId(fixture.branch().getId()).sourceType(SatisfactionSourceType.REVIEW).sourceId(id)
                .rating(rating).feedbackAt(LocalDateTime.of(2026, 9, Integer.parseInt(id), 8, 0))
                .topics(List.of(sentiment == SatisfactionSentiment.POSITIVE ? "TEACHER" : "COMMUNICATION"))
                .sentiment(sentiment).summary(summary).status("CLASSIFIED").build();
    }

    private Fixture fixture() {
        User rootOwner = user("root");
        User branchOwner = user("branch");
        Partner root = partnerRepository.saveAndFlush(Partner.builder()
                .userId(rootOwner.getId()).name("Satisfaction Root " + System.nanoTime())
                .type(PartnerType.CENTER).sourceLang("en").build());
        Partner branch = partnerRepository.saveAndFlush(Partner.builder()
                .userId(branchOwner.getId()).parentId(root.getId())
                .name("Satisfaction Branch").type(PartnerType.PARTNER).build());
        return new Fixture(root, branch, branchOwner);
    }

    private User user(String prefix) {
        return userRepository.saveAndFlush(User.builder()
                .username(prefix + "-satisfaction-" + System.nanoTime() + "@test.local")
                .password("x").roles(Set.of(UserRole.PARTNER)).build());
    }

    private record Fixture(Partner root, Partner branch, User branchOwner) {}
}
