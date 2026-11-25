package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.DataDeletionRequest;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import com.moovpark.moovparkbackend.repositories.DataDeletionRequestRepository;
import com.moovpark.moovparkbackend.services.DataDeletionRequestService;
import com.moovpark.moovparkbackend.services.DataRequestSlaJob;
import com.moovpark.moovparkbackend.services.impl.AttendanceServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * A13-03 / C9 (migration V90): xoá dữ liệu học viên theo bản đồ (ghi chú điểm danh, đơn nghỉ và file, người đón, ngày sinh), hạn
 * xử lý yêu cầu có nhắc chủ trung tâm, và phụ huynh xuất được dữ liệu của con.
 */
class DataRightsIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired DataDeletionRequestService deletions;
    @Autowired DataDeletionRequestRepository requestRepository;
    @Autowired DataRequestSlaJob slaJob;
    @Autowired AttendanceServiceImpl attendanceService;

    private final class Setup {
        final Partner root = rootCenter("DR" + uid());
        final User owner = ownerUserOf(root);
        final User teacher = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacher);
        final User parentUser = parentOf(root);
        final Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        final ClassEntity clazz;
        final Student student;

        Setup() {
            clazz = classOf(root);
            clazz.setTeacherId(teacherId);
            classRepository.save(clazz);
            student = studentOf(root, parent.getId());
            student.setDateOfBirth(LocalDate.of(2018, 7, 23));
            student.setPickupRestrictionNote("Court decision: father may not pick up");
            studentRepository.save(student);
            enrollStudent(student, clazz);
        }
    }

    private void fillLearningRecords(Setup s) {
        ClassSchedule session = scheduleOf(s.clazz, s.teacherId, s.root.getId());
        attendanceService.recordAttendance(session.getId(), s.student.getId(), s.teacherId, "PRESENT", "hay khoc, nghi tang dong");
        leaveRequestRepository.save(LeaveRequest.builder().classScheduleId(session.getId()).studentId(s.student.getId())
                .parentId(s.parent.getId()).customReason("Be bi sot xuat huyet")
                .attachmentUrl("leave-requests/giay-kham.jpg").build());
    }

    @Test
    @DisplayName("A13-03: yêu cầu mới có hạn xử lý theo cấu hình")
    void newRequestsGetADueDate() {
        Setup s = new Setup();

        DataDeletionRequest request = deletions.submit(s.parentUser.getId(), s.student.getId(), "please");

        assertThat(request.getDueAt()).isAfter(LocalDateTime.now().plusDays(29)).isBefore(LocalDateTime.now().plusDays(31));
    }

    @Test
    @DisplayName("A13-03: duyệt xoá → ghi chú điểm danh, lý do và ảnh đơn nghỉ, người đón, ghi chú hạn chế bị xoá; ngày sinh còn năm; trạng thái điểm danh giữ")
    void approvalPurgesTheLearningRecords() {
        Setup s = new Setup();
        fillLearningRecords(s);
        jdbc().update("INSERT INTO student_pickup_persons (student_id, full_name, relationship, phone) VALUES (?, 'Uncle Bao', 'UNCLE', '0900')",
                s.student.getId());
        var request = deletions.submit(s.parentUser.getId(), s.student.getId(), "delete");

        deletions.approveAndAnonymize(request.getId(), s.root.getId(), s.owner.getId(), "ok", false);

        assertThat(jdbc().queryForObject("SELECT note FROM attendances WHERE student_id = ?", String.class, s.student.getId())).isNull();
        assertThat(jdbc().queryForObject("SELECT status FROM attendances WHERE student_id = ?", String.class, s.student.getId()))
                .isEqualTo("PRESENT");
        assertThat(jdbc().queryForObject("SELECT custom_reason FROM leave_requests WHERE student_id = ?", String.class, s.student.getId())).isNull();
        assertThat(jdbc().queryForObject("SELECT attachment_url FROM leave_requests WHERE student_id = ?", String.class, s.student.getId())).isNull();
        assertThat(jdbc().queryForObject("SELECT COUNT(*) FROM student_pickup_persons WHERE student_id = ?", Integer.class, s.student.getId())).isZero();
        Student after = studentRepository.findById(s.student.getId()).orElseThrow();
        assertThat(after.getDateOfBirth()).isEqualTo(LocalDate.of(2018, 1, 1));
        assertThat(after.getPickupRestrictionNote()).isNull();
        assertThat(after.getFullName()).startsWith("Học viên đã xoá");
    }

    @Test
    @DisplayName("A13-03: job nhắc chủ trung tâm yêu cầu sắp/đã quá hạn đúng một lần")
    void slaJobRemindsOnce() {
        Setup s = new Setup();
        var overdue = deletions.submit(s.parentUser.getId(), s.student.getId(), "delete");
        overdue.setDueAt(LocalDateTime.now().minusDays(1));
        requestRepository.save(overdue);

        int first = slaJob.remind(LocalDateTime.now());
        int second = slaJob.remind(LocalDateTime.now());

        assertThat(first).isGreaterThanOrEqualTo(1);
        assertThat(second).isZero();
        assertThat(requestRepository.findById(overdue.getId()).orElseThrow().getSlaRemindedAt()).isNotNull();
        assertThat(requestRepository.findById(overdue.getId()).orElseThrow().getStatus()).isEqualTo(DataDeletionRequestStatus.PENDING);
    }

    @Test
    @DisplayName("A13-03: phụ huynh xuất dữ liệu của con (có ghi chú điểm danh, đơn nghỉ); phụ huynh khác bị chặn")
    void parentExportsTheirChildsData() throws Exception {
        Setup s = new Setup();
        fillLearningRecords(s);
        String url = "/api/app/students/" + s.student.getId() + "/data-export";

        var own = mockMvc.perform(get(url).header("Authorization", bearer(s.parentUser))).andReturn();
        var stranger = mockMvc.perform(get(url).header("Authorization", bearer(parentOf(s.root)))).andReturn();

        assertThat(own.getResponse().getStatus()).isEqualTo(200);
        JsonNode body = JSON.readTree(own.getResponse().getContentAsString());
        assertThat(body.at("/profile/fullName").asText()).isEqualTo(s.student.getFullName());
        assertThat(body.at("/attendance/0/note").asText()).isEqualTo("hay khoc, nghi tang dong");
        assertThat(body.at("/leaveRequests/0/custom_reason").asText()).isEqualTo("Be bi sot xuat huyet");
        assertThat(body.at("/profile/cccd").isMissingNode()).isTrue();
        assertThat(stranger.getResponse().getStatus()).isBetween(400, 404);
    }

    private org.springframework.jdbc.core.JdbcTemplate jdbc() {
        return jdbcTemplate;
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
}
