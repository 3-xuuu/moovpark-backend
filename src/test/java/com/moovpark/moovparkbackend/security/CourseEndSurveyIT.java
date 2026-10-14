package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.CourseEndSurveyService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AI_INSIGHTS_PROPOSAL §6.2 mục 6: khảo sát 3 câu khi lớp đóng. */
class CourseEndSurveyIT extends RoleAuditTestSupport {

    @Autowired CourseEndSurveyService surveyService;
    @Autowired JdbcTemplate jdbc;
    @MockBean NotificationService notificationService;

    @Test
    void closedClassSendsOneSurveyPerChildAndParentAnswersOnce() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        Partner root = rootCenter("survey");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        Student noParent = studentOf(root, null);
        ClassEntity closed = classOf(root);
        closed.setClosedAt(now.minusDays(1));
        classRepository.save(closed);
        ClassEntity open = classOf(root);
        ClassEntity longClosed = classOf(root);
        longClosed.setClosedAt(now.minusDays(30));
        classRepository.save(longClosed);
        enrollStudent(child, closed);
        enrollStudent(noParent, closed);
        enrollStudent(child, open);
        enrollStudent(child, longClosed);

        surveyService.sendForRecentlyClosedClasses(now);
        surveyService.sendForRecentlyClosedClasses(now);

        // Chỉ lớp vừa đóng, chỉ bé có phụ huynh có tài khoản, chạy lại không tạo/gửi lặp.
        var pending = surveyService.pendingForParent(parentId, now);
        assertThat(pending).singleElement().satisfies(item -> {
            assertThat(item.classId()).isEqualTo(closed.getId());
            assertThat(item.studentId()).isEqualTo(child.getId());
        });
        verify(notificationService, times(1)).notifyParentUser(eq(root.getId()), eq(parentUser.getId()), anyString(), anyString(), isNull());

        mockMvc.perform(get("/api/app/course-end-surveys/pending").header("Authorization", bearer(parentUser)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/app/course-end-surveys/pending").header("Authorization", bearer(teacherOf(root))))
                .andExpect(status().isForbidden());

        Integer surveyId = pending.get(0).id();
        User otherParent = parentOf(root);
        Integer otherParentId = parentRepository.findByUserId(otherParent.getId()).orElseThrow().getId();
        var answer = new CourseEndSurveyService.Answer(5, 4, "YES", "  Loved the robotics projects  ");
        assertThatThrownBy(() -> surveyService.answer(surveyId, otherParentId, answer, now))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> surveyService.answer(surveyId, parentId, new CourseEndSurveyService.Answer(6, 4, "YES", null), now))
                .isInstanceOf(BusinessException.class);

        surveyService.answer(surveyId, parentId, answer, now);
        assertThatThrownBy(() -> surveyService.answer(surveyId, parentId, answer, now))
                .isInstanceOf(BusinessException.class).hasMessageContaining("already been answered");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT status, overall_rating, continue_intent, comment FROM course_end_surveys WHERE id = ?", surveyId);
        assertThat(row).containsEntry("status", "ANSWERED").containsEntry("overall_rating", 5)
                .containsEntry("continue_intent", "YES").containsEntry("comment", "Loved the robotics projects");
        assertThat(surveyService.pendingForParent(parentId, now)).isEmpty();
    }

    @Test
    void unansweredSurveysExpireAfterTheOpenWindow() {
        LocalDateTime now = LocalDateTime.now();
        Partner root = rootCenter("survey-expiry");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        ClassEntity closed = classOf(root);
        closed.setClosedAt(now.minusDays(2));
        classRepository.save(closed);
        enrollStudent(child, closed);
        surveyService.sendForRecentlyClosedClasses(now);
        Integer surveyId = surveyService.pendingForParent(parentId, now).get(0).id();

        LocalDateTime later = now.plusDays(15);
        surveyService.sendForRecentlyClosedClasses(later);

        assertThat(jdbc.queryForObject("SELECT status FROM course_end_surveys WHERE id = ?", String.class, surveyId))
                .isEqualTo("EXPIRED");
        assertThatThrownBy(() -> surveyService.answer(surveyId, parentId,
                new CourseEndSurveyService.Answer(4, 4, "MAYBE", null), later)).isInstanceOf(BusinessException.class);
    }

    @Test
    void answersTurnIntoRenewalFollowUpWork() {
        LocalDateTime now = LocalDateTime.now();
        Partner root = rootCenter("survey-follow-up");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student willing = studentOf(root, parentId);
        Student leaving = studentOf(root, parentId);
        Student alreadyHandled = studentOf(root, parentId);
        ClassEntity ended = classOf(root);
        ended.setEndDate(now.toLocalDate().minusDays(1));
        classRepository.save(ended);
        enrollStudent(willing, ended);
        enrollStudent(leaving, ended);
        enrollStudent(alreadyHandled, ended);
        jdbc.update("INSERT INTO renewal_outcomes(root_tenant_id, student_id, from_class_id, outcome, reason) VALUES (?, ?, ?, 'CONSIDERING', 'staff note')",
                root.getId(), alreadyHandled.getId(), ended.getId());

        surveyService.sendForRecentlyClosedClasses(now);
        for (var survey : surveyService.pendingForParent(parentId, now)) {
            String intent = survey.studentId().equals(willing.getId()) ? "MAYBE" : "NO";
            surveyService.answer(survey.id(), parentId, new CourseEndSurveyService.Answer(4, 4, intent, "Moving abroad"), now);
        }

        // MAYBE → SALES được báo gọi lại, chưa ghi kết quả thay nhân viên.
        verify(notificationService, times(1)).notifyStaffRole(eq(root.getId()), eq(StaffRole.SALES),
                eq(StaffNotice.RENEWAL_FOLLOW_UP), anyString(), anyString());
        assertThat(jdbc.queryForList("SELECT 1 FROM renewal_outcomes WHERE student_id = ?", willing.getId())).isEmpty();
        // NO → ghi sẵn "không học tiếp" kèm lý do; kết quả nhân viên đã ghi thì giữ nguyên.
        assertThat(jdbc.queryForMap("SELECT outcome, reason FROM renewal_outcomes WHERE student_id = ? AND from_class_id = ?",
                leaving.getId(), ended.getId())).containsEntry("outcome", "NOT_CONTINUING").containsEntry("reason", "Moving abroad");
        assertThat(jdbc.queryForMap("SELECT outcome, reason FROM renewal_outcomes WHERE student_id = ? AND from_class_id = ?",
                alreadyHandled.getId(), ended.getId())).containsEntry("outcome", "CONSIDERING").containsEntry("reason", "staff note");
    }

    @Test
    void cohortClassSendsSurveyAfterItsEndDateWithoutBeingClosed() {
        LocalDateTime now = LocalDateTime.now();
        Partner root = rootCenter("survey-end-date");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        ClassEntity ended = classOf(root);
        ended.setEndDate(now.toLocalDate().minusDays(1));
        classRepository.save(ended);
        ClassEntity stillRunning = classOf(root);
        stillRunning.setEndDate(now.toLocalDate().plusDays(3));
        classRepository.save(stillRunning);
        enrollStudent(child, ended);
        enrollStudent(child, stillRunning);

        surveyService.sendForRecentlyClosedClasses(now);

        assertThat(surveyService.pendingForParent(parentId, now)).singleElement()
                .satisfies(item -> assertThat(item.classId()).isEqualTo(ended.getId()));
    }
}
