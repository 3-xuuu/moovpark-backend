package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentGrowthProfile;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.StudentGrowthProfileRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.DataDeletionRequestService;
import com.moovpark.moovparkbackend.services.VoiceNoteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AI_INSIGHTS_PROPOSAL §5.5: văn bản AI viết về trẻ phải đi theo yêu cầu xoá dữ liệu,
 * và nháp ghi chú giọng nói không được giữ tên thật của trẻ.
 */
class AiChildDataPrivacyIT extends RoleAuditTestSupport {

    @Autowired DataDeletionRequestService dataDeletionRequestService;
    @Autowired VoiceNoteService voiceNoteService;
    @Autowired StudentGrowthProfileRepository growthProfileRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;
    @MockBean AiServiceClient aiServiceClient;

    @Test
    void approvedDeletionPurgesAiTextAboutTheChildButKeepsStatistics() {
        Partner root = rootCenter("privacy");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        Student sibling = studentOf(root, parentId);
        User teacherUser = teacherOf(root);
        ClassEntity clazz = classOf(root);
        ClassSchedule schedule = scheduleOf(clazz, teacherIdOf(teacherUser), root.getId());

        growthProfile(root, child);
        growthProfile(root, sibling);
        jdbc.update("""
                INSERT INTO student_churn_risk_snapshots(root_tenant_id, student_id, assessment_week, assessed_at,
                    score, level, reason, approach, message_draft, status, handling_note)
                VALUES (?, ?, CURRENT_DATE, CURRENT_DATE, 60, 'HIGH', 'Child missed sessions', '["Call parent"]',
                    'Hello about the child', 'OPEN', 'Called on Monday')
                """, root.getId(), child.getId());
        Integer reviewId = jdbc.queryForObject("""
                INSERT INTO reviews(partner_id, parent_id, student_id, target_type, target_id, rating, comment, created_at)
                VALUES (?, ?, ?, 'CLASS', ?, 2, 'Comment', CURRENT_TIMESTAMP) RETURNING id
                """, Integer.class, root.getId(), parentId, child.getId(), clazz.getId());
        jdbc.update("""
                INSERT INTO satisfaction_feedback_classifications(root_tenant_id, source_type, source_id, rating,
                    feedback_at, topics, sentiment, summary, status)
                VALUES (?, 'REVIEW', ?, 2, CURRENT_TIMESTAMP, '["TEACHER"]', 'NEGATIVE', 'Parent worried about the child', 'CLASSIFIED')
                """, root.getId(), String.valueOf(reviewId));
        jdbc.update("""
                INSERT INTO voice_note_drafts(root_tenant_id, teacher_id, class_schedule_id, transcript, notes_json)
                VALUES (?, ?, ?, 'raw transcript', CAST(? AS jsonb))
                """, root.getId(), teacherIdOf(teacherUser), schedule.getId(),
                "[{\"studentId\":" + child.getId() + ",\"studentName\":\"x\",\"note\":\"Focused\"}]");

        var request = dataDeletionRequestService.submit(parentUser.getId(), child.getId(), "Delete my child's data");
        dataDeletionRequestService.approveAndAnonymize(request.getId(), root.getId(), ownerUserOf(root).getId(), "ok", false);

        assertThat(growthProfileRepository.findAll()).extracting(StudentGrowthProfile::getStudentId)
                .doesNotContain(child.getId()).contains(sibling.getId());
        Map<String, Object> churn = jdbc.queryForMap(
                "SELECT score, reason, approach, message_draft, handling_note FROM student_churn_risk_snapshots WHERE student_id = ?",
                child.getId());
        assertThat(churn.get("score")).isEqualTo(60);
        assertThat(churn.get("reason")).isNull();
        assertThat(churn.get("approach")).isEqualTo("[]");
        assertThat(churn.get("message_draft")).isNull();
        assertThat(churn.get("handling_note")).isNull();
        Map<String, Object> satisfaction = jdbc.queryForMap(
                "SELECT sentiment, summary FROM satisfaction_feedback_classifications WHERE source_id = ?",
                String.valueOf(reviewId));
        assertThat(satisfaction.get("sentiment")).isEqualTo("NEGATIVE");
        assertThat(satisfaction.get("summary")).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM voice_note_drafts WHERE class_schedule_id = ?",
                Integer.class, schedule.getId())).isZero();
    }

    @Test
    void voiceNotesReuseSameTranscriptRedraftNewOneAndStoreOnlyAliases() throws Exception {
        Partner root = rootCenter("voice");
        User teacherUser = teacherOf(root);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity clazz = classOf(root);
        ClassSchedule schedule = scheduleOf(clazz, teacherId, root.getId());
        Student child = studentOf(root, null);
        enrollStudent(child, clazz);
        when(aiServiceClient.voiceNotes(any())).thenReturn(objectMapper.readTree("""
                {"notes":[{"student_alias":"S1","note":"Focused well today."}]}
                """));

        String first = child.getFullName() + " focused well today";
        var draft = voiceNoteService.draft(root.getId(), teacherId, schedule.getId(), first);
        var retry = voiceNoteService.draft(root.getId(), teacherId, schedule.getId(), first);
        voiceNoteService.draft(root.getId(), teacherId, schedule.getId(), child.getFullName() + " helped a friend");

        assertThat(draft.notes()).singleElement().satisfies(item -> assertThat(item.studentId()).isEqualTo(child.getId()));
        assertThat(retry.notes()).isEqualTo(draft.notes());
        // Lần 1 + transcript mới = 2 lần gọi AI; retry cùng transcript không gọi lại (không trừ credit lần 2).
        verify(aiServiceClient, times(2)).voiceNotes(any());
        String stored = jdbc.queryForObject("SELECT transcript FROM voice_note_drafts WHERE class_schedule_id = ?",
                String.class, schedule.getId());
        assertThat(stored).isEqualTo("S1 helped a friend").doesNotContain(child.getFullName());
    }

    private void growthProfile(Partner root, Student student) {
        growthProfileRepository.saveAndFlush(StudentGrowthProfile.builder()
                .rootTenantId(root.getId())
                .studentId(student.getId())
                .status("APPROVED")
                .lang("en")
                .overview("The child grows through practical, age-appropriate learning experiences.")
                .skillInsights(List.of(new StudentGrowthProfile.SkillInsight("Logic", "UP", "Applies strategies.")))
                .learningStyle(List.of("Learns through examples."))
                .roadmap(List.of(new StudentGrowthProfile.RoadmapStep("1-3m", "Build routine.",
                        List.of("Practice."), List.of("Retell."), null)))
                .parentTips(List.of("Notice effort."))
                .evidenceSnapshot(Map.of())
                .skillTrends(Map.of("logic", "UP"))
                .candidateCourseIds(List.of())
                .model("mock")
                .generatedByUserId(ownerUserOf(root).getId())
                .build());
    }
}
