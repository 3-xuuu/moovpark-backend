package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.TeacherCoachingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Audit 2026-10-07 follow-ups: weekly summary history (F4.2) and review topics in coaching (§4.4). */
class AiInsightsFollowUpIT extends RoleAuditTestSupport {

    @Autowired JdbcTemplate jdbc;
    @Autowired TeacherCoachingService teacherCoachingService;

    @Test
    void rootOwnerReadsOnlyReadyWeeklySummaries() throws Exception {
        Partner root = rootCenter("weekly");
        Partner branch = branchOf(root, "weekly-branch");
        jdbc.update("""
                INSERT INTO executive_weekly_summaries(root_tenant_id, week_start, status, bullets_json, model)
                VALUES (?, DATE '2026-09-28', 'READY', ?, 'mock'), (?, DATE '2026-09-21', 'FAILED', NULL, NULL)
                """, root.getId(), "[{\"text\":\"Revenue kept growing this week.\",\"metric_codes\":[\"REVENUE\"]}]", root.getId());

        mockMvc.perform(get("/api/executive-summaries").header("Authorization", bearer(ownerUserOf(root))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].weekStart").value("2026-09-28"))
                .andExpect(jsonPath("$[0].weekEnd").value("2026-10-04"))
                .andExpect(jsonPath("$[0].bullets[0].metricCodes[0]").value("REVENUE"));
        mockMvc.perform(get("/api/executive-summaries").header("Authorization", bearer(ownerUserOf(branch))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/executive-summaries").header("Authorization", bearer(parentOf(root))))
                .andExpect(status().isForbidden());
    }

    @Test
    void coachingReadinessAddsClassifiedReviewTopicsAsEvidence() {
        Partner root = rootCenter("coach-topic");
        User teacherUser = teacherOf(root);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity clazz = classOf(root);
        clazz.setTeacherId(teacherId);
        classRepository.save(clazz);
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        LocalDate month = LocalDate.now().minusMonths(1).withDayOfMonth(1);

        Integer teacherReview = jdbc.queryForObject("""
                INSERT INTO reviews(partner_id, parent_id, student_id, target_type, target_id, rating, comment, created_at)
                VALUES (?, ?, ?, 'TEACHER', ?, 2, 'Needs clearer updates', ?) RETURNING id
                """, Integer.class, root.getId(), parentId, child.getId(), teacherId, month.plusDays(3).atStartOfDay());
        Integer classReview = jdbc.queryForObject("""
                INSERT INTO reviews(partner_id, parent_id, student_id, target_type, target_id, rating, comment, created_at)
                VALUES (?, ?, ?, 'CLASS', ?, 5, 'Great lessons', ?) RETURNING id
                """, Integer.class, root.getId(), parentId, child.getId(), clazz.getId(), month.plusDays(4).atStartOfDay());
        classify(root, teacherReview, "[\"COMMUNICATION\",\"TUITION\"]", "NEGATIVE");
        classify(root, classReview, "[\"TEACHER\"]", "POSITIVE");

        var readiness = teacherCoachingService.readiness(root.getId(), teacherId, month);

        assertThat(readiness.evidence()).extracting(TeacherCoachingResponses.Evidence::id)
                .contains("topic:COMMUNICATION", "topic:TEACHER")
                // Học phí không thuộc việc GV kiểm soát → không vào coaching.
                .doesNotContain("topic:TUITION");
        assertThat(readiness.evidence()).filteredOn(item -> item.id().equals("topic:COMMUNICATION"))
                .singleElement().satisfies(item -> assertThat(item.direction()).isEqualTo("negative"));
        assertThat(readiness.evidence()).filteredOn(item -> item.id().equals("topic:TEACHER"))
                .singleElement().satisfies(item -> assertThat(item.direction()).isEqualTo("positive"));
    }

    @Test
    void courseSurveyStatsCountResponseRateAndIntent() throws Exception {
        Partner root = rootCenter("survey-stats");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        ClassEntity clazz = classOf(root);
        for (String status : List.of("ANSWERED", "ANSWERED", "PENDING", "EXPIRED")) {
            Student child = studentOf(root, parentId);
            boolean answered = status.equals("ANSWERED");
            jdbc.update("""
                    INSERT INTO course_end_surveys(root_tenant_id, class_id, student_id, parent_id, status, overall_rating,
                        teacher_rating, continue_intent, answered_at, sent_at, expires_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '14 days')
                    """, root.getId(), clazz.getId(), child.getId(), parentId, status,
                    answered ? 4 : null, answered ? 5 : null, answered ? "YES" : null,
                    answered ? java.sql.Timestamp.valueOf(java.time.LocalDateTime.now()) : null);
        }

        mockMvc.perform(get("/api/satisfaction-insights/course-surveys").header("Authorization", bearer(ownerUserOf(root))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(4))
                .andExpect(jsonPath("$.answered").value(2))
                .andExpect(jsonPath("$.responseRate").value(50.0))
                .andExpect(jsonPath("$.averageOverall").value(4.0))
                .andExpect(jsonPath("$.continueYes").value(2));
        mockMvc.perform(get("/api/satisfaction-insights/course-surveys").header("Authorization", bearer(parentUser)))
                .andExpect(status().isForbidden());
    }

    private void classify(Partner root, Integer reviewId, String topics, String sentiment) {
        jdbc.update("""
                INSERT INTO satisfaction_feedback_classifications(root_tenant_id, source_type, source_id, rating,
                    feedback_at, topics, sentiment, summary, status)
                VALUES (?, 'REVIEW', ?, 3, CURRENT_TIMESTAMP, CAST(? AS jsonb), ?, 'Classified feedback', 'CLASSIFIED')
                """, root.getId(), String.valueOf(reviewId), topics, sentiment);
    }
}
