package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.services.EnrollmentService;
import com.moovpark.moovparkbackend.services.FreezeEndReminderJob;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L2 (migration V51): bảo lưu, quay lại, chuyển lớp, xem trước nghỉ học. Số buổi đi theo
 * thẻ: bảo lưu khoá thẻ, chuyển lớp đổi lớp của thẻ mà không đổi số dư.
 */
class EnrollmentChangeIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired SessionLedgerRepository ledgerRepository;
    @Autowired SessionLedgerService ledger;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired RegistrationService registrationService;
    @Autowired EnrollmentService enrollmentService;
    @Autowired FreezeEndReminderJob freezeEndReminderJob;

    private ClassEntity classWith(Partner node, Integer capacity) {
        ClassEntity c = classOf(node);
        c.setCapacity(capacity);
        return classRepository.save(c);
    }

    private MoovPassKey keyFor(Partner root, Student s, ClassEntity c, int sessions) {
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(c.getId()).studentId(s.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(sessions).remainingSessions(sessions)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        ledger.recordPurchase(key, sessions, "TEST", null, null, BigDecimal.ZERO, "SGD");
        return key;
    }

    private MvcResult postAs(String path, String json, User caller) throws Exception {
        var request = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                .contentType(MediaType.APPLICATION_JSON).header("Authorization", bearer(caller));
        if (json != null) request.content(json);
        return mockMvc.perform(request).andReturn();
    }

    private EnrollmentStatus statusOf(Student s, ClassEntity c) {
        return studentClassRepository.findByStudentIdAndClassId(s.getId(), c.getId()).orElseThrow().getStatus();
    }

    @Test
    @DisplayName("L2: bảo lưu → học viên rời lớp (nhả chỗ), thẻ bị khoá nhưng còn nguyên số buổi; quay lại thì thẻ mở lại")
    void freezeAndResume() throws Exception {
        Partner root = rootCenter("L2freeze");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        MoovPassKey key = keyFor(root, student, clazz, 8);
        User reception = staffOf(root, StaffRole.RECEPTION);

        MvcResult frozen = postAs("/api/partner/enrollments/freeze",
                "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId() + ",\"reason\":\"Family trip\"}", reception);

        assertThat(frozen.getResponse().getStatus()).isEqualTo(200);
        assertThat(statusOf(student, clazz)).isEqualTo(EnrollmentStatus.FROZEN);
        assertThat(studentClassRepository.countActiveByClassId(clazz.getId())).isZero();
        var locked = keyRepository.findById(key.getId()).orElseThrow();
        assertThat(locked.isRevoked()).isTrue();
        assertThat(locked.getRemainingSessions()).isEqualTo(8);

        MvcResult resumed = postAs("/api/partner/enrollments/unfreeze",
                "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId() + "}", reception);
        assertThat(resumed.getResponse().getStatus()).isEqualTo(200);
        assertThat(statusOf(student, clazz)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(keyRepository.findById(key.getId()).orElseThrow().isRevoked()).isFalse();
    }

    @Test
    @DisplayName("L2: bảo lưu nhả chỗ cho người đang chờ; quay lại khi lớp đã đầy → 400, chủ trung tâm vượt được khi nhập lý do")
    void resumingNeedsASeat() throws Exception {
        Partner root = rootCenter("L2seat");
        ClassEntity clazz = classWith(root, 1);
        Student holder = studentOf(root, null);
        enrollStudent(holder, clazz);
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student waiting = studentOf(root, parent.getId());
        RegistrationRequest queued = registrationService.registerClass(waiting.getId(), clazz.getId(), parent.getId());
        assertThat(queued.getStatus()).isEqualTo(RegistrationStatus.WAITLISTED);
        User reception = staffOf(root, StaffRole.RECEPTION);

        postAs("/api/partner/enrollments/freeze",
                "{\"studentId\":" + holder.getId() + ",\"classId\":" + clazz.getId() + ",\"reason\":\"x\"}", reception);

        // Chỗ vừa nhả → người đầu hàng chờ nhận lời mời.
        assertThat(registrationRequestRepository.findById(queued.getId()).orElseThrow()
                .hasLiveOffer(LocalDateTime.now())).isTrue();
        // Lớp 1 chỗ đang giữ cho lời mời → học viên bảo lưu chưa quay lại được.
        String resume = "{\"studentId\":" + holder.getId() + ",\"classId\":" + clazz.getId() + "}";
        assertThat(postAs("/api/partner/enrollments/unfreeze", resume, reception).getResponse().getStatus()).isEqualTo(400);
        assertThat(statusOf(holder, clazz)).isEqualTo(EnrollmentStatus.FROZEN);
        // Nhân viên không vượt được; chủ trung tâm vượt được khi có lý do.
        String override = "{\"studentId\":" + holder.getId() + ",\"classId\":" + clazz.getId()
                + ",\"capacityOverrideReason\":\"Sibling\"}";
        assertThat(postAs("/api/partner/enrollments/unfreeze", override, reception).getResponse().getStatus()).isEqualTo(403);
        assertThat(postAs("/api/partner/enrollments/unfreeze", override, ownerUserOf(root)).getResponse().getStatus()).isEqualTo(200);
        assertThat(statusOf(holder, clazz)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    @DisplayName("L2: chuyển lớp → thẻ sang lớp mới cùng số buổi còn lại; sổ ghi TRANSFER_OUT / IN triệt tiêu; số dư theo thẻ không đổi")
    void transferMovesTheKeyAndTheBalance() throws Exception {
        Partner root = rootCenter("L2transfer");
        Partner branch = branchOf(root, "b");
        ClassEntity from = classWith(root, 5);
        ClassEntity to = classWith(branch, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, from);
        MoovPassKey key = keyFor(root, student, from, 10);
        // Đã học 3 buổi.
        var live = keyRepository.findById(key.getId()).orElseThrow();
        live.setRemainingSessions(7);
        keyRepository.save(live);
        ledgerRepository.save(com.moovpark.moovparkbackend.models.SessionLedgerEntry.builder()
                .studentId(student.getId()).classId(from.getId()).moovPassKeyId(key.getId())
                .entryType(com.moovpark.moovparkbackend.models.enums.LedgerEntryType.ADJUST).quantity(-3).reason("used").build());

        MvcResult result = postAs("/api/partner/enrollments/transfer",
                "{\"studentId\":" + student.getId() + ",\"fromClassId\":" + from.getId() + ",\"toClassId\":" + to.getId()
                        + ",\"reason\":\"New schedule\"}", ownerUserOf(root));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(JSON.readTree(body(result)).get("movedSessions").asInt()).isEqualTo(7);
        assertThat(statusOf(student, from)).isEqualTo(EnrollmentStatus.WITHDRAWN);
        assertThat(statusOf(student, to)).isEqualTo(EnrollmentStatus.ACTIVE);
        var moved = keyRepository.findById(key.getId()).orElseThrow();
        assertThat(moved.getClassId()).isEqualTo(to.getId());
        assertThat(moved.getRemainingSessions()).isEqualTo(7);
        assertThat(ledger.balanceOfEnrollment(student.getId(), from.getId())).isZero();
        assertThat(ledger.balanceOfEnrollment(student.getId(), to.getId())).isEqualTo(7);
        assertThat(ledger.findKeysOutOfBalance()).noneMatch(row -> key.getId().equals(row[0]));
    }

    @Test
    @DisplayName("L2: chuyển vào lớp đã đầy → 400; cùng lớp → 400; học viên không đang học → 400 TRANSFER_SOURCE_INACTIVE; lớp của trung tâm khác → 404")
    void transferGuards() throws Exception {
        Partner root = rootCenter("L2guards");
        ClassEntity from = classWith(root, 5);
        ClassEntity full = classWith(root, 1);
        enrollStudent(studentOf(root, null), full);
        Student student = studentOf(root, null);
        enrollStudent(student, from);
        User owner = ownerUserOf(root);
        String base = "{\"studentId\":" + student.getId() + ",\"fromClassId\":" + from.getId() + ",\"toClassId\":";

        assertThat(postAs("/api/partner/enrollments/transfer", base + full.getId() + "}", owner).getResponse().getStatus()).isEqualTo(400);
        assertThat(postAs("/api/partner/enrollments/transfer", base + from.getId() + "}", owner).getResponse().getStatus()).isEqualTo(400);

        Partner other = rootCenter("L2other");
        ClassEntity foreign = classWith(other, 5);
        assertThat(postAs("/api/partner/enrollments/transfer", base + foreign.getId() + "}", owner).getResponse().getStatus()).isEqualTo(404);
        assertThat(statusOf(student, from)).isEqualTo(EnrollmentStatus.ACTIVE);

        // Đã rút rồi thì không chuyển được.
        var enrollment = studentClassRepository.findByStudentIdAndClassId(student.getId(), from.getId()).orElseThrow();
        enrollment.withdraw("left");
        studentClassRepository.save(enrollment);
        ClassEntity ok = classWith(root, 5);
        // A5-04 changed an inactive source to a conflict (409); the old test still expected 400.
        var last = postAs("/api/partner/enrollments/transfer", base + ok.getId() + "}", owner);
        assertThat(last.getResponse().getStatus()).isEqualTo(409);
        assertThat(last.getResponse().getContentAsString()).contains("Only active enrollments can transfer");
    }

    @Test
    @DisplayName("L2: xem trước nghỉ học — số buổi đã dùng / còn lại và giá trị gợi ý trên số tiền đã thu; không ghi gì")
    void withdrawPreview() throws Exception {
        Partner root = rootCenter("L2preview");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        var live = keyRepository.findById(key.getId()).orElseThrow();
        live.setRemainingSessions(6);
        keyRepository.save(live);
        RegistrationRequest reg = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        invoiceRepository.save(Invoice.builder().registrationRequestId(reg.getId()).partnerId(root.getId())
                .amount(new BigDecimal("1000000")).status(InvoiceStatus.CONFIRMED).build());
        ledger.recordPurchase(key, 10, "REGISTRATION", reg.getId(), null, new BigDecimal("1000000"), "SGD");
        ledgerRepository.save(com.moovpark.moovparkbackend.models.SessionLedgerEntry.builder()
                .studentId(student.getId()).classId(clazz.getId()).moovPassKeyId(key.getId())
                .entryType(com.moovpark.moovparkbackend.models.enums.LedgerEntryType.CONSUME).quantity(-4).build());

        MvcResult result = mockMvc.perform(get("/api/partner/enrollments/withdraw-preview")
                .param("studentId", String.valueOf(student.getId())).param("classId", String.valueOf(clazz.getId()))
                .header("Authorization", bearer(staffOf(root, StaffRole.RECEPTION)))).andReturn();

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        var json = JSON.readTree(body(result));
        assertThat(json.get("totalSessions").asInt()).isEqualTo(10);
        assertThat(json.get("usedSessions").asInt()).isEqualTo(4);
        assertThat(json.get("remainingSessions").asInt()).isEqualTo(6);
        assertThat(json.get("paidAmount").decimalValue()).isEqualByComparingTo("1000000");
        assertThat(json.get("valuePerSession").decimalValue()).isEqualByComparingTo("100000");
        assertThat(json.get("suggestedCredit").decimalValue()).isEqualByComparingTo("600000");
        assertThat(statusOf(student, clazz)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    @DisplayName("A5-01: buổi nạp thêm tính cả tiền nạp, buổi tặng không chia tiền — giá trị mỗi buổi không bị giảm")
    void withdrawPreviewCountsTopUpInvoicesAndIgnoresGiftedSessions() throws Exception {
        Partner root = rootCenter("A501");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        // 10 buổi đăng ký (2.000.000) + 10 buổi nạp (2.000.000) + 5 buổi tặng = 25 buổi; đã học 6 → còn 19.
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(25).remainingSessions(19)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        RegistrationRequest reg = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        invoiceRepository.save(Invoice.builder().registrationRequestId(reg.getId()).partnerId(root.getId())
                .amount(new BigDecimal("2000000")).status(InvoiceStatus.CONFIRMED).build());
        invoiceRepository.save(Invoice.builder().moovPassKeyId(key.getId()).partnerId(root.getId())
                .amount(new BigDecimal("2000000")).status(InvoiceStatus.CONFIRMED).build());
        ledger.recordPurchase(key, 10, "REGISTRATION", reg.getId(), null, new BigDecimal("2000000"), "SGD");
        ledger.recordPurchase(key, 10, "TOPUP_MANUAL", null, null, new BigDecimal("2000000"), "SGD");
        ledger.recordPurchase(key, 5, "TOPUP_STAFF_FREE", key.getId(), null);
        ledgerRepository.save(com.moovpark.moovparkbackend.models.SessionLedgerEntry.builder()
                .studentId(student.getId()).classId(clazz.getId()).moovPassKeyId(key.getId())
                .entryType(com.moovpark.moovparkbackend.models.enums.LedgerEntryType.CONSUME).quantity(-6).build());


        MvcResult result = mockMvc.perform(get("/api/partner/enrollments/withdraw-preview")
                .param("studentId", String.valueOf(student.getId())).param("classId", String.valueOf(clazz.getId()))
                .header("Authorization", bearer(staffOf(root, StaffRole.RECEPTION)))).andReturn();

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        var json = JSON.readTree(body(result));
        assertThat(json.get("paidAmount").decimalValue()).isEqualByComparingTo("4000000");
        assertThat(json.get("valuePerSession").decimalValue()).isEqualByComparingTo("200000");
        // 20 buổi trả tiền − 6 đã học = 14 buổi trả tiền còn lại (không phải 19) → 14 × 200.000.
        assertThat(json.get("suggestedCredit").decimalValue()).isEqualByComparingTo("2800000");
    }

    @Test
    @DisplayName("L2: lễ tân đọc / ghi được; kinh doanh, kế toán, phụ huynh không; trung tâm khác không thấy học viên")
    void whoMayChangeAnEnrollment() throws Exception {
        Partner root = rootCenter("L2authz");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        String freeze = "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId() + ",\"reason\":\"x\"}";

        assertThat(postAs("/api/partner/enrollments/freeze", freeze, staffOf(root, StaffRole.SALES)).getResponse().getStatus()).isEqualTo(403);
        assertThat(postAs("/api/partner/enrollments/freeze", freeze, staffOf(root, StaffRole.ACCOUNTANT)).getResponse().getStatus()).isEqualTo(403);
        assertThat(postAs("/api/partner/enrollments/freeze", freeze, parentOf(root)).getResponse().getStatus()).isEqualTo(403);
        assertThat(postAs("/api/partner/enrollments/freeze", freeze, ownerUserOf(rootCenter("L2stranger"))).getResponse().getStatus()).isEqualTo(404);
        assertThat(statusOf(student, clazz)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(postAs("/api/partner/enrollments/freeze", freeze, staffOf(root, StaffRole.ACADEMIC)).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("§12.6: bảo lưu và chuyển lớp đều báo phụ huynh kèm số buổi còn lại")
    void freezeAndTransferNotifyTheParent() throws Exception {
        Partner root = rootCenter("L2notify");
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        ClassEntity from = classWith(root, 5);
        ClassEntity to = classWith(root, 5);
        Student student = studentOf(root, parent.getId());
        enrollStudent(student, from);
        keyFor(root, student, from, 8);
        User reception = staffOf(root, StaffRole.RECEPTION);

        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, from, null, null), reception)
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(postAs("/api/partner/enrollments/unfreeze",
                "{\"studentId\":" + student.getId() + ",\"classId\":" + from.getId() + "}", reception)
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(postAs("/api/partner/enrollments/transfer", "{\"studentId\":" + student.getId() + ",\"fromClassId\":"
                + from.getId() + ",\"toClassId\":" + to.getId() + "}", reception).getResponse().getStatus()).isEqualTo(200);

        var messages = notificationRepository.findAll().stream()
                .filter(n -> parentUser.getId().equals(n.getRecipientUserId()))
                .map(n -> n.getMessage()).toList();
        assertThat(messages).anyMatch(m -> m != null && m.contains(from.getClassName()) && m.contains("8"));
        assertThat(messages).anyMatch(m -> m != null && m.contains(from.getClassName()) && m.contains(to.getClassName()));
    }

    private String freezeBody(Student s, ClassEntity c, String until, String override) {
        return "{\"studentId\":" + s.getId() + ",\"classId\":" + c.getId() + ",\"reason\":\"Trip\""
                + (until == null ? "" : ",\"frozenUntil\":\"" + until + "\"")
                + (override == null ? "" : ",\"limitOverrideReason\":\"" + override + "\"") + "}";
    }

    private java.time.LocalDate frozenUntilOf(Student s, ClassEntity c) {
        return studentClassRepository.findByStudentIdAndClassId(s.getId(), c.getId()).orElseThrow().getFrozenUntil();
    }

    @Test
    @DisplayName("§12.6: không nhập hạn → lấy tối đa 90 ngày; vượt 90 ngày bị 400, nhân viên không vượt được, chủ vượt được kèm lý do")
    void freezeLengthIsLimited() throws Exception {
        Partner root = rootCenter("L2freezeLen");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        User reception = staffOf(root, StaffRole.RECEPTION);
        java.time.LocalDate today = java.time.LocalDate.now();
        String tooLong = today.plusDays(120).toString();

        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, tooLong, null), reception)
                .getResponse().getStatus()).isEqualTo(400);
        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, tooLong, "Surgery"), reception)
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(statusOf(student, clazz)).isEqualTo(EnrollmentStatus.ACTIVE);

        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, tooLong, "Surgery"), ownerUserOf(root))
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(frozenUntilOf(student, clazz)).isEqualTo(today.plusDays(120));

        Student other = studentOf(root, null);
        enrollStudent(other, clazz);
        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(other, clazz, null, null), reception)
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(frozenUntilOf(other, clazz)).as("không nhập hạn → 90 ngày").isEqualTo(today.plusDays(90));
    }

    @Test
    @DisplayName("H3/L2: giới hạn bảo lưu lấy từ academic policy đã công bố")
    void freezeLimitUsesAcademicPolicy() throws Exception {
        Partner root = rootCenter("L2freezePolicy");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        User owner = ownerUserOf(root);
        String policy = "{\"scope\":\"ROOT\",\"scopeId\":" + root.getId()
                + ",\"policy\":{\"freeze\":{\"maxDays\":7,\"maxTimes\":1}}}";
        MvcResult draft = postAs("/api/academic-policies", policy, owner);
        int policyId = JSON.readTree(body(draft)).get("id").asInt();
        assertThat(postAs("/api/academic-policies/" + policyId + "/publish", null, owner)
                .getResponse().getStatus()).isEqualTo(200);

        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, null, null), owner)
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(frozenUntilOf(student, clazz)).isEqualTo(java.time.LocalDate.now().plusDays(7));
    }

    @Test
    @DisplayName("§12.6: mỗi ghi danh bảo lưu 1 lần; lần 2 bị 400, chủ vượt được; vào lại lớp sau khi nghỉ thì được tính lại")
    void freezeCountIsLimitedPerEnrollment() throws Exception {
        Partner root = rootCenter("L2freezeTimes");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollmentService.enroll(student.getId(), clazz.getId(), null, null);
        User reception = staffOf(root, StaffRole.RECEPTION);
        String resume = "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId() + "}";

        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, null, null), reception)
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(postAs("/api/partner/enrollments/unfreeze", resume, reception).getResponse().getStatus()).isEqualTo(200);

        MvcResult second = postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, null, null), reception);
        assertThat(second.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(second)).contains("FREEZE_LIMIT_REACHED");
        assertThat(statusOf(student, clazz)).isEqualTo(EnrollmentStatus.ACTIVE);

        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, null, "Exception"), ownerUserOf(root))
                .getResponse().getStatus()).isEqualTo(200);
        assertThat(postAs("/api/partner/enrollments/unfreeze", resume, ownerUserOf(root)).getResponse().getStatus()).isEqualTo(200);

        // Nghỉ rồi vào lại = ghi danh mới → được bảo lưu lại.
        enrollmentService.withdraw(student.getId(), clazz.getId(), "left", null);
        enrollmentService.enroll(student.getId(), clazz.getId(), null, null);
        assertThat(postAs("/api/partner/enrollments/freeze", freezeBody(student, clazz, null, null), reception)
                .getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("§12.6: danh sách cần xử lý có bảo lưu sắp hết hạn (≤ 7 ngày) và đã quá hạn, không có bảo lưu còn xa; không lộ trung tâm khác")
    void frozenEnrollmentsNeedingAttention() throws Exception {
        Partner root = rootCenter("L2freezeList");
        ClassEntity clazz = classWith(root, 9);
        java.time.LocalDate today = java.time.LocalDate.now();
        Student ending = frozenUntil(root, clazz, null, today.plusDays(5));
        Student overdue = frozenUntil(root, clazz, null, today.minusDays(3));
        Student far = frozenUntil(root, clazz, null, today.plusDays(40));

        MvcResult result = mockMvc.perform(get("/api/partner/enrollments/frozen-attention")
                .header("Authorization", bearer(staffOf(root, StaffRole.RECEPTION)))).andReturn();

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        var json = JSON.readTree(body(result));
        java.util.Map<Integer, Long> daysLeft = new java.util.HashMap<>();
        json.forEach(n -> daysLeft.put(n.get("studentId").asInt(), n.get("daysLeft").asLong()));
        assertThat(daysLeft).containsEntry(ending.getId(), 5L).containsEntry(overdue.getId(), -3L)
                .doesNotContainKey(far.getId());

        MvcResult stranger = mockMvc.perform(get("/api/partner/enrollments/frozen-attention")
                .header("Authorization", bearer(ownerUserOf(rootCenter("L2freezeStranger"))))).andReturn();
        assertThat(JSON.readTree(body(stranger))).isEmpty();
    }

    @Test
    @DisplayName("§12.6: job nhắc đúng mốc 7 ngày trước hạn (nhân viên + phụ huynh) và 1 ngày sau hạn (nhân viên); không tự huỷ ghi danh")
    void reminderJobFiresOnTheRightDays() {
        Partner root = rootCenter("L2freezeJob");
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        ClassEntity clazz = classWith(root, 9);
        java.time.LocalDate today = java.time.LocalDate.now();
        Student ending = frozenUntil(root, clazz, parent.getId(), today.plusDays(7));
        frozenUntil(root, clazz, null, today.plusDays(6));
        frozenUntil(root, clazz, null, today.minusDays(1));
        frozenUntil(root, clazz, null, today.minusDays(5));

        int sent = freezeEndReminderJob.remind(today);

        assertThat(sent).as("mốc +7 và mốc -1 (DB dùng chung nên có thể nhiều hơn)").isGreaterThanOrEqualTo(2);
        assertThat(notificationRepository.findAll().stream()
                .filter(n -> parentUser.getId().equals(n.getRecipientUserId())).count()).isEqualTo(1);
        assertThat(statusOf(ending, clazz)).as("không tự huỷ").isEqualTo(EnrollmentStatus.FROZEN);
    }

    private Student frozenUntil(Partner root, ClassEntity clazz, Integer parentId, java.time.LocalDate until) {
        Student student = studentOf(root, parentId);
        enrollStudent(student, clazz);
        var sc = studentClassRepository.findByStudentIdAndClassId(student.getId(), clazz.getId()).orElseThrow();
        sc.freeze(until, "Trip");
        studentClassRepository.save(sc);
        return student;
    }
}
