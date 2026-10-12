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
        ledger.recordPurchase(key, sessions, "TEST", null, null);
        return key;
    }

    private MvcResult postAs(String path, String json, User caller) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json)
                .header("Authorization", bearer(caller))).andReturn();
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
    @DisplayName("L2: chuyển vào lớp đã đầy → 400; cùng lớp → 400; học viên không đang học → 409; lớp của trung tâm khác → 404")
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
        assertThat(postAs("/api/partner/enrollments/transfer", base + ok.getId() + "}", owner).getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    @DisplayName("L2: xem trước nghỉ học — số buổi đã dùng / còn lại và giá trị gợi ý trên số tiền đã thu; không ghi gì")
    void withdrawPreview() throws Exception {
        Partner root = rootCenter("L2preview");
        ClassEntity clazz = classWith(root, 5);
        Student student = studentOf(root, null);
        enrollStudent(student, clazz);
        MoovPassKey key = keyFor(root, student, clazz, 10);
        var live = keyRepository.findById(key.getId()).orElseThrow();
        live.setRemainingSessions(6);
        keyRepository.save(live);
        RegistrationRequest reg = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        invoiceRepository.save(Invoice.builder().registrationRequestId(reg.getId()).partnerId(root.getId())
                .amount(new BigDecimal("1000000")).status(InvoiceStatus.CONFIRMED).build());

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
}
