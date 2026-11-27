package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.CreateCourseRequest;
import com.moovpark.moovparkbackend.dto.request.AcademicRequests.UpdateCourseRequest;
import com.moovpark.moovparkbackend.dto.request.CertificateRequests.IssueCertificateRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.CertificateTemplate;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CertificateStudentRepository;
import com.moovpark.moovparkbackend.repositories.CertificateTemplateRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.services.AcademicService;
import com.moovpark.moovparkbackend.services.AttendanceService;
import com.moovpark.moovparkbackend.services.CertificateService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Retest production 16/11, phần B (học vụ): B-01 (khoá trùng tên, xoá khoá đang có lớp), B-06 (cấp chứng chỉ cho học
 * viên NOT_COMPLETED), B-12 (điểm danh hàng loạt không atomic), B-14 (đơn nghỉ khai sai con trả 500).
 */
class AcademicStabilityIT extends RoleAuditTestSupport {

    @Autowired AcademicService academicService;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired CertificateService certificateService;
    @Autowired CertificateTemplateRepository templateRepository;
    @Autowired CertificateStudentRepository certificateRepository;
    @Autowired AttendanceService attendanceService;

    // ── B-01 ────────────────────────────────────────────────────────────────

    private Integer courseIn(Integer programId, Integer partnerId, String title) {
        return academicService.createCourse(new CreateCourseRequest(title, "L1", 5, programId, null, null), null, partnerId).id();
    }

    private Integer programOf(Partner root) {
        return programRepository.save(AcademicProgram.builder().partnerId(root.getId()).name("P" + uid()).build()).getId();
    }

    private String codeOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException ex) {
            return ex.getErrorCode();
        }
        return null;
    }

    @Test
    @DisplayName("B-01: tạo hoặc đổi tên khoá trùng tên (không phân biệt hoa thường) trong cùng chương trình bị chặn")
    void duplicateCourseTitleIsRejected() {
        Partner root = rootCenter("B01a");
        Integer programId = programOf(root);
        Integer first = courseIn(programId, root.getId(), "Phonics Starter");
        Integer second = courseIn(programId, root.getId(), "Phonics Advanced");

        assertThat(codeOf(() -> courseIn(programId, root.getId(), "  phonics starter "))).isEqualTo("COURSE_TITLE_TAKEN");
        assertThat(codeOf(() -> academicService.updateCourse(second,
                new UpdateCourseRequest("PHONICS STARTER", "L1", 5, null, null), null, root.getId())))
                .isEqualTo("COURSE_TITLE_TAKEN");
        // Sửa các trường khác mà giữ nguyên tên của chính mình thì không tự trùng với chính nó.
        assertThat(codeOf(() -> academicService.updateCourse(first,
                new UpdateCourseRequest("Phonics Starter", "L2", 8, null, null), null, root.getId()))).isNull();
        // Cùng tên ở chương trình khác vẫn được.
        assertThat(codeOf(() -> courseIn(programOf(root), root.getId(), "Phonics Starter"))).isNull();
    }

    @Test
    @DisplayName("B-01: xoá khoá còn lớp đang mở bị chặn; đóng lớp xong thì xoá được")
    void courseWithOpenClassCannotBeDeleted() {
        Partner root = rootCenter("B01b");
        Integer courseId = courseIn(programOf(root), root.getId(), "Course " + uid());
        ClassEntity clazz = classOf(root);
        clazz.setCourseId(courseId);
        classRepository.save(clazz);

        assertThat(codeOf(() -> academicService.deleteCourse(courseId, root.getId()))).isEqualTo("COURSE_HAS_ACTIVE_CLASSES");
        assertThat(courseRepository.findById(courseId)).isPresent();

        clazz.setClosedAt(LocalDateTime.now());
        classRepository.save(clazz);
        academicService.deleteCourse(courseId, root.getId());
        assertThat(courseRepository.findById(courseId)).isEmpty();
    }

    // ── B-06 ────────────────────────────────────────────────────────────────

    private record CertFixture(Partner root, Integer templateId, ClassEntity clazz) {}

    private CertFixture certFixture() {
        Partner root = rootCenter("B06" + uid());
        CertificateTemplate template = templateRepository.save(
                CertificateTemplate.builder().rootTenantId(root.getId()).name("QA " + uid()).build());
        return new CertFixture(root, template.getId(), classOf(root));
    }

    private Student enrolledWith(CertFixture f, CompletionResult result) {
        Student student = studentOf(f.root(), null);
        enrollStudent(student, f.clazz());
        var enrollment = studentClassRepository.findByStudentIdAndClassId(student.getId(), f.clazz().getId()).orElseThrow();
        enrollment.setCompletionResult(result);
        studentClassRepository.save(enrollment);
        return student;
    }

    private IssueCertificateRequest issue(CertFixture f, Student s, String overrideReason) {
        return new IssueCertificateRequest(s.getId(), f.templateId(), f.clazz().getId(), "Certificate", null, null, null, overrideReason);
    }

    @Test
    @DisplayName("B-06: cấp chứng chỉ cho học viên NOT_COMPLETED không kèm lý do bị chặn")
    void notCompletedStudentCannotBeCertifiedWithoutAReason() {
        CertFixture f = certFixture();
        Student student = enrolledWith(f, CompletionResult.NOT_COMPLETED);

        assertThat(codeOf(() -> certificateService.issueCertificate(issue(f, student, null), f.root().getId(), null)))
                .isEqualTo("CERTIFICATE_NOT_ELIGIBLE");
        assertThat(codeOf(() -> certificateService.issueCertificate(issue(f, student, "   "), f.root().getId(), null)))
                .isEqualTo("CERTIFICATE_NOT_ELIGIBLE");
        assertThat(certificateRepository.existsByStudentIdAndClassIdAndTemplateIdNotNull(student.getId(), f.clazz().getId())).isFalse();
    }

    @Test
    @DisplayName("B-06: có lý do ghi đè thì cấp được và lý do được lưu cùng chứng chỉ")
    void overrideReasonIsRecordedOnTheCertificate() {
        CertFixture f = certFixture();
        Student student = enrolledWith(f, CompletionResult.NOT_COMPLETED);

        var issued = certificateService.issueCertificate(issue(f, student, "Học bù đủ buổi ngoài hệ thống"), f.root().getId(), null);

        CertificateStudent saved = certificateRepository.findById(issued.id()).orElseThrow();
        assertThat(saved.getEligibilityOverrideReason()).isEqualTo("Học bù đủ buổi ngoài hệ thống");
    }

    @Test
    @DisplayName("B-06 (Q2-b): chưa có kết luận hoàn thành hoặc không gắn lớp cũng phải có lý do ngoại lệ; có lý do thì cấp được")
    void withoutACompletedResultEveryIssueNeedsAReason() {
        CertFixture f = certFixture();
        Student notYetConcluded = enrolledWith(f, null);

        assertThat(codeOf(() -> certificateService.issueCertificate(issue(f, notYetConcluded, null), f.root().getId(), null)))
                .isEqualTo("CERTIFICATE_NOT_ELIGIBLE");
        // Không gắn lớp nên không có gì để kiểm điều kiện → cũng là ngoại lệ.
        var noClass = new IssueCertificateRequest(notYetConcluded.getId(), f.templateId(), null, "Certificate", null, null, null, null);
        assertThat(codeOf(() -> certificateService.issueCertificate(noClass, f.root().getId(), null)))
                .isEqualTo("CERTIFICATE_NOT_ELIGIBLE");

        var issued = certificateService.issueCertificate(issue(f, notYetConcluded, "Xin gấp để nộp hồ sơ du học"), f.root().getId(), null);
        assertThat(certificateRepository.findById(issued.id()).orElseThrow().getEligibilityOverrideReason())
                .isEqualTo("Xin gấp để nộp hồ sơ du học");
    }

    @Test
    @DisplayName("B-06 (Q2-b): cấp bằng tải ảnh cũng bị chặn khi chưa COMPLETED và không có lý do")
    void uploadedCertificateIsGatedToo() {
        CertFixture f = certFixture();
        Student student = enrolledWith(f, CompletionResult.NOT_COMPLETED);
        var image = new org.springframework.mock.web.MockMultipartFile("image", "c.png", "image/png", new byte[]{1, 2, 3});

        assertThat(codeOf(() -> certificateService.createCertificate(student.getId(), "Manual", image,
                f.clazz().getId(), null, f.root().getId(), null))).isEqualTo("CERTIFICATE_NOT_ELIGIBLE");
        assertThat(codeOf(() -> certificateService.createCertificate(student.getId(), "Manual", image,
                null, "   ", f.root().getId(), null))).isEqualTo("CERTIFICATE_NOT_ELIGIBLE");
    }

    @Test
    @DisplayName("B-06: học viên COMPLETED cấp bình thường, không cần lý do và không ghi lý do")
    void completedStudentIsCertifiedNormally() {
        CertFixture f = certFixture();
        Student student = enrolledWith(f, CompletionResult.COMPLETED);

        var issued = certificateService.issueCertificate(issue(f, student, null), f.root().getId(), null);

        assertThat(certificateRepository.findById(issued.id()).orElseThrow().getEligibilityOverrideReason()).isNull();
    }

    // ── B-12 ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("B-12: điểm danh hàng loạt có một dòng lỗi thì KHÔNG dòng nào được lưu; gửi lại lô đúng thì lưu hết")
    void bulkAttendanceIsAtomic() throws Exception {
        Partner root = rootCenter("B12");
        User teacherUser = teacherOf(root);
        Integer teacherId = teacherIdOf(teacherUser);
        ClassEntity clazz = classOf(root);
        clazz.setTeacherId(teacherId);
        classRepository.save(clazz);
        Student first = studentOf(root, null);
        Student second = studentOf(root, null);
        enrollStudent(first, clazz);
        enrollStudent(second, clazz);
        ClassSchedule schedule = scheduleOf(clazz, teacherId, root.getId());

        String bad = "{\"records\":[{\"scheduleId\":" + schedule.getId() + ",\"studentId\":" + first.getId()
                + ",\"status\":\"PRESENT\"},{\"scheduleId\":" + schedule.getId() + ",\"studentId\":" + second.getId()
                + ",\"status\":\"EXCUSED\"}]}";
        MvcResult failed = mockMvc.perform(post("/api/app/attendance/bulk").contentType(MediaType.APPLICATION_JSON)
                .content(bad).header("Authorization", bearer(teacherUser))).andReturn();
        assertThat(failed.getResponse().getStatus()).as(body(failed)).isEqualTo(400);
        assertThat(attendanceService.getBySchedule(schedule.getId())).isEmpty();

        String good = bad.replace("EXCUSED", "LATE");
        MvcResult ok = mockMvc.perform(post("/api/app/attendance/bulk").contentType(MediaType.APPLICATION_JSON)
                .content(good).header("Authorization", bearer(teacherUser))).andReturn();
        assertThat(ok.getResponse().getStatus()).as(body(ok)).isEqualTo(200);
        assertThat(attendanceService.getBySchedule(schedule.getId())).hasSize(2);
    }

    // ── B-14 ────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("B-14: phụ huynh gửi đơn nghỉ cho con của người khác → 403, không phải 500")
    void leaveRequestForSomeoneElsesChildIsForbiddenNotAServerError() throws Exception {
        Partner root = rootCenter("B14");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        User otherParentUser = parentOf(root);
        Integer otherParentId = parentRepository.findByUserId(otherParentUser.getId()).orElseThrow().getId();
        Student strangersChild = studentOf(root, otherParentId);
        ClassEntity clazz = classOf(root);
        enrollStudent(strangersChild, clazz);
        ClassSchedule schedule = scheduleOf(clazz, null, root.getId());

        MvcResult result = mockMvc.perform(multipart("/api/app/attendance/leave-requests")
                .param("classScheduleId", String.valueOf(schedule.getId()))
                .param("studentId", String.valueOf(strangersChild.getId()))
                .param("parentId", String.valueOf(parentId))
                .param("customReason", "ốm")
                .header("Authorization", bearer(parentUser))).andReturn();

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(403);
    }
}
