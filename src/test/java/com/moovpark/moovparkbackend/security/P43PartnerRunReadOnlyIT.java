package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TeacherZoneAssignment;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.TeacherZoneAssignmentRepository;
import com.moovpark.moovparkbackend.services.AcademicScopeResolver;
import com.moovpark.moovparkbackend.services.StudentAccessContext;
import com.moovpark.moovparkbackend.services.StudentService;
import com.moovpark.moovparkbackend.services.ZoneScopeResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * P4.3 (docs/ROLE_FUNCTION_MAP.md §11.3 luật 3) — lớp, lịch, chương trình/khoá học và học viên
 * của đơn vị do công ty khác vận hành là của họ: người ở root (chủ, nhân viên gắn root) chỉ XEM.
 * Chính đơn vị đó và giáo viên của nó vẫn ghi được.
 */
class P43PartnerRunReadOnlyIT extends RoleAuditTestSupport {

    @Autowired ZoneScopeResolver zoneScopeResolver;
    @Autowired AcademicScopeResolver academicScopeResolver;
    @Autowired StudentService studentService;
    @Autowired TeacherZoneAssignmentRepository teacherZoneAssignmentRepository;
    @Autowired LeadRepository leadRepository;

    private Partner franchiseOf(Partner root) {
        Partner branch = branchOf(root, "fr");
        branch.setOperatedBy(OperatedBy.THIRD_PARTY);
        return partnerRepository.save(branch);
    }

    private Student studentHomedAt(Partner root, Partner home) {
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student student = studentOf(root, parentId);
        student.setBranchId(home.getId());
        student.setStatus(StudentStatus.CURRENTLY_STUDYING);
        return studentRepository.save(student);
    }

    @Test
    @DisplayName("P4.3f: lớp + bảng giá (ZoneScopeResolver) — root đọc được, không ghi được vào đơn vị đối tác")
    void classesOfPartnerUnitsAreReadOnlyForTheRoot() {
        Partner root = rootCenter("P43f");
        Partner franchise = franchiseOf(root);
        Partner own = branchOf(root, "own");

        assertThrows(ForbiddenException.class, () -> zoneScopeResolver.resolveForWrite(ownerUserOf(root), franchise.getId()));
        assertThrows(ForbiddenException.class,
                () -> zoneScopeResolver.resolveForWrite(staffOf(root, StaffRole.ACADEMIC), franchise.getId()),
                "Nhân viên gắn root cũng chỉ xem.");
        assertEquals(franchise.getId(), zoneScopeResolver.resolveForRead(ownerUserOf(root), franchise.getId()));
        assertEquals(own.getId(), zoneScopeResolver.resolveForWrite(ownerUserOf(root), own.getId()));
        assertEquals(franchise.getId(), zoneScopeResolver.resolveForWrite(ownerUserOf(franchise), null),
                "Chính đơn vị đối tác vẫn ghi lớp của mình.");
    }

    @Test
    @DisplayName("P4.3g: chương trình/khoá học — root không ghi; đơn vị đối tác và giáo viên của nó vẫn ghi")
    void academicCatalogOfPartnerUnitsIsReadOnlyForTheRoot() {
        Partner root = rootCenter("P43g");
        Partner franchise = franchiseOf(root);
        User teacher = teacherOf(root);
        teacherZoneAssignmentRepository.save(TeacherZoneAssignment.builder()
                .teacherId(teacherIdOf(teacher)).zoneId(franchise.getId()).build());

        assertThrows(ForbiddenException.class,
                () -> academicScopeResolver.resolveWritablePartnerId(ownerUserOf(root), franchise.getId()));
        assertEquals(franchise.getId(), academicScopeResolver.resolveWritablePartnerId(ownerUserOf(franchise), franchise.getId()));
        assertEquals(franchise.getId(), academicScopeResolver.resolveWritablePartnerId(teacher, franchise.getId()),
                "Ngữ cảnh giáo viên mang isRootNode=true — không được bị chặn nhầm.");
    }

    @Test
    @DisplayName("P4.3h: lịch học của đơn vị đối tác — root sửa/xoá bị 403")
    void schedulesOfPartnerUnitsAreReadOnlyForTheRoot() throws Exception {
        Partner root = rootCenter("P43h");
        Partner franchise = franchiseOf(root);
        ClassEntity clazz = classOf(franchise);
        ClassSchedule schedule = scheduleOf(clazz, teacherIdOf(teacherOf(root)), franchise.getId());

        int patchStatus = mockMvc.perform(patch("/api/schedules/" + schedule.getId())
                        .header("Authorization", bearer(ownerUserOf(root)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
                .andReturn().getResponse().getStatus();
        assertEquals(403, patchStatus);
        int deleteStatus = mockMvc.perform(delete("/api/schedules/" + schedule.getId())
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn().getResponse().getStatus();
        assertEquals(403, deleteStatus);
        assertTrue(classScheduleRepository.findById(schedule.getId()).isPresent());
    }

    @Test
    @DisplayName("P4.3i: học viên nhà ở đơn vị đối tác — root chỉ xem (editable=false), không sửa, không chuyển vào")
    void studentsOfPartnerUnitsAreReadOnlyForTheRoot() {
        Partner root = rootCenter("P43i");
        Partner franchise = franchiseOf(root);
        Partner own = branchOf(root, "own");
        Student partnerStudent = studentHomedAt(root, franchise);
        Student ownStudent = studentHomedAt(root, own);
        StudentAccessContext asRoot = new StudentAccessContext(root.getId(), false);

        var summaries = studentService.listStudents(asRoot);
        assertFalse(summaries.stream().filter(s -> s.id().equals(partnerStudent.getId())).findFirst().orElseThrow().editable());
        assertTrue(summaries.stream().filter(s -> s.id().equals(ownStudent.getId())).findFirst().orElseThrow().editable());

        assertThrows(ForbiddenException.class,
                () -> studentService.toggleStatus(partnerStudent.getId(), StudentStatus.CURRENTLY_STUDYING, asRoot));
        studentService.toggleStatus(ownStudent.getId(), StudentStatus.CURRENTLY_STUDYING, asRoot);

        StudentAccessContext asFranchise = new StudentAccessContext(franchise.getId(), false);
        studentService.toggleStatus(partnerStudent.getId(), StudentStatus.CURRENTLY_STUDYING, asFranchise);
    }

    @Test
    @DisplayName("P4.3j: lead đã giao cho đơn vị đối tác — pipeline root chỉ xem (partnerRun), đối tác vẫn xử lý")
    void leadsOfPartnerUnitsAreReadOnlyForTheRoot() throws Exception {
        Partner root = rootCenter("P43j");
        Partner franchise = franchiseOf(root);
        Lead lead = leadRepository.save(Lead.builder()
                .partnerId(root.getId()).sourcePartnerId(root.getId()).assignedPartnerId(franchise.getId())
                .parentName("PH " + uid()).build());

        String list = body(mockMvc.perform(get("/api/partner/leads").header("Authorization", bearer(ownerUserOf(root))))
                .andReturn());
        assertTrue(list.contains("\"partnerRun\":true"), "Root thấy lead của đối tác, có cờ chỉ xem.");

        assertEquals(403, stage(ownerUserOf(root), lead, "CONTACTED"), "Root không xử lý hộ lead của đối tác.");
        assertEquals(200, stage(ownerUserOf(franchise), lead, "CONTACTED"));
    }

    private int stage(User as, Lead lead, String stage) throws Exception {
        return mockMvc.perform(patch("/api/partner/leads/" + lead.getId() + "/stage")
                        .header("Authorization", bearer(as))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"stage\":\"" + stage + "\"}"))
                .andReturn().getResponse().getStatus();
    }
}
