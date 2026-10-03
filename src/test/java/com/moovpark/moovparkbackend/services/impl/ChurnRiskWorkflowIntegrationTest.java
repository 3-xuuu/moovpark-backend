package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.Dashboard;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.RiskSignal;
import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.StudentRisk;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentChurnRiskSnapshotRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.ChurnRiskService;
import com.moovpark.moovparkbackend.services.ChurnRiskWorkflowService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ChurnRiskWorkflowIntegrationTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 10, 5);

    @Autowired ChurnRiskWorkflowService workflowService;
    @Autowired StudentChurnRiskSnapshotRepository snapshotRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired UserRepository userRepository;
    @Autowired ObjectMapper objectMapper;
    @MockBean ChurnRiskService churnRiskService;
    @MockBean AiServiceClient aiServiceClient;
    @MockBean NotificationService notificationService;

    @Test
    void weeklyBatchClaimsOncePersistsAiSnapshotNotifiesBranchAndTracksHandling() throws Exception {
        Fixture fixture = fixture();
        Dashboard dashboard = dashboard(fixture.student());
        when(churnRiskService.assess(eq(fixture.root().getId()), eq(null), any(), any(LocalDate.class)))
                .thenReturn(dashboard);
        when(aiServiceClient.churnExplanation(any())).thenReturn(validAiResponse());

        var first = workflowService.runRoot(fixture.root().getId(), AS_OF);
        var second = workflowService.runRoot(fixture.root().getId(), AS_OF.plusDays(2));

        assertThat(first.createdSnapshots()).isEqualTo(1);
        assertThat(second.skippedDuplicates()).isEqualTo(1);
        verify(aiServiceClient, times(1)).churnExplanation(any());
        verify(notificationService).notifyStaffUser(fixture.root().getId(), fixture.branchOwner().getId(),
                StaffNotice.CHURN_RISK_READY, "1 students need review", "/admin/churn-risks");

        var snapshot = snapshotRepository.findAll().getFirst();
        assertThat(snapshot.getStatus()).isEqualTo(ChurnRiskHandlingStatus.OPEN);
        assertThat(snapshot.getAssessmentWeek()).isEqualTo(AS_OF);
        assertThat(snapshot.getReason()).contains(fixture.student().getFullName()).doesNotContain("{{child}}");
        assertThat(snapshot.getEvidenceCodes()).containsExactly("CONSECUTIVE_UNEXCUSED_ABSENCE");
        assertThat(snapshot.getModel()).isEqualTo("mock-churn");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> body = ArgumentCaptor.forClass(Map.class);
        verify(aiServiceClient).churnExplanation(body.capture());
        assertThat(body.getValue()).containsEntry("root_id", fixture.root().getId())
                .containsEntry("partner_id", fixture.branch().getId())
                .containsEntry("score", 30)
                .containsEntry("level", "MEDIUM");
        assertThat((List<Map<String, Object>>) body.getValue().get("signals"))
                .singleElement().satisfies(signal -> assertThat(signal)
                        .containsEntry("code", "CONSECUTIVE_UNEXCUSED_ABSENCE")
                        .containsEntry("points", 30));

        var page = workflowService.list(fixture.root().getId(), fixture.branch().getId(), null,
                ChurnRiskHandlingStatus.OPEN, "MEDIUM", PageRequest.of(0, 10));
        assertThat(page.getContent()).singleElement().satisfies(item ->
                assertThat(item.studentName()).isEqualTo(fixture.student().getFullName()));
        assertThat(workflowService.list(fixture.root().getId(), fixture.branch().getId(), null,
                null, "HIGH", PageRequest.of(0, 10))).isEmpty();
        assertThatThrownBy(() -> workflowService.get(snapshot.getId(), fixture.root().getId(), fixture.otherBranch().getId()))
                .isInstanceOf(ForbiddenException.class);

        var edited = workflowService.updateMessageDraft(snapshot.getId(),
                "Hello, we would like to listen and support Bé Minh together.",
                fixture.root().getId(), fixture.branch().getId());
        assertThat(edited.messageDraft()).contains("listen and support");

        var contacted = workflowService.updateStatus(snapshot.getId(), "CONTACTED", "Family called",
                fixture.root().getId(), fixture.branch().getId(), fixture.branchOwner().getId());
        assertThat(contacted.status()).isEqualTo("CONTACTED");
        assertThat(contacted.contactedAt()).isNotNull();
        var resolved = workflowService.updateStatus(snapshot.getId(), "RESOLVED", "Schedule adjusted",
                fixture.root().getId(), fixture.branch().getId(), fixture.branchOwner().getId());
        assertThat(resolved.status()).isEqualTo("RESOLVED");
        assertThatThrownBy(() -> workflowService.updateStatus(snapshot.getId(), "CONTACTED", null,
                fixture.root().getId(), fixture.branch().getId(), fixture.branchOwner().getId()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Invalid churn risk status transition");

        assertThat(workflowService.evaluateMaturedOutcomes(AS_OF.plusDays(60))).isEqualTo(1);
        var summary = workflowService.dashboard(fixture.root().getId(), fixture.branch().getId(), null,
                AS_OF.plusDays(60));
        assertThat(summary.totalSnapshots()).isEqualTo(1);
        assertThat(summary.resolvedCount()).isEqualTo(1);
        assertThat(summary.outcome60Days().contacted().evaluated()).isEqualTo(1);
        assertThat(summary.outcome60Days().contacted().retentionRatePercent()).isEqualTo(100.0);
        assertThat(summary.branches()).singleElement().satisfies(branch ->
                assertThat(branch.id()).isEqualTo(fixture.branch().getId()));
    }

    @Test
    void failedAiCallReleasesClaimSoUnbilledRunCanRetry() throws Exception {
        Fixture fixture = fixture();
        when(churnRiskService.assess(eq(fixture.root().getId()), eq(null), any(), eq(AS_OF)))
                .thenReturn(dashboard(fixture.student()));
        when(aiServiceClient.churnExplanation(any()))
                .thenThrow(new BusinessException("AI unavailable"))
                .thenReturn(validAiResponse());

        var failed = workflowService.runRoot(fixture.root().getId(), AS_OF);
        assertThat(failed.failedStudents()).isEqualTo(1);
        assertThat(snapshotRepository.findAll()).isEmpty();

        var retried = workflowService.runRoot(fixture.root().getId(), AS_OF);
        assertThat(retried.createdSnapshots()).isEqualTo(1);
        verify(aiServiceClient, times(2)).churnExplanation(any());
    }

    @Test
    void exhaustedCreditsStopRootAfterFirstStudent() {
        Fixture fixture = fixture();
        Student second = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(fixture.root().getId()).branchId(fixture.branch().getId())
                .fullName("Second Student").dateOfBirth(LocalDate.of(2018, 1, 1)).build());
        var firstRisk = dashboard(fixture.student()).students().getFirst();
        var secondRisk = new StudentRisk(second.getId(), second.getFullName(), firstRisk.score(),
                firstRisk.level(), firstRisk.signals());
        when(churnRiskService.assess(eq(fixture.root().getId()), eq(null), any(), eq(AS_OF)))
                .thenReturn(new Dashboard(AS_OF, 2, 2, List.of(firstRisk, secondRisk)));
        when(aiServiceClient.churnExplanation(any()))
                .thenThrow(new BusinessException("AI_CREDITS_EXHAUSTED", "No AI credits"));

        var result = workflowService.runRoot(fixture.root().getId(), AS_OF);

        assertThat(result.failedStudents()).isEqualTo(1);
        verify(aiServiceClient, times(1)).churnExplanation(any());
        verify(notificationService, never()).notifyStaffUser(any(), any(), any(), any(), any());
        assertThat(snapshotRepository.findAll()).isEmpty();
    }

    private Dashboard dashboard(Student student) {
        RiskSignal signal = new RiskSignal("CONSECUTIVE_UNEXCUSED_ABSENCE", 30,
                2, null, 2, AS_OF.minusDays(1));
        return new Dashboard(AS_OF, 1, 1,
                List.of(new StudentRisk(student.getId(), student.getFullName(), 30, "MEDIUM", List.of(signal))));
    }

    private com.fasterxml.jackson.databind.JsonNode validAiResponse() throws Exception {
        return objectMapper.readTree("""
                {
                  "reason":"Recent class attendance around {{child}} supports a calm conversation with the family.",
                  "evidence_codes":["CONSECUTIVE_UNEXCUSED_ABSENCE"],
                  "approach":["Contact the family privately and listen with care."],
                  "message_draft":"Hello, we would like to check how {{child}} feels about class. We value the family perspective and want to support a comfortable learning routine together.",
                  "model":"mock-churn",
                  "usage":{"promptTokens":900,"completionTokens":120}
                }
                """);
    }

    private Fixture fixture() {
        User rootOwner = user("root");
        User branchOwner = user("branch");
        User otherOwner = user("other");
        Partner root = partnerRepository.saveAndFlush(Partner.builder()
                .userId(rootOwner.getId()).name("Churn Root " + System.nanoTime())
                .type(PartnerType.CENTER).sourceLang("en").build());
        Partner branch = partnerRepository.saveAndFlush(Partner.builder()
                .userId(branchOwner.getId()).parentId(root.getId())
                .name("Churn Branch").type(PartnerType.PARTNER).build());
        Partner otherBranch = partnerRepository.saveAndFlush(Partner.builder()
                .userId(otherOwner.getId()).parentId(root.getId())
                .name("Other Branch").type(PartnerType.PARTNER).build());
        Student student = studentRepository.saveAndFlush(Student.builder()
                .rootTenantId(root.getId()).branchId(branch.getId())
                .fullName("Bé Minh").dateOfBirth(LocalDate.of(2017, 5, 1)).build());
        return new Fixture(root, branch, otherBranch, branchOwner, student);
    }

    private User user(String prefix) {
        return userRepository.saveAndFlush(User.builder()
                .username(prefix + "-churn-" + System.nanoTime() + "@test.local")
                .password("x").roles(Set.of(UserRole.PARTNER)).build());
    }

    private record Fixture(Partner root, Partner branch, Partner otherBranch,
                           User branchOwner, Student student) {}
}
