package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.EnrollmentExitRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Rút lớp với kết quả tiền (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): mặc định không hoàn, doanh thu chỉ đảo đúng số trả
 * lại, buổi còn lại mất quyền dùng, tín dụng vào ví điểm phụ huynh, và đường huỷ-đảo-toàn-bộ bị chặn khi đã học.
 */
class EnrollmentExitIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired MoovPassKeyRepository keyRepository;
    @Autowired SessionLedgerRepository ledgerRepository;
    @Autowired SessionLedgerService ledger;
    @Autowired InvoiceRepository invoiceRepository;
    @Autowired RevenueLedgerService revenueLedgerService;
    @Autowired EnrollmentExitRepository exitRepository;
    @Autowired PointWalletRepository walletRepository;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void planAllowsPoints() {
        when(planQuotaValidator.isFeatureAllowed(any(), any())).thenReturn(true);
    }

    /** Một ghi danh đã thu tiền: đơn CONFIRMED + hoá đơn + dòng doanh thu + thẻ {@code total} buổi, đã dùng {@code used}. */
    private record Enrolled(Partner root, Student student, ClassEntity clazz, MoovPassKey key, RegistrationRequest registration) {}

    private Enrolled enrolled(String name, int total, int used, String paid, Integer parentId) {
        return enrolledFor(rootCenter(name), total, used, paid, parentId);
    }

    private Integer parentIdOf(Partner root) {
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        return parent.getId();
    }

    private MvcResult exit(Enrolled e, String outcome, String amount, User caller) throws Exception {
        String body = "{\"studentId\":" + e.student().getId() + ",\"classId\":" + e.clazz().getId()
                + ",\"outcome\":\"" + outcome + "\"" + (amount == null ? "" : ",\"amount\":" + amount)
                + ",\"reason\":\"Moving away\"}";
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/partner/enrollments/exit")
                .contentType(MediaType.APPLICATION_JSON).content(body)
                .header("Authorization", bearer(caller))).andReturn();
    }

    private BigDecimal ledgerSum(Partner root, String sourceType) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(gross_amount), 0) FROM revenue_ledger WHERE complex_id = ? AND source_type = ?",
                BigDecimal.class, root.getId(), sourceType);
    }

    private EnrollmentStatus statusOf(Enrolled e) {
        return studentClassRepository.findByStudentIdAndClassId(e.student().getId(), e.clazz().getId()).orElseThrow().getStatus();
    }

    @Test
    @DisplayName("§12.6: rút khi còn quá ít buổi, không hoàn → giữ doanh thu, buổi còn lại FORFEIT, đơn huỷ, ghi vết")
    void withdrawingLateWithNoRefundKeepsRevenue() throws Exception {
        Enrolled e = enrolled("ExitLate", 10, 7, "1000000", null);

        MvcResult result = exit(e, "NO_REFUND", null, staffOf(e.root(), StaffRole.RECEPTION));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        JsonNode json = JSON.readTree(body(result));
        assertThat(json.get("forfeitedSessions").asInt()).isEqualTo(3);
        assertThat(json.get("amountReturned").decimalValue()).isEqualByComparingTo("0");
        assertThat(statusOf(e)).isEqualTo(EnrollmentStatus.WITHDRAWN);
        assertThat(registrationRequestRepository.findById(e.registration().getId()).orElseThrow().getStatus())
                .isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(keyRepository.findById(e.key().getId()).orElseThrow().getRemainingSessions()).isZero();
        assertThat(ledgerRepository.balanceOfEnrollment(e.student().getId(), e.clazz().getId())).isZero();
        assertThat(ledgerRepository.balanceOfKey(e.key().getId())).as("thẻ ↔ sổ buổi khớp").isZero();
        assertThat(ledgerRepository.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(e.student().getId(), e.clazz().getId()))
                .anyMatch(x -> x.getEntryType() == LedgerEntryType.FORFEIT && x.getQuantity() == -3);

        assertThat(ledgerSum(e.root(), "REGISTRATION_FEE")).isEqualByComparingTo("1000000");
        assertThat(ledgerSum(e.root(), "REGISTRATION_REVERSAL")).as("không đảo toàn bộ").isZero();
        assertThat(ledgerSum(e.root(), "ENROLLMENT_REFUND")).isZero();

        var exits = exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(), e.clazz().getId());
        assertThat(exits).hasSize(1);
        assertThat(exits.get(0).getSuggestedRule()).isEqualTo("TOO_LATE");
        assertThat(exits.get(0).getUsedSessions()).isEqualTo(7);
        assertThat(exits.get(0).getPaidAmount()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("§12.6: rút trước buổi đầu, chủ ghi nhận hoàn ngoài hệ thống → doanh thu đảo đúng số đó")
    void ownerRecordsOutsideRefundBeforeStart() throws Exception {
        Enrolled e = enrolled("ExitOutside", 10, 0, "1000000", null);

        MvcResult result = exit(e, "REFUNDED_OUTSIDE", "1000000", ownerUserOf(e.root()));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(JSON.readTree(body(result)).get("forfeitedSessions").asInt()).isEqualTo(10);
        assertThat(ledgerSum(e.root(), "ENROLLMENT_REFUND")).isEqualByComparingTo("-1000000");
        assertThat(ledgerSum(e.root(), "REGISTRATION_FEE").add(ledgerSum(e.root(), "ENROLLMENT_REFUND")))
                .as("doanh thu thuần về 0").isZero();
        assertThat(jdbc.queryForObject("SELECT COALESCE(SUM(zone_net + complex_net), 0) FROM revenue_ledger "
                + "WHERE complex_id = ? AND source_type = 'ENROLLMENT_REFUND'", BigDecimal.class, e.root().getId()))
                .isEqualByComparingTo("-1000000");
        var exit = exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(), e.clazz().getId()).get(0);
        assertThat(exit.getSuggestedRule()).isEqualTo("BEFORE_START");
        assertThat(exit.getAmountReturned()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("§12.6: lễ tân không được vượt mức gợi ý hay ghi hoàn ngoài hệ thống; số tiền vượt đã thu bị chặn; không đổi gì")
    void authorityAndAmountLimits() throws Exception {
        Enrolled e = enrolled("ExitLimits", 10, 7, "1000000", null);
        User reception = staffOf(e.root(), StaffRole.RECEPTION);

        assertThat(exit(e, "REFUNDED_OUTSIDE", "100000", reception).getResponse().getStatus()).isEqualTo(403);
        // Còn 30% buổi → mức gợi ý là 0, nên mọi khoản tín dụng đều vượt gợi ý.
        assertThat(exit(e, "WALLET_CREDIT", "100000", reception).getResponse().getStatus()).isEqualTo(403);
        assertThat(exit(e, "REFUNDED_OUTSIDE", "2000000", ownerUserOf(e.root())).getResponse().getStatus()).isEqualTo(400);
        assertThat(exit(e, "REFUNDED_OUTSIDE", null, ownerUserOf(e.root())).getResponse().getStatus()).isEqualTo(400);
        assertThat(exit(e, "NO_REFUND", null, staffOf(e.root(), StaffRole.SALES)).getResponse().getStatus()).isEqualTo(403);

        assertThat(statusOf(e)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(), e.clazz().getId()))
                .isEmpty();
        assertThat(ledgerSum(e.root(), "ENROLLMENT_REFUND")).isZero();
    }

    @Test
    @DisplayName("§12.6: tín dụng vào ví điểm — lễ tân đúng mức gợi ý được; doanh thu học phí chuyển thành doanh thu bán điểm")
    void walletCreditAtTheSuggestedAmount() throws Exception {
        Partner probe = rootCenter("ExitWalletProbe");
        Integer parentId = parentIdOf(probe);
        // Học viên phải thuộc phụ huynh của CÙNG tổ hợp để có ví: dựng lại ghi danh trên tổ hợp của phụ huynh.
        Enrolled e = enrolledFor(probe, 10, 3, "1000000", parentId);
        enableProgram(e.root());

        MvcResult result = exit(e, "WALLET_CREDIT", "700000", staffOf(e.root(), StaffRole.RECEPTION));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(JSON.readTree(body(result)).get("amountReturned").decimalValue()).isEqualByComparingTo("700000");
        var wallet = walletRepository.findAll().stream()
                .filter(w -> w.getRootPartnerId().equals(e.root().getId()) && w.getOwnerId().equals(parentId))
                .findFirst().orElseThrow();
        assertThat(wallet.getPaidBalance()).as("700.000 ÷ 1.000 mỗi điểm").isEqualTo(700);
        assertThat(ledgerSum(e.root(), "ENROLLMENT_REFUND")).isEqualByComparingTo("-700000");
        assertThat(ledgerSum(e.root(), "POINT_TOPUP")).as("điểm cấp ra ghi doanh thu ở root").isEqualByComparingTo("700000");
        var exit = exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(), e.clazz().getId()).get(0);
        assertThat(exit.getPointTopupId()).isNotNull();
        assertThat(exit.getSuggestedAmount()).isEqualByComparingTo("700000");
        assertThat(invoiceRepository.findByPointTopupIdIn(java.util.List.of(exit.getPointTopupId())))
                .as("không có hoá đơn thu tiền mới").isEmpty();
    }

    @Test
    @DisplayName("§12.6: tổ hợp chưa bật ví điểm → không quy đổi được, không đổi gì")
    void walletCreditNeedsAPointsProgram() throws Exception {
        Partner probe = rootCenter("ExitNoProgram");
        Enrolled e = enrolledFor(probe, 10, 3, "1000000", parentIdOf(probe));

        MvcResult result = exit(e, "WALLET_CREDIT", "700000", ownerUserOf(e.root()));

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(statusOf(e)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(ledgerSum(e.root(), "ENROLLMENT_REFUND")).isZero();
        assertThat(keyRepository.findById(e.key().getId()).orElseThrow().getRemainingSessions()).isEqualTo(7);
    }

    @Test
    @DisplayName("§12.6: rút hai lần bị chặn; học viên đang bảo lưu rút được và mất cả buổi của thẻ đã khoá")
    void exitTwiceAndFromFrozen() throws Exception {
        Enrolled e = enrolled("ExitFrozen", 10, 2, "1000000", null);
        User owner = ownerUserOf(e.root());
        String freeze = "{\"studentId\":" + e.student().getId() + ",\"classId\":" + e.clazz().getId() + ",\"reason\":\"Trip\"}";
        assertThat(mockMvc.perform(MockMvcRequestBuilders.post("/api/partner/enrollments/freeze")
                .contentType(MediaType.APPLICATION_JSON).content(freeze).header("Authorization", bearer(owner)))
                .andReturn().getResponse().getStatus()).isEqualTo(200);

        MvcResult first = exit(e, "NO_REFUND", null, owner);
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
        assertThat(JSON.readTree(body(first)).get("forfeitedSessions").asInt()).isEqualTo(8);
        assertThat(ledgerRepository.balanceOfKey(e.key().getId())).isZero();
        assertThat(keyRepository.findById(e.key().getId()).orElseThrow().getRemainingSessions()).isZero();

        assertThat(exit(e, "NO_REFUND", null, owner).getResponse().getStatus()).isBetween(400, 409);
        assertThat(exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(), e.clazz().getId()))
                .hasSize(1);
    }

    @Test
    @DisplayName("§12.6: huỷ-đảo-toàn-bộ chỉ cho đơn chưa học buổi nào; đã học thì phải đi đường rút lớp")
    void fullReversalIsBlockedOnceTheStudentHasAttended() throws Exception {
        Enrolled started = enrolled("ExitGuardStarted", 10, 1, "1000000", null);
        MvcResult blocked = mockMvc.perform(MockMvcRequestBuilders.patch("/api/partner/registrations/"
                        + started.registration().getId() + "/cancel").param("reason", "oops")
                .header("Authorization", bearer(ownerUserOf(started.root())))).andReturn();
        assertThat(blocked.getResponse().getStatus()).isBetween(400, 409);
        assertThat(statusOf(started)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(ledgerSum(started.root(), "REGISTRATION_REVERSAL")).isZero();

        Enrolled fresh = enrolled("ExitGuardFresh", 10, 0, "1000000", null);
        MvcResult allowed = mockMvc.perform(MockMvcRequestBuilders.patch("/api/partner/registrations/"
                        + fresh.registration().getId() + "/cancel").param("reason", "entered by mistake")
                .header("Authorization", bearer(ownerUserOf(fresh.root())))).andReturn();
        assertThat(allowed.getResponse().getStatus()).as(body(allowed)).isEqualTo(200);
        assertThat(ledgerSum(fresh.root(), "REGISTRATION_REVERSAL")).isEqualByComparingTo("-1000000");
    }

    /** Như {@link #enrolled} nhưng trên một tổ hợp đã tạo sẵn (để học viên thuộc phụ huynh của tổ hợp đó). */
    private Enrolled enrolledFor(Partner root, int total, int used, String paid, Integer parentId) {
        ClassEntity clazz = classOf(root);
        Student student = studentOf(root, parentId);
        enrollStudent(student, clazz);
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(total).remainingSessions(total)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        ledger.recordPurchase(key, total, "TEST", null, null);
        if (used > 0) {
            ledgerRepository.save(SessionLedgerEntry.builder().studentId(student.getId()).classId(clazz.getId())
                    .moovPassKeyId(key.getId()).entryType(LedgerEntryType.CONSUME).quantity(-used).reason("test").build());
            key.setRemainingSessions(total - used);
            key = keyRepository.save(key);
        }
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        Invoice invoice = invoiceRepository.save(Invoice.builder().registrationRequestId(registration.getId())
                .partnerId(root.getId()).amount(new BigDecimal(paid)).status(InvoiceStatus.CONFIRMED).build());
        revenueLedgerService.recordRegistrationRevenue(registration, invoice);
        return new Enrolled(root, student, clazz, key, registration);
    }

    private void enableProgram(Partner root) throws Exception {
        // Ví điểm chỉ mở cho tổ hợp và trung tâm gói Hyper License.
        root.setPlanName("Hyper License");
        partnerRepository.save(root);
        MvcResult program = mockMvc.perform(MockMvcRequestBuilders.put("/api/partner/points/program")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"enabled\":true,\"unitName\":\"điểm\",\"faceValue\":1000,\"bonusExpiryDays\":90}")
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn();
        assertThat(program.getResponse().getStatus()).as(body(program)).isEqualTo(200);
    }
}
