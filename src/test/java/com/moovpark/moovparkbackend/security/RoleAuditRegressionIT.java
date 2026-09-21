package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

/**
 * Regression cho các lỗ hổng ROLE-AUDIT ĐÃ vá. Chạy trong job CI chính — phải xanh.
 * Lịch sử: docs/ROLE-FIX-LOG.md.
 */
class RoleAuditRegressionIT extends RoleAuditTestSupport {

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
    @DisplayName("3. H11-R1 — GET /api/partners/center/sub-partners: centerId client gửi bị bỏ qua, chỉ thấy chi nhánh của mình")
    void ownerCannotListBranchesOfAnotherCenter() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        Partner branchA = branchOf(a, "A-branch");
        Partner branchB = branchOf(b, "B-branch");
        User ownerA = ownerUserOf(a);

        // Contract sau P0-2 (21/09/2026): endpoint KHÔNG nhận centerId; server lấy root từ JWT.
        // Vẫn gửi centerId=B như kẻ tấn công để chứng minh nó bị bỏ qua.
        MvcResult r = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .param("centerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(ownerA)))
                .andReturn();

        boolean leaked = body(r).contains(branchB.getName());
        System.out.println("[3] status=" + r.getResponse().getStatus()
                + " leaked=" + leaked + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
        assertFalse(leaked, "Chủ trung tâm A không được thấy chi nhánh của trung tâm B");
        assertTrue(body(r).contains(branchA.getName()), "Phải thấy chi nhánh của chính mình");
    }

    @Test
    @DisplayName("3b. H11-R1 — chủ chi nhánh gọi center/sub-partners phải bị 403 (chi nhánh không có chi nhánh con)")
    void branchOwnerCannotListBranches() throws Exception {
        Partner a = rootCenter("A");
        Partner branchA = branchOf(a, "A-branch");
        User branchOwner = ownerUserOf(branchA);

        MvcResult r = mockMvc.perform(get("/api/partners/center/sub-partners")
                        .header("Authorization", bearer(branchOwner)))
                .andReturn();

        System.out.println("[3b] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus());
    }

    // ─────────────────────────── 4. H11-R2 ───────────────────────────

    @Test
    @DisplayName("4. H11-R2 — GET /api/notifications?partnerId=B: nhân viên tenant A chỉ thấy thông báo của A")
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
        String markerA = "NOTIF-OF-A-" + uid();
        Notification nA = new Notification();
        nA.setPartnerId(a.getId());
        nA.setTitle(markerA);
        nA.setMessage("internal message of A");
        nA.setType("General");
        notificationRepository.save(nA);

        // Contract sau P0-1 (21/09/2026): partnerId client gửi KHÔNG phải phạm vi — server lấy
        // root từ Staff → Partner. Gửi partnerId=B để chứng minh nó bị bỏ qua.
        MvcResult r = mockMvc.perform(get("/api/notifications")
                        .param("partnerId", String.valueOf(b.getId()))
                        .header("Authorization", bearer(receptionA)))
                .andReturn();

        boolean leaked = body(r).contains(marker);
        System.out.println("[4] status=" + r.getResponse().getStatus()
                + " leaked=" + leaked + " body=" + body(r));
        assertEquals(200, r.getResponse().getStatus());
        assertFalse(leaked, "Nhân viên tenant A không được đọc thông báo của tenant B");
        assertTrue(body(r).contains(markerA), "Phải thấy thông báo của chính tenant A");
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

    @Test
    @DisplayName("1b. PARENT đọc GET /api/reports/{id} của con mình (APPROVED) → 200; của con người khác → 403")
    void parentReadsOwnChildReportOnly() throws Exception {
        Partner a = rootCenter("A");
        User parentA = parentOf(a);
        Integer parentId = parentRepository.findByUserId(parentA.getId()).orElseThrow().getId();
        Student ownChild = studentOf(a, parentId);
        Student otherChild = studentOf(a, null);
        Report own = reportRepository.save(Report.builder()
                .rootTenantId(a.getId()).studentId(ownChild.getId()).status("APPROVED").build());
        Report other = reportRepository.save(Report.builder()
                .rootTenantId(a.getId()).studentId(otherChild.getId()).status("APPROVED").build());

        MvcResult rOwn = mockMvc.perform(get("/api/reports/" + own.getId())
                .header("Authorization", bearer(parentA))).andReturn();
        MvcResult rOther = mockMvc.perform(get("/api/reports/" + other.getId())
                .header("Authorization", bearer(parentA))).andReturn();

        System.out.println("[1b] own=" + rOwn.getResponse().getStatus() + " other=" + rOther.getResponse().getStatus());
        assertEquals(200, rOwn.getResponse().getStatus(), "Đường đọc báo cáo của con mình phải còn sống sau P0-4/P0-5");
        assertEquals(403, rOther.getResponse().getStatus());
    }

    @Test
    @DisplayName("1c. PARENT đọc GET /api/certificates/{id} của con mình → 200; của con người khác → 403")
    void parentReadsOwnChildCertificateOnly() throws Exception {
        Partner a = rootCenter("A");
        User parentA = parentOf(a);
        Integer parentId = parentRepository.findByUserId(parentA.getId()).orElseThrow().getId();
        Student ownChild = studentOf(a, parentId);
        Student otherChild = studentOf(a, null);
        CertificateStudent own = new CertificateStudent();
        own.setStudentId(ownChild.getId()); own.setTitle("own"); own = certificateStudentRepository.save(own);
        CertificateStudent other = new CertificateStudent();
        other.setStudentId(otherChild.getId()); other.setTitle("other"); other = certificateStudentRepository.save(other);

        MvcResult rOwn = mockMvc.perform(get("/api/certificates/" + own.getId())
                .header("Authorization", bearer(parentA))).andReturn();
        MvcResult rOther = mockMvc.perform(get("/api/certificates/" + other.getId())
                .header("Authorization", bearer(parentA))).andReturn();

        System.out.println("[1c] own=" + rOwn.getResponse().getStatus() + " other=" + rOther.getResponse().getStatus());
        assertEquals(200, rOwn.getResponse().getStatus(), "Đường đọc chứng chỉ của con mình phải còn sống sau P0-4/P0-5");
        assertEquals(403, rOther.getResponse().getStatus());
    }

    @Test
    @DisplayName("1d. PARENT gọi GET /api/reports?partnerId=A (danh sách) → 403 ngay tại tầng route")
    void parentCannotListReports() throws Exception {
        Partner a = rootCenter("A");
        User parentA = parentOf(a);
        MvcResult r = mockMvc.perform(get("/api/reports").param("partnerId", String.valueOf(a.getId()))
                .header("Authorization", bearer(parentA))).andReturn();
        System.out.println("[1d] status=" + r.getResponse().getStatus());
        assertEquals(403, r.getResponse().getStatus());
    }

    // ─────────────────────────── 10. Assignments: list vs /{id} ───────────────────────────
    //
    // Kiem ke Lo 2 xep Assignments vao nhom "RIENG" vi ten ham khac nhau (assertPartnerInScope
    // cho danh sach, assertAssignmentReadable cho /{id}). Kiem tra thuc te: ca hai deu quy ve
    // CUNG mot nguon - AssignmentController.java:387-392 (assertPartnerInScope) goi
    // callerContextService.ownsNode; assertAssignmentReadable (:372-384) goi CHINH
    // assertPartnerInScope cho nhanh khong phai teacher, va cung phep so sanh teacherId cho
    // nhanh teacher (:327-333 requireTeacher). Khong ro - giu lam luoi.

    @Test
    @DisplayName("10a. Chéo tenant: owner/teacher tenant A đọc và xoá /api/assignments/{id} của tenant B → 403")
    void crossTenantCannotReadOrDeleteAssignment() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User ownerA = ownerUserOf(a);
        User teacherA = teacherOf(a);
        User teacherB = teacherOf(b);
        Integer teacherBId = teacherIdOf(teacherB);
        ClassEntity classB = classOf(b);
        ClassSchedule schedB = scheduleOf(classB, teacherBId, b.getId());
        Assignment asg = assignmentRepository.save(Assignment.builder()
                .classScheduleId(schedB.getId()).teacherId(teacherBId).title("ASG-OF-B-" + uid())
                .build());

        MvcResult rOwnerGet = mockMvc.perform(get("/api/assignments/" + asg.getId())
                        .header("Authorization", bearer(ownerA))).andReturn();
        MvcResult rOwnerDelete = mockMvc.perform(delete("/api/assignments/" + asg.getId())
                        .header("Authorization", bearer(ownerA))).andReturn();
        MvcResult rTeacherGet = mockMvc.perform(get("/api/assignments/" + asg.getId())
                        .header("Authorization", bearer(teacherA))).andReturn();

        System.out.println("[10a] ownerGet=" + rOwnerGet.getResponse().getStatus()
                + " ownerDelete=" + rOwnerDelete.getResponse().getStatus()
                + " teacherGet=" + rTeacherGet.getResponse().getStatus());
        assertEquals(403, rOwnerGet.getResponse().getStatus());
        assertEquals(403, rOwnerDelete.getResponse().getStatus());
        assertEquals(403, rTeacherGet.getResponse().getStatus());
    }

    @Test
    @DisplayName("10b. Trong tenant: teacher X không đọc được /{id} bài tập của teacher Y, và list của X không lộ bài của Y")
    void teacherCannotReadOrListOtherTeachersAssignment() throws Exception {
        Partner a = rootCenter("A");
        User teacherX = teacherOf(a);
        User teacherY = teacherOf(a);
        Integer teacherYId = teacherIdOf(teacherY);
        ClassEntity clazz = classOf(a);
        ClassSchedule sched = scheduleOf(clazz, teacherYId, a.getId());
        String marker = "ASG-OF-Y-" + uid();
        Assignment asg = assignmentRepository.save(Assignment.builder()
                .classScheduleId(sched.getId()).teacherId(teacherYId).title(marker).build());

        MvcResult rGet = mockMvc.perform(get("/api/assignments/" + asg.getId())
                        .header("Authorization", bearer(teacherX))).andReturn();
        MvcResult rList = mockMvc.perform(get("/api/assignments")
                        .param("partnerId", String.valueOf(a.getId()))
                        .header("Authorization", bearer(teacherX))).andReturn();

        boolean leakedInList = body(rList).contains(marker);
        System.out.println("[10b] get=" + rGet.getResponse().getStatus()
                + " listStatus=" + rList.getResponse().getStatus() + " leakedInList=" + leakedInList);
        assertEquals(403, rGet.getResponse().getStatus(), "Teacher X không được đọc bài tập do teacher Y tạo");
        assertFalse(leakedInList, "List của teacher X không được chứa bài tập của teacher Y");
    }

    @Test
    @DisplayName("10c. Trong tenant: nhân viên chi nhánh Z1 không đọc được /{id} bài tập của Z2, và list Z1 không lộ")
    void branchStaffCannotReadOrListSiblingBranchAssignment() throws Exception {
        Partner a = rootCenter("A");
        Partner z1 = branchOf(a, "Z1");
        Partner z2 = branchOf(a, "Z2");
        User staffZ1 = staffOf(z1, StaffRole.ACADEMIC);
        User teacherZ2 = teacherOf(a);
        Integer teacherZ2Id = teacherIdOf(teacherZ2);
        ClassEntity classZ2 = classOf(z2);
        ClassSchedule schedZ2 = scheduleOf(classZ2, teacherZ2Id, z2.getId());
        String marker = "ASG-OF-Z2-" + uid();
        Assignment asg = assignmentRepository.save(Assignment.builder()
                .classScheduleId(schedZ2.getId()).teacherId(teacherZ2Id).title(marker).build());

        MvcResult rGet = mockMvc.perform(get("/api/assignments/" + asg.getId())
                        .header("Authorization", bearer(staffZ1))).andReturn();
        MvcResult rList = mockMvc.perform(get("/api/assignments")
                        .param("partnerId", String.valueOf(z1.getId()))
                        .header("Authorization", bearer(staffZ1))).andReturn();

        boolean leakedInList = body(rList).contains(marker);
        System.out.println("[10c] get=" + rGet.getResponse().getStatus()
                + " listStatus=" + rList.getResponse().getStatus() + " leakedInList=" + leakedInList);
        assertEquals(403, rGet.getResponse().getStatus(), "Nhân viên Z1 không được đọc bài tập của Z2");
        assertFalse(leakedInList, "List của nhân viên Z1 không được chứa bài tập của Z2");
    }

    @Test
    @DisplayName("10d. Nhất quán: bài tập của chính teacher vừa nằm trong list vừa đọc được qua /{id}")
    void teacherOwnAssignmentIsBothListedAndReadable() throws Exception {
        Partner a = rootCenter("A");
        User teacherX = teacherOf(a);
        Integer teacherXId = teacherIdOf(teacherX);
        ClassEntity clazz = classOf(a);
        ClassSchedule sched = scheduleOf(clazz, teacherXId, a.getId());
        String marker = "ASG-OF-X-" + uid();
        Assignment asg = assignmentRepository.save(Assignment.builder()
                .classScheduleId(sched.getId()).teacherId(teacherXId).title(marker).build());

        MvcResult rGet = mockMvc.perform(get("/api/assignments/" + asg.getId())
                        .header("Authorization", bearer(teacherX))).andReturn();
        MvcResult rList = mockMvc.perform(get("/api/assignments")
                        .param("partnerId", String.valueOf(a.getId()))
                        .header("Authorization", bearer(teacherX))).andReturn();

        boolean inList = body(rList).contains(marker);
        System.out.println("[10d] get=" + rGet.getResponse().getStatus()
                + " listStatus=" + rList.getResponse().getStatus() + " inList=" + inList);
        assertEquals(200, rGet.getResponse().getStatus());
        assertTrue(inList, "List và /{id} phải khớp nhau cho chính bài tập của teacher");
    }

    // ────────────────── 11. Attendance leave-requests: list vs /{id}/approve ──────────────────
    //
    // Kiem ke Lo 2 xep muc nay vao nhom "RIENG" (list theo danh tinh, approve theo lich day).
    // Kiem tra thuc te: danh sach cho TEACHER la POST /leave-requests/by-class-schedules, kiem
    // bang assertTeacherSchedules (AttendanceController.java:363-371, so schedule.teacherId voi
    // teacher goi); approve/reject kiem bang assertAssignedTeacher
    // (AttendanceServiceImpl.java:290-294, CUNG phep so sanh schedule.getTeacherId()). Hai ham
    // khac ten nhung cung mot dieu kien - khong ro. Giu lam luoi.

    @Test
    @DisplayName("11a. Chéo tenant: teacher tenant A duyệt đơn nghỉ của tenant B → 403")
    void crossTenantTeacherCannotApproveForeignLeaveRequest() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        User teacherA = teacherOf(a);
        Integer teacherAId = teacherIdOf(teacherA);
        User teacherB = teacherOf(b);
        Integer teacherBId = teacherIdOf(teacherB);
        ClassEntity classB = classOf(b);
        ClassSchedule schedB = scheduleOf(classB, teacherBId, b.getId());
        Student studentB = studentOf(b, null);
        LeaveRequest lr = leaveRequestRepository.save(LeaveRequest.builder()
                .classScheduleId(schedB.getId()).studentId(studentB.getId())
                .status(LeaveRequestStatus.PENDING).build());

        MvcResult r = mockMvc.perform(put("/api/app/attendance/leave-requests/" + lr.getId() + "/approve")
                        .param("teacherId", String.valueOf(teacherAId))
                        .header("Authorization", bearer(teacherA))).andReturn();

        System.out.println("[11a] approve=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("11b. Trong tenant: teacher X không duyệt/không thấy đơn nghỉ của lớp teacher Y dạy")
    void teacherCannotApproveOrListLeaveRequestForClassTheyDontTeach() throws Exception {
        Partner a = rootCenter("A");
        User teacherX = teacherOf(a);
        Integer teacherXId = teacherIdOf(teacherX);
        User teacherY = teacherOf(a);
        Integer teacherYId = teacherIdOf(teacherY);
        ClassEntity clazz = classOf(a);
        ClassSchedule schedY = scheduleOf(clazz, teacherYId, a.getId());
        Student student = studentOf(a, null);
        LeaveRequest lr = leaveRequestRepository.save(LeaveRequest.builder()
                .classScheduleId(schedY.getId()).studentId(student.getId())
                .status(LeaveRequestStatus.PENDING).build());

        MvcResult rApprove = mockMvc.perform(put("/api/app/attendance/leave-requests/" + lr.getId() + "/approve")
                        .param("teacherId", String.valueOf(teacherXId))
                        .header("Authorization", bearer(teacherX))).andReturn();
        String listBody = "{\"classScheduleIds\":[" + schedY.getId() + "]}";
        MvcResult rList = mockMvc.perform(post("/api/app/attendance/leave-requests/by-class-schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(listBody)
                        .header("Authorization", bearer(teacherX))).andReturn();

        System.out.println("[11b] approve=" + rApprove.getResponse().getStatus()
                + " listStatus=" + rList.getResponse().getStatus());
        assertEquals(403, rApprove.getResponse().getStatus(), "Teacher X không dạy lớp này nên không được duyệt");
        assertEquals(403, rList.getResponse().getStatus(),
                "Người không duyệt được cũng không được thấy đơn qua danh sách — nhất quán");
    }

    @Test
    @DisplayName("11c. Nhất quán: teacher Y dạy đúng lớp vừa thấy đơn qua danh sách vừa duyệt được")
    void teacherWhoTeachesCanBothListAndApprove() throws Exception {
        Partner a = rootCenter("A");
        User teacherY = teacherOf(a);
        Integer teacherYId = teacherIdOf(teacherY);
        ClassEntity clazz = classOf(a);
        ClassSchedule schedY = scheduleOf(clazz, teacherYId, a.getId());
        Student student = studentOf(a, null);
        LeaveRequest lr = leaveRequestRepository.save(LeaveRequest.builder()
                .classScheduleId(schedY.getId()).studentId(student.getId())
                .status(LeaveRequestStatus.PENDING).build());

        String listBody = "{\"classScheduleIds\":[" + schedY.getId() + "]}";
        MvcResult rList = mockMvc.perform(post("/api/app/attendance/leave-requests/by-class-schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(listBody)
                        .header("Authorization", bearer(teacherY))).andReturn();
        MvcResult rApprove = mockMvc.perform(put("/api/app/attendance/leave-requests/" + lr.getId() + "/approve")
                        .param("teacherId", String.valueOf(teacherYId))
                        .header("Authorization", bearer(teacherY))).andReturn();

        boolean seenInList = body(rList).contains("\"id\":" + lr.getId());
        System.out.println("[11c] listStatus=" + rList.getResponse().getStatus() + " seenInList=" + seenInList
                + " approve=" + rApprove.getResponse().getStatus());
        assertEquals(200, rList.getResponse().getStatus());
        assertTrue(seenInList, "Teacher dạy đúng lớp phải thấy đơn trong danh sách");
        assertEquals(200, rApprove.getResponse().getStatus(), "Teacher dạy đúng lớp phải duyệt được");
    }

    // ─────────────────── 12. BankAccounts POST /pending/{branchId}/approve ───────────────────
    //
    // Ba lop chan doc lap: @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    // (BankAccountController.java:63-64,68-69,75-76) loai moi tai khoan Staff (RECEPTION/
    // ACCOUNTANT/... khong bao gio co role CENTER/COMPLEX - chi Partner/chu truong co) va
    // loai chu chi nhanh (role PARTNER); BankAccountServiceImpl.findChild (:315-321) kiem
    // branch.getParentId() == rootPartnerId truoc khi cho approve/reject. Khong ro - giu
    // lam luoi.

    @Test
    @DisplayName("12a. Chủ trung tâm A duyệt yêu cầu đổi tài khoản của chi nhánh thuộc trung tâm B")
    void rootCannotApproveForeignRootsBranchBankChange() throws Exception {
        Partner a = rootCenter("A");
        Partner b = rootCenter("B");
        Partner branchB = branchOf(b, "BranchB");
        withPendingBankChange(branchB);
        User ownerA = ownerUserOf(a);

        MvcResult r = mockMvc.perform(post("/api/partner/bank-accounts/pending/" + branchB.getId() + "/approve")
                        .header("Authorization", bearer(ownerA))).andReturn();

        System.out.println("[12a] approve=" + r.getResponse().getStatus() + " body=" + body(r));
        assertTrue(r.getResponse().getStatus() == 400 || r.getResponse().getStatus() == 403,
                "Chủ trung tâm A không được duyệt thay đổi tài khoản của chi nhánh trung tâm B");
    }

    @Test
    @DisplayName("12b. Chủ chi nhánh tự duyệt yêu cầu đổi tài khoản của chính mình → 403")
    void branchOwnerCannotSelfApprove() throws Exception {
        Partner a = rootCenter("A");
        Partner branch = branchOf(a, "Branch");
        withPendingBankChange(branch);
        User branchOwner = ownerUserOf(branch);

        MvcResult r = mockMvc.perform(post("/api/partner/bank-accounts/pending/" + branch.getId() + "/approve")
                        .header("Authorization", bearer(branchOwner))).andReturn();

        System.out.println("[12b] approve=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(403, r.getResponse().getStatus());
    }

    @Test
    @DisplayName("12c. Nhân viên ACCOUNTANT/RECEPTION của trung tâm gọi approve → 403")
    void staffCannotApproveBankAccountChange() throws Exception {
        Partner a = rootCenter("A");
        Partner branch = branchOf(a, "Branch2");
        withPendingBankChange(branch);
        User accountantA = staffOf(a, StaffRole.ACCOUNTANT);
        User receptionA = staffOf(a, StaffRole.RECEPTION);

        MvcResult rAcc = mockMvc.perform(post("/api/partner/bank-accounts/pending/" + branch.getId() + "/approve")
                        .header("Authorization", bearer(accountantA))).andReturn();
        MvcResult rRec = mockMvc.perform(post("/api/partner/bank-accounts/pending/" + branch.getId() + "/approve")
                        .header("Authorization", bearer(receptionA))).andReturn();

        System.out.println("[12c] accountant=" + rAcc.getResponse().getStatus()
                + " reception=" + rRec.getResponse().getStatus());
        assertEquals(403, rAcc.getResponse().getStatus());
        assertEquals(403, rRec.getResponse().getStatus());
    }

    private Partner withPendingBankChange(Partner branch) {
        branch.setPendingBankAccounts(java.util.List.of(
                new BankAccount("0123456789", "Test Bank", "Holder", null, true, "TESTBIN")));
        branch.setPendingBankAccountsSubmittedAt(java.time.LocalDateTime.now());
        return partnerRepository.save(branch);
    }

    // ─────────────────────── 13–16. Lô 2b: thông báo trong cùng tenant ───────────────────────
    //
    // ROLE-AUDIT #7 #8 #9 (phát hiện khi rà Lô 1, docs/ROLE-FIX-LOG.md): danh sách
    // (getNotifications/pageNotifications) chỉ khoá theo tenant, không khoá theo audience
    // (type) / lớp / chi nhánh — lệch với markAsRead (assertNotificationVisible), vốn có kiểm
    // đủ. Lô 2b gộp về MỘT rule (NotificationScope — Specification cho danh sách, matches()
    // cho một bản ghi). Mỗi test dưới đây đối chiếu: tập thông báo LIST trả về phải TRÙNG KHỚP
    // tập mà markAsRead (mark-read status 204 vs 403) cho qua — cùng persona, cùng dữ liệu.

    @Test
    @DisplayName("13. TEACHER — GET /api/notifications (paginated): tập list == tập markAsRead cho qua (audience + lớp)")
    void teacherPagedListMatchesMarkAsReadScope() throws Exception {
        Partner a = rootCenter("A");
        User teacherA = teacherOf(a);
        Integer teacherIdA = teacherIdOf(teacherA);
        ClassEntity ownClass = classOf(a);
        ownClass.setTeacherId(teacherIdA);
        classRepository.save(ownClass);
        ClassEntity otherClass = classOf(a);

        Notification ownClassNotif = notif(a, "teacher", "OWN-CLASS-" + uid(), ownClass.getId(), null);
        Notification broadcastNotif = notif(a, "teacher", "BROADCAST-" + uid(), null, null);
        Notification staffNotif = notif(a, "staff", "STAFF-" + uid(), null, null);
        Notification otherClassNotif = notif(a, "teacher", "OTHER-CLASS-" + uid(), otherClass.getId(), null);

        MvcResult r = mockMvc.perform(get("/api/notifications").header("Authorization", bearer(teacherA))).andReturn();
        String body = body(r);
        System.out.println("[13] body=" + body);

        assertTrue(body.contains(ownClassNotif.getTitle()), "Phải thấy thông báo lớp mình dạy");
        assertTrue(body.contains(broadcastNotif.getTitle()), "Phải thấy thông báo broadcast audience teacher");
        assertFalse(body.contains(staffNotif.getTitle()), "Không được thấy audience staff");
        assertFalse(body.contains(otherClassNotif.getTitle()), "Không được thấy lớp mình không dạy");

        assertEquals(204, markReadStatus(ownClassNotif.getId(), teacherA), "List có → markAsRead phải cho qua");
        assertEquals(204, markReadStatus(broadcastNotif.getId(), teacherA), "List có → markAsRead phải cho qua");
        assertEquals(403, markReadStatus(staffNotif.getId(), teacherA), "List không có → markAsRead phải chặn");
        assertEquals(403, markReadStatus(otherClassNotif.getId(), teacherA), "List không có → markAsRead phải chặn");
    }

    @Test
    @DisplayName("14. TEACHER — GET /api/notifications/all không truyền type: audience suy từ danh tính, không từ tham số client")
    void teacherLegacyListEnforcesAudienceByIdentityNotByClientParam() throws Exception {
        Partner a = rootCenter("A");
        User teacherA = teacherOf(a);
        Notification teacherNotif = notif(a, "teacher", "TEACHER-" + uid(), null, null);
        Notification staffNotif = notif(a, "staff", "STAFF-" + uid(), null, null);
        Notification parentNotif = notif(a, "parent", "PARENT-" + uid(), null, null);

        MvcResult r = mockMvc.perform(get("/api/notifications/all").header("Authorization", bearer(teacherA))).andReturn();
        String body = body(r);
        System.out.println("[14] body=" + body);

        assertTrue(body.contains(teacherNotif.getTitle()), "Phải thấy thông báo audience teacher");
        assertFalse(body.contains(staffNotif.getTitle()));
        assertFalse(body.contains(parentNotif.getTitle()));

        // Client cố tình gửi type=parent (audience khác) — vẫn phải bị bỏ qua, chỉ thấy teacher.
        MvcResult rWithType = mockMvc.perform(get("/api/notifications/all")
                        .param("type", "parent")
                        .header("Authorization", bearer(teacherA)))
                .andReturn();
        String bodyWithType = body(rWithType);
        System.out.println("[14b] type=parent body=" + bodyWithType);
        assertTrue(bodyWithType.contains(teacherNotif.getTitle()), "type=parent client gửi không được thắng danh tính teacher");
        assertFalse(bodyWithType.contains(parentNotif.getTitle()));
    }

    @Test
    @DisplayName("15. Nhân viên chi nhánh Z1 — GET /api/notifications/all: chỉ thấy thông báo do CHÍNH Z1 gửi, không thấy của Z2 hay root")
    void branchStaffLegacyListIsIsolatedFromSiblingBranchAndRoot() throws Exception {
        Partner a = rootCenter("A");
        Partner z1 = branchOf(a, "Z1");
        Partner z2 = branchOf(a, "Z2");
        User receptionZ1 = staffOf(z1, StaffRole.RECEPTION);
        ClassEntity classZ1 = classOf(z1);
        ClassEntity classZ2 = classOf(z2);

        Notification ownZ1Notif = notif(a, "parent", "NOTIF-OF-Z1-" + uid(), classZ1.getId(), z1.getId());
        Notification siblingZ2Notif = notif(a, "parent", "NOTIF-OF-Z2-" + uid(), classZ2.getId(), z2.getId());
        Notification rootBroadcast = notif(a, "parent", "NOTIF-OF-ROOT-" + uid(), null, null);

        MvcResult r = mockMvc.perform(get("/api/notifications/all").header("Authorization", bearer(receptionZ1))).andReturn();
        String body = body(r);
        System.out.println("[15] body=" + body);

        assertTrue(body.contains(ownZ1Notif.getTitle()), "Phải thấy thông báo chính chi nhánh mình gửi");
        assertFalse(body.contains(siblingZ2Notif.getTitle()), "Không được thấy thông báo chi nhánh Z2 gửi");
        assertFalse(body.contains(rootBroadcast.getTitle()), "Không được thấy broadcast của root (chỉ thấy của chính mình)");
    }

    @Test
    @DisplayName("16. PARENT — GET /api/app/notifications/for-parent: tập list == tập markAsRead cho qua (lớp của con)")
    void parentAppListMatchesMarkAsReadScope() throws Exception {
        Partner a = rootCenter("A");
        User parentUser = parentOf(a);
        Parent parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        Student child = studentOf(a, parent.getId());
        ClassEntity childClass = classOf(a);
        enrollStudent(child, childClass);
        ClassEntity otherClass = classOf(a);

        Notification childClassNotif = notif(a, "parent", "CHILD-CLASS-" + uid(), childClass.getId(), null);
        Notification broadcastNotif = notif(a, "parent", "BROADCAST-" + uid(), null, null);
        Notification teacherNotif = notif(a, "teacher", "TEACHER-ONLY-" + uid(), null, null);
        Notification otherClassNotif = notif(a, "parent", "OTHER-CLASS-" + uid(), otherClass.getId(), null);

        MvcResult r = mockMvc.perform(get("/api/app/notifications/for-parent")
                        .header("Authorization", bearer(parentUser)))
                .andReturn();
        String body = body(r);
        System.out.println("[16] body=" + body);

        assertTrue(body.contains(childClassNotif.getTitle()), "Phải thấy thông báo lớp của con");
        assertTrue(body.contains(broadcastNotif.getTitle()), "Phải thấy broadcast audience parent");
        assertFalse(body.contains(teacherNotif.getTitle()), "Không được thấy audience teacher");
        assertFalse(body.contains(otherClassNotif.getTitle()), "Không được thấy lớp con không học");

        assertEquals(204, markReadStatus(childClassNotif.getId(), parentUser));
        assertEquals(204, markReadStatus(broadcastNotif.getId(), parentUser));
        assertEquals(403, markReadStatus(teacherNotif.getId(), parentUser));
        assertEquals(403, markReadStatus(otherClassNotif.getId(), parentUser));
    }
}
