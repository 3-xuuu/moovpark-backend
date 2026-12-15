package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.AssignmentRepository;
import com.moovpark.moovparkbackend.repositories.CertificateStudentRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Fixture chung cho các test phân quyền đi qua toàn bộ filter chain
 * (JWT thật do JwtService ký, SecurityConfig thật, DB thật của profile test).
 *
 * <p>Hai lớp con:
 * <ul>
 *   <li>{@link RoleAuditRegressionIT} — lỗ hổng ĐÃ vá, chạy trong job CI chính, phải xanh.</li>
 *   <li>{@link RoleAuditVerificationIT} — lỗ hổng CHƯA vá (tag {@code known-vulnerabilities}),
 *       chạy ở job riêng được phép đỏ. Vá xong mục nào thì chuyển test sang lớp Regression.</li>
 * </ul>
 * Mỗi test ASSERT hành vi ĐÚNG (an toàn). Không sửa test để nó xanh.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class RoleAuditTestSupport {

    @Autowired MockMvc mockMvc;
    @Autowired JwtService jwtService;
    @Autowired TokenClaimsBuilder tokenClaimsBuilder;
    @Autowired TransactionTemplate transactionTemplate;

    @Autowired UserRepository userRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired ParentRepository parentRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired CertificateStudentRepository certificateStudentRepository;
    @Autowired TranslationReviewRepository translationReviewRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired ClassRepository classRepository;
    @Autowired RegistrationRequestRepository registrationRequestRepository;
    @Autowired ReportRepository reportRepository;
    @Autowired JobCategoryRepository jobCategoryRepository;
    @Autowired ClassScheduleRepository classScheduleRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.CheckInRepository checkInRepository;
    @Autowired com.moovpark.moovparkbackend.services.TenantClock supportClock;
    @Autowired AssignmentRepository assignmentRepository;
    @Autowired LeaveRequestRepository leaveRequestRepository;
    @Autowired StudentClassRepository studentClassRepository;

    /** Tạo nhân viên gửi email chào mừng (@Async) — không cần SMTP trong test. */
    @MockBean EmailService emailService;

    /**
     * Hạn mức gói tra bảng subscription_plans (cột jsonb) — H2 không tạo được bảng này
     * nên validator ném lỗi 500 TRƯỚC khi tới bước gán vai trò. Hạn mức không thuộc
     * phạm vi phân quyền đang kiểm chứng → mock cho qua.
     */
    @MockBean PlanQuotaValidator planQuotaValidator;

    // ─────────────────────────── fixtures ───────────────────────────

    protected String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected User user(String prefix, UserRole role) {
        User u = User.builder()
                .username(prefix + "-" + uid() + "@test.local")
                .email(prefix + "-" + uid() + "@test.local")
                .password("{noop}x")
                .fullName(prefix)
                .isActive(true)
                .roles(Set.of(role))
                .build();
        return userRepository.save(u);
    }

    /** Trung tâm gốc (CENTER) kèm tài khoản chủ. */
    protected Partner rootCenter(String name) {
        User owner = user("owner-" + name, UserRole.CENTER);
        Partner p = Partner.builder()
                .name(name + "-" + uid())
                .type(PartnerType.CENTER)
                .userId(owner.getId())
                .status(PartnerStatus.ACTIVATE)
                .planName("PRO")
                .build();
        return partnerRepository.save(p);
    }

    protected Partner branchOf(Partner root, String name) {
        User owner = user("branch-owner-" + name, UserRole.PARTNER);
        Partner p = Partner.builder()
                .name(name + "-" + uid())
                .type(PartnerType.PARTNER)
                .userId(owner.getId())
                .parentId(root.getId())
                .status(PartnerStatus.ACTIVATE)
                .planName("PRO")
                .build();
        return partnerRepository.save(p);
    }

    protected User staffOf(Partner partner, StaffRole role) {
        User u = user("staff-" + role.name().toLowerCase(), UserRole.valueOf(role.name()));
        Staff s = Staff.builder()
                .userId(u.getId())
                .partnerId(partner.getId())
                .role(role)
                .position(role.name())
                .isActive(true)
                .build();
        staffRepository.save(s);
        return u;
    }

    protected User teacherOf(Partner root) {
        User u = user("teacher", UserRole.TEACHER);
        Teacher t = Teacher.builder()
                .userId(u.getId())
                .rootTenantId(root.getId())
                .fullName("Teacher " + uid())
                .build();
        teacherRepository.save(t);
        return u;
    }

    protected User parentOf(Partner partner) {
        User u = user("parent", UserRole.PARENT);
        Parent p = new Parent();
        p.setUserId(u.getId());
        p.setPartnerId(partner.getId());
        p.setFullName("Parent " + uid());
        parentRepository.save(p);
        return u;
    }

    protected Student studentOf(Partner root, Integer parentId) {
        Student s = new Student();
        s.setFullName("Student " + uid());
        s.setRootTenantId(root.getId());
        s.setParentId(parentId);
        s.setStatus("Currently studying");
        return studentRepository.save(s);
    }

    protected User ownerUserOf(Partner p) {
        return userRepository.findById(p.getUserId()).orElseThrow();
    }

    /** Teacher entity id của user tạo bởi {@link #teacherOf}. */
    protected Integer teacherIdOf(User teacherUser) {
        return teacherRepository.findByUserId(teacherUser.getId()).orElseThrow().getId();
    }

    /** Buổi học thuộc {@code partnerId} (root hoặc chi nhánh), dạy bởi {@code teacherId}. */
    protected ClassSchedule scheduleOf(ClassEntity clazz, Integer teacherId, Integer partnerId) {
        ClassSchedule cs = new ClassSchedule();
        cs.setClassId(clazz.getId());
        cs.setTeacherId(teacherId);
        cs.setPartnerId(partnerId);
        cs.setDate(supportClock.today(partnerId));
        cs.setStartTime(java.time.LocalTime.of(9, 0));
        cs.setEndTime(java.time.LocalTime.of(10, 0));
        return classScheduleRepository.save(cs);
    }

    /**
     * Buổi đã dạy xong hôm nay (theo giờ trung tâm) kèm check-in của giáo viên — buổi đủ điều kiện trả lương theo buổi
     * (A10-01: chỉ trả buổi đã kết thúc và có check-in).
     */
    protected ClassSchedule taughtSession(ClassEntity clazz, Integer teacherId, Partner node) {
        ClassSchedule cs = scheduleOf(clazz, teacherId, node.getId());
        cs.setDate(supportClock.today(node.getId()));
        cs.setStartTime(java.time.LocalTime.MIDNIGHT);
        cs.setEndTime(java.time.LocalTime.of(0, 1));
        classScheduleRepository.save(cs);
        checkInRepository.save(com.moovpark.moovparkbackend.models.CheckIn.builder()
                .scheduleId(cs.getId()).teacherId(teacherId).build());
        return cs;
    }

    protected ClassEntity classOf(Partner node) {
        ClassEntity c = new ClassEntity();
        c.setPartnerId(node.getId());
        c.setClassName("Class " + uid());
        c.setNumberOfSessions(10);
        return classRepository.save(c);
    }

    /** Ghi danh {@code student} vào {@code clazz}, chưa rút (active) — cho scope theo lớp. */
    protected void enrollStudent(Student student, ClassEntity clazz) {
        studentClassRepository.save(StudentClass.builder()
                .studentId(student.getId())
                .classId(clazz.getId())
                .registrationDate(java.time.LocalDateTime.now())
                .status(com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.ACTIVE)
                .build());
    }

    /** Thông báo broadcast (không nhắm 1 người) — dùng cho test {@code NotificationScope}. */
    protected Notification notif(Partner root, String type, String title, Integer classId, Integer branchId) {
        Notification n = new Notification();
        n.setPartnerId(root.getId());
        n.setType(type);
        n.setTitle(title);
        n.setMessage("m");
        n.setClassId(classId);
        n.setBranchId(branchId);
        return notificationRepository.save(n);
    }

    /** Thông báo nhắm đích 1 user — dùng cho test {@code NotificationScope}. */
    protected Notification notifTo(Partner root, String type, String title, Integer recipientUserId) {
        Notification n = new Notification();
        n.setPartnerId(root.getId());
        n.setType(type);
        n.setTitle(title);
        n.setMessage("m");
        n.setRecipientUserId(recipientUserId);
        return notificationRepository.save(n);
    }

    /**
     * JWT thật: cùng claims builder và cùng khoá ký như production. buildClaims chạm
     * quan hệ lazy (staff.partner) nên chạy trong transaction, giống AuthServiceImpl.
     */
    protected String bearer(User u) {
        var claims = transactionTemplate.execute(tx -> tokenClaimsBuilder.buildClaims(u));
        return "Bearer " + jwtService.generateAccessToken(u, claims);
    }

    protected String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString();
    }

    /** POST /api/notifications/{id}/read với {@code caller}, trả về HTTP status. */
    protected int markReadStatus(Integer notificationId, User caller) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", bearer(caller)))
                .andReturn();
        return r.getResponse().getStatus();
    }
}
