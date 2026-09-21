package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CertificateStudentRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.JobCategoryRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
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
 * Kiểm chứng 6 phát hiện của docs/ROLE-AUDIT.md bằng request thật qua toàn bộ
 * filter chain (JWT thật do JwtService ký, SecurityConfig thật, H2 in-memory).
 *
 * <p>Mỗi test ASSERT hành vi ĐÚNG (an toàn). Với code hiện tại, test nào FAIL
 * = phát hiện tương ứng là thật; test nào PASS = phát hiện là dương tính giả.
 * Không sửa code ứng dụng để test pass — mục đích là chụp ảnh hiện trạng.</p>
 */
// Khoá giả trong application-test.yml chỉ 52 byte; JwtService ký HS512 (cần ≥ 64 byte).
// Ghi đè riêng cho test này để phát hành được token thật — không đổi cấu hình dự án.
@SpringBootTest(properties = "application.security.jwt.secret-key="
        + "role-audit-verification-test-key-0123456789-0123456789-0123456789-0123456789")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleAuditVerificationIT {

    @Autowired MockMvc mockMvc;
    @Autowired JwtService jwtService;
    @Autowired TokenClaimsBuilder tokenClaimsBuilder;
    @Autowired TransactionTemplate transactionTemplate;

    @Autowired UserRepository userRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired StaffRepository staffRepository;
    @Autowired ParentRepository parentRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired CertificateStudentRepository certificateStudentRepository;
    @Autowired TranslationReviewRepository translationReviewRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired ClassRepository classRepository;
    @Autowired RegistrationRequestRepository registrationRequestRepository;
    @Autowired JobCategoryRepository jobCategoryRepository;

    /** Tạo nhân viên gửi email chào mừng (@Async) — không cần SMTP trong test. */
    @MockBean EmailService emailService;

    /**
     * Hạn mức gói tra bảng subscription_plans (cột jsonb) — H2 không tạo được bảng này
     * nên validator ném lỗi 500 TRƯỚC khi tới bước gán vai trò. Hạn mức không thuộc
     * phạm vi phân quyền đang kiểm chứng → mock cho qua.
     */
    @MockBean PlanQuotaValidator planQuotaValidator;

    // ─────────────────────────── fixtures ───────────────────────────

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User user(String prefix, UserRole role) {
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
    private Partner rootCenter(String name) {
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

    private Partner branchOf(Partner root, String name) {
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

    private User staffOf(Partner partner, StaffRole role) {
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

    private User parentOf(Partner partner) {
        User u = user("parent", UserRole.PARENT);
        Parent p = new Parent();
        p.setUserId(u.getId());
        p.setPartnerId(partner.getId());
        p.setFullName("Parent " + uid());
        parentRepository.save(p);
        return u;
    }

    private Student studentOf(Partner root, Integer parentId) {
        Student s = new Student();
        s.setFullName("Student " + uid());
        s.setRootTenantId(root.getId());
        s.setParentId(parentId);
        s.setStatus("Currently studying");
        return studentRepository.save(s);
    }

    private User ownerUserOf(Partner p) {
        return userRepository.findById(p.getUserId()).orElseThrow();
    }

    /**
     * JWT thật: cùng claims builder và cùng khoá ký như production. buildClaims chạm
     * quan hệ lazy (staff.partner) nên chạy trong transaction, giống AuthServiceImpl.
     */
    private String bearer(User u) {
        var claims = transactionTemplate.execute(tx -> tokenClaimsBuilder.buildClaims(u));
        return "Bearer " + jwtService.generateAccessToken(u, claims);
    }

    private String body(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString();
    }

    // ─────────────────────────── 1. H12 FO-3 ───────────────────────────

    @Test
    @DisplayName("1. H12 FO-3 — PARENT của tenant A đọc GET /api/certificates?partnerId=B phải bị 403")
    void parentCannotListCertificatesOfAnotherTenant() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User parentA = parentOf(a);

        // Chứng chỉ thuộc tenant B (student.rootTenantId = B).
        Student studentB = studentOf(b, null);
        String marker = "CERT-OF-B-" + uid();
        CertificateStudent cert = new CertificateStudent();
        cert.setStudentId(studentB.getId());
        cert.setTitle(marker);
        certificateStudentRepository.save(cert);

        MvcResult r = mockMvc.perform(get("/api/certificates")
                        .param("partnerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(parentA)))
                .andReturn();

        System.out.println("[1] status=" + r.getResponse().getStatus()
                + " leaked=" + body(r).contains(marker) + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "PARENT của tenant A không được đọc chứng chỉ của tenant B");
    }

    // ─────────────────────────── 2. H12 FO-2 ───────────────────────────

    @Test
    @DisplayName("2. H12 FO-2 — PARENT gọi GET /api/translation-reviews không được thấy dữ liệu tenant khác")
    void parentCannotSeeTranslationReviewsOfAnotherTenant() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User parentA = parentOf(a);

        String marker = "REVIEW-OF-B-" + uid();
        TranslationReview review = new TranslationReview();
        review.setEntityType("program");
        review.setEntityId(1);
        review.setFieldName("name");
        review.setPartnerId(b.getId());
        review.setSourceLang("vi");
        review.setSourceText(marker);
        review.setStatus(TranslationStatus.PENDING);
        translationReviewRepository.save(review);

        MvcResult r = mockMvc.perform(get("/api/translation-reviews")
                        .header("Authorization", bearer(parentA)))
                .andReturn();

        int status = r.getResponse().getStatus();
        boolean leaked = body(r).contains(marker);
        System.out.println("[2] status=" + status + " leaked=" + leaked + " body=" + body(r));
        assertFalse(leaked, "PARENT của tenant A không được thấy hàng chờ dịch của tenant B");
        assertTrue(status == 403 || status == 404,
                "PARENT không thuộc trung tâm nào — phải bị từ chối, không phải " + status);
    }

    // ─────────────────────────── 3. H11-R1 ───────────────────────────

    @Test
    @DisplayName("3. H11-R1 — chủ CENTER A gọi GET /api/partners/center/sub-partners?centerId=B phải bị 403")
    void ownerCannotListBranchesOfAnotherCenter() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        Partner branchB = branchOf(b, "B-branch");
        User ownerA = ownerUserOf(a);

        MvcResult r = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .param("centerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(ownerA)))
                .andReturn();

        System.out.println("[3] status=" + r.getResponse().getStatus()
                + " leaked=" + body(r).contains(branchB.getName()) + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Chủ trung tâm A không được liệt kê chi nhánh của trung tâm B");
    }

    // ─────────────────────────── 4. H11-R2 ───────────────────────────

    @Test
    @DisplayName("4. H11-R2 — nhân viên tenant A gọi GET /api/notifications?partnerId=B phải bị 403")
    void staffCannotReadNotificationsOfAnotherTenant() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User receptionA = staffOf(a, StaffRole.RECEPTION);

        String marker = "NOTIF-OF-B-" + uid();
        Notification n = new Notification();
        n.setPartnerId(b.getId());
        n.setTitle(marker);
        n.setMessage("internal message of B");
        n.setType("General");
        notificationRepository.save(n);

        MvcResult r = mockMvc.perform(get("/api/notifications")
                        .param("partnerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(receptionA)))
                .andReturn();

        System.out.println("[4] status=" + r.getResponse().getStatus()
                + " leaked=" + body(r).contains(marker) + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(),
                "Nhân viên tenant A không được đọc thông báo của tenant B");
    }

    // ─────────────────────────── 5. H5 ───────────────────────────

    @Test
    @DisplayName("5. H5 — HR tạo nhân viên với vai trò ACCOUNTANT phải bị 403")
    void hrCannotCreateAccountant() throws Exception {
        Partner a = rootCenter("A");
        User hrA = staffOf(a, StaffRole.HR);

        JobCategory cat = new JobCategory();
        cat.setGroupCode("OFFICE");
        cat.setCode("ACCOUNTANT-" + uid());
        cat.setSlug("accountant-" + uid());
        cat.setName("Kế toán");
        cat.setNeedsSystemAccount(true);
        cat.setActive(true);
        cat.setSortOrder(0);
        cat = jobCategoryRepository.save(cat);

        String newEmail = "new-accountant-" + uid() + "@test.local";
        String json = """
                {"fullName":"Kế toán do HR tạo","email":"%s","phone":"0900000000",
                 "position":"Accountant","role":"ACCOUNTANT","jobCategoryId":%d}
                """.formatted(newEmail, cat.getId());

        MvcResult r = mockMvc.perform(post("/api/partners/" + a.getId() + "/staff")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .header("Authorization", bearer(hrA)))
                .andReturn();

        boolean created = staffRepository.findWithUserByPartnerId(a.getId()).stream()
                .anyMatch(s -> s.getRole() == StaffRole.ACCOUNTANT);
        System.out.println("[5] status=" + r.getResponse().getStatus()
                + " accountantCreated=" + created + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus(), "HR không được cấp vai trò ACCOUNTANT");
        assertFalse(created, "Không được có nhân viên ACCOUNTANT do HR tạo");
    }

    // ─────────────────────────── 6. H1a ───────────────────────────

    @Test
    @DisplayName("6. H1a — POST /api/partner/registrations với status=CONFIRMED phải tạo đơn ở PENDING")
    void registrationStatusFromClientIsIgnored() throws Exception {
        Partner a = rootCenter("A");
        User receptionA = staffOf(a, StaffRole.RECEPTION);
        Student student = studentOf(a, null);

        ClassEntity clazz = new ClassEntity();
        clazz.setPartnerId(a.getId());
        clazz.setClassName("Class " + uid());
        clazz.setNumberOfSessions(10);
        clazz = classRepository.save(clazz);

        String json = """
                {"studentId":%d,"classId":%d,"status":"CONFIRMED","note":"client-supplied status"}
                """.formatted(student.getId(), clazz.getId());

        MvcResult r = mockMvc.perform(post("/api/partner/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json)
                        .header("Authorization", bearer(receptionA)))
                .andReturn();

        final Integer studentId = student.getId();
        final Integer classId = clazz.getId();
        RegistrationRequest saved = registrationRequestRepository.findAll().stream()
                .filter(x -> studentId.equals(x.getStudentId()) && classId.equals(x.getClassId()))
                .findFirst().orElse(null);

        System.out.println("[6] status=" + r.getResponse().getStatus()
                + " savedStatus=" + (saved == null ? null : saved.getStatus()) + " body=" + body(r));
        assertEquals(201, r.getResponse().getStatus(), "Tạo đơn phải thành công (201)");
        assertEquals(RegistrationStatus.PENDING, saved.getStatus(),
                "Trạng thái đơn mới phải luôn là PENDING bất kể client gửi gì");
    }
}
