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
 * lại, buổi còn lại mất quyền dùng, tín dụng học phí riêng, và đường huỷ-đảo-toàn-bộ bị chặn khi đã học.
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
    @Autowired com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository tuitionCredits;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository revenueLedgerRepository;
    @Autowired com.moovpark.moovparkbackend.services.EnrollmentService enrollmentService;
    @Autowired com.moovpark.moovparkbackend.services.ClassCancellationService cancellations;
    @Autowired com.moovpark.moovparkbackend.services.SeatWaitlistService waitlist;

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
    @DisplayName("C8: legacy WALLET_CREDIT request issues student tuition credit without points")
    void legacyCreditRequestUsesTuitionLedger() throws Exception {
        Partner root=rootCenter("ExitTuition");
        Enrolled e=enrolledFor(root,10,3,"1000000",parentIdOf(root));
        var result=exit(e,"WALLET_CREDIT","700000",staffOf(root,StaffRole.RECEPTION));
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(JSON.readTree(body(result)).get("outcome").asText()).isEqualTo("TUITION_CREDIT");
        assertThat(tuitionCredits.findByRootTenantIdAndStudentIdOrderByIdAsc(root.getId(),e.student().getId()))
                .singleElement().satisfies(c -> assertThat(c.getAmount()).isEqualByComparingTo("700000"));
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isEqualByComparingTo("-700000");
        assertThat(ledgerSum(root,"POINT_TOPUP")).isZero();
        assertThat(exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(),e.clazz().getId()))
                .singleElement().satisfies(x -> assertThat(x.getPointTopupId()).isNull());
    }

    @Test
    @DisplayName("C8: tuition credit does not require a primary parent or a points program")
    void creditNeedsNeitherPointsNorPrimaryParent() throws Exception {
        Partner root=rootCenter("ExitNoProgram");
        Enrolled e=enrolledFor(root,10,3,"1000000",null);
        var result=exit(e,"TUITION_CREDIT","700000",ownerUserOf(root));
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(statusOf(e)).isEqualTo(EnrollmentStatus.WITHDRAWN);
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isEqualByComparingTo("-700000");
        assertThat(keyRepository.findById(e.key().getId()).orElseThrow().getRemainingSessions()).isZero();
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
        // TC-E-02 (quyết định 2026-11-16): đã thu tiền thật thì kể cả chưa học buổi nào cũng không đảo doanh thu âm thầm
        // — phải đi đường rút lớp để chọn hoàn tiền hoặc credit.
        MvcResult stillBlocked = mockMvc.perform(MockMvcRequestBuilders.patch("/api/partner/registrations/"
                        + fresh.registration().getId() + "/cancel").param("reason", "entered by mistake")
                .header("Authorization", bearer(ownerUserOf(fresh.root())))).andReturn();
        assertThat(stillBlocked.getResponse().getStatus()).as(body(stillBlocked)).isBetween(400, 409);
        assertThat(ledgerSum(fresh.root(), "REGISTRATION_REVERSAL")).isZero();
    }

    @Test
    @DisplayName("§12.6: rút lớp báo phụ huynh; và được tính vào chỉ số học viên nghỉ học của dashboard điều hành")
    void exitNotifiesTheParentAndCountsAsChurn() throws Exception {
        Partner root = rootCenter("ExitNotify");
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow().getId();
        Enrolled e = enrolledFor(root, 10, 7, "1000000", parentId);
        LocalDateTime now = LocalDateTime.now();

        MvcResult result = exit(e, "NO_REFUND", null, ownerUserOf(root));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(notificationRepository.findAll().stream()
                .filter(n -> parentUser.getId().equals(n.getRecipientUserId()))
                .anyMatch(n -> n.getMessage() != null && n.getMessage().contains(e.clazz().getClassName())
                        && n.getMessage().contains("7") && n.getMessage().contains("10")))
                .as("phụ huynh nhận thông báo kèm số buổi đã học").isTrue();

        var rows = revenueLedgerRepository.aggregateReversalCountByBranch(root.getId(), java.util.List.of(root.getId()),
                now.minusDays(2), now.minusHours(1), now.plusHours(1), now.minusHours(1).minusSeconds(1));
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCurValue()).as("một lần rút lớp = một học viên nghỉ").isEqualTo(1L);
        var trend = revenueLedgerRepository.reversalTrend(root.getId(), java.util.List.of(root.getId()),
                now.minusHours(1), now.plusHours(1), "month");
        assertThat(trend).isNotEmpty();
        assertThat(trend.stream().mapToLong(t -> t.getValue()).sum()).isEqualTo(1L);
    }

    private MvcResult cancelClass(ClassEntity clazz, User caller) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/partner/enrollments/cancel-class")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"classId\":" + clazz.getId() + ",\"reason\":\"Not enough students\"}")
                .header("Authorization", bearer(caller))).andReturn();
    }

    @Test
    @DisplayName("Q13: cancellation waits for guardian transfer or refund; no automatic credit")
    void centerCancellationWaitsForGuardianChoices() throws Exception {
        Partner root = rootCenter("CancelAll");
        Integer parentId = parentIdOf(root);
        enableProgram(root);
        Enrolled partway = enrolledFor(root, 10, 4, "1000000", parentId);
        ClassEntity clazz = partway.clazz();
        Enrolled fresh = enrolledIn(root, clazz, 10, 0, "500000", parentId);
        Student placed = studentOf(root, parentId);
        enrollStudent(placed, clazz);
        Student waiting = studentOf(root, parentId);
        RegistrationRequest openOrder = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(waiting.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.PENDING).build());
        var schedule = scheduleOf(clazz, teacherIdOf(teacherOf(root)), root.getId());
        schedule.setDate(java.time.LocalDate.now().plusDays(3));
        classScheduleRepository.save(schedule);

        MvcResult result = cancelClass(clazz, ownerUserOf(root));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        JsonNode json = JSON.readTree(body(result));
        assertThat(json.get("studentsExited").asInt()).isZero();
        assertThat(json.get("totalCredited").decimalValue()).isZero();
        assertThat(json.get("openOrdersCancelled").asInt()).isEqualTo(1);
        assertThat(json.get("sessionsCancelled").asInt()).isEqualTo(1);
        assertThat(json.get("completed").asBoolean()).isFalse();
        assertThat(json.get("studentsPending").asLong()).isEqualTo(3);
        assertThat(classRepository.findById(clazz.getId()).orElseThrow().getClosedAt()).isNull();
        assertThat(statusOf(partway)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(statusOf(fresh)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(tuitionCredits.findByRootTenantIdAndStudentIdOrderByIdAsc(root.getId(),partway.student().getId())).isEmpty();
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isZero();
        var guardian=userRepository.findById(parentRepository.findById(parentId).orElseThrow().getUserId()).orElseThrow();
        var quote=refundQuote(partway.student().getId(),clazz.getId(),guardian);
        assertThat(quote.get("amount").decimalValue()).isEqualByComparingTo("600000");
        chooseRefund(partway.student().getId(),clazz.getId(),guardian,quote.get("quoteHash").asText());
        assertThat(statusOf(partway)).isEqualTo(EnrollmentStatus.ACTIVE);
        var reference="receipt-"+uid();
        var refund=recordRefund(partway.student().getId(),clazz.getId(),"600000",reference,ownerUserOf(root));
        assertThat(refund.getResponse().getStatus()).as(body(refund)).isEqualTo(200);
        assertThat(statusOf(partway)).isEqualTo(EnrollmentStatus.WITHDRAWN);
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isEqualByComparingTo("-600000");
        assertThat(ledgerRepository.balanceOfKey(partway.key().getId())).isZero();
        assertThat(classRepository.findById(clazz.getId()).orElseThrow().getClosedAt()).isNull();
        var replay=recordRefund(partway.student().getId(),clazz.getId(),"600000",reference,ownerUserOf(root));
        assertThat(replay.getResponse().getStatus()).as(body(replay)).isEqualTo(200);
        // A different receipt on replay must not look like a second successful refund.
        var otherReceipt=recordRefund(partway.student().getId(),clazz.getId(),"600000",ownerUserOf(root));
        assertThat(otherReceipt.getResponse().getStatus()).as(body(otherReceipt)).isEqualTo(400);
        assertThat(JSON.readTree(body(otherReceipt)).get("errorCode").asText()).isEqualTo("REFUND_REFERENCE_MISMATCH");
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isEqualByComparingTo("-600000");
        assertThat(exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(partway.student().getId(),clazz.getId())).hasSize(1);
    }

    @Test
    @DisplayName("A5-03: huỷ lớp chỉ huỷ buổi chưa bắt đầu; buổi đã qua, buổi hôm nay không rõ giờ giữ nguyên")
    void centerCancellationOnlyCancelsSessionsThatHaveNotStarted() throws Exception {
        Partner root = rootCenter("CancelWindow");
        ClassEntity clazz = classOf(root);
        Integer teacherId = teacherIdOf(teacherOf(root));
        var past = scheduleOf(clazz, teacherId, root.getId());
        past.setDate(java.time.LocalDate.now().minusDays(2));
        classScheduleRepository.save(past);
        var todayNoTime = scheduleOf(clazz, teacherId, root.getId());
        todayNoTime.setDate(java.time.LocalDate.now());
        todayNoTime.setStartTime(null);
        classScheduleRepository.save(todayNoTime);
        var future = scheduleOf(clazz, teacherId, root.getId());
        future.setDate(java.time.LocalDate.now().plusDays(2));
        classScheduleRepository.save(future);

        MvcResult result = cancelClass(clazz, ownerUserOf(root));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        assertThat(JSON.readTree(body(result)).get("sessionsCancelled").asInt()).isEqualTo(1);
        var cancelled = com.moovpark.moovparkbackend.models.enums.ScheduleStatus.CANCELLED;
        assertThat(classScheduleRepository.findById(past.getId()).orElseThrow().getStatus()).isNotEqualTo(cancelled);
        assertThat(classScheduleRepository.findById(todayNoTime.getId()).orElseThrow().getStatus()).isNotEqualTo(cancelled);
        assertThat(classScheduleRepository.findById(future.getId()).orElseThrow().getStatus()).isEqualTo(cancelled);
    }

    @Test
    @DisplayName("Q13: refund quote values registration and top-up lots at their original prices")
    void centerCancellationValuesTopUpSessionsAtTheirRealPrice() throws Exception {
        Partner root = rootCenter("CancelTopUp");
        Integer parentId = parentIdOf(root);
        enableProgram(root);
        ClassEntity clazz = classOf(root);
        Student student = studentOf(root, parentId);
        enrollStudent(student, clazz);
        // 10 buổi đăng ký (2.000.000đ) + 10 buổi nạp thêm (2.000.000đ); đã học 6 → còn 14.
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(20).remainingSessions(14)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        Invoice invoice = invoiceRepository.save(Invoice.builder().registrationRequestId(registration.getId())
                .partnerId(root.getId()).amount(new BigDecimal("2000000")).status(InvoiceStatus.CONFIRMED).build());
        revenueLedgerService.recordRegistrationRevenue(registration, invoice);
        invoiceRepository.save(Invoice.builder().moovPassKeyId(key.getId())
                .partnerId(root.getId()).amount(new BigDecimal("2000000")).status(InvoiceStatus.CONFIRMED).build());
        revenueLedgerService.recordMoovPassTopUp(key, new BigDecimal("2000000"), "test top-up", root.getId());
        String currency = com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(root.getCountry());
        ledger.recordPurchase(key, 10, "REGISTRATION", registration.getId(), null, new BigDecimal("2000000"), currency);
        ledger.recordPurchase(key, 10, "TOPUP_MANUAL", null, null, new BigDecimal("2000000"), currency);
        ledgerRepository.save(SessionLedgerEntry.builder().studentId(student.getId()).classId(clazz.getId())
                .moovPassKeyId(key.getId()).entryType(LedgerEntryType.CONSUME).quantity(-6).reason("test").build());

        MvcResult result = cancelClass(clazz, ownerUserOf(root));

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        JsonNode json = JSON.readTree(body(result));
        assertThat(json.get("failures")).isEmpty();
        assertThat(json.get("totalCredited").decimalValue()).isZero();
        var guardian=userRepository.findById(parentRepository.findById(parentId).orElseThrow().getUserId()).orElseThrow();
        var quote=refundQuote(student.getId(),clazz.getId(),guardian);
        assertThat(quote.get("amount").decimalValue()).isEqualByComparingTo("2800000");
        chooseRefund(student.getId(),clazz.getId(),guardian,quote.get("quoteHash").asText());
        var refund=recordRefund(student.getId(),clazz.getId(),"2800000",ownerUserOf(root));
        assertThat(refund.getResponse().getStatus()).as(body(refund)).isEqualTo(200);
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isEqualByComparingTo("-2800000");
        assertThat(classRepository.findById(clazz.getId()).orElseThrow().getClosedAt()).isNotNull();
    }

    @Test
    @DisplayName("§12.6: chỉ chủ trung tâm huỷ được lớp; lễ tân / học vụ bị 403 và không đổi gì")
    void onlyTheOwnerCanCancelAClass() throws Exception {
        Enrolled e = enrolled("CancelAuthz", 10, 0, "1000000", null);

        assertThat(cancelClass(e.clazz(), staffOf(e.root(), StaffRole.RECEPTION)).getResponse().getStatus()).isEqualTo(403);
        assertThat(cancelClass(e.clazz(), staffOf(e.root(), StaffRole.ACADEMIC)).getResponse().getStatus()).isEqualTo(403);

        assertThat(classRepository.findById(e.clazz().getId()).orElseThrow().getClosedAt()).isNull();
        assertThat(statusOf(e)).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test void unpricedLotsBlockChoiceButStartingCancellationStillStopsAdmissions() throws Exception {
        var root=rootCenter("CancelRetry");var parent=parentIdOf(root);
        var bad=enrolledFor(root,10,0,"500000",parent);
        jdbc.update("UPDATE session_ledger SET lot_amount=NULL WHERE ref_type='REGISTRATION' AND ref_id=?",bad.registration().getId());
        var first=cancelClass(bad.clazz(),ownerUserOf(root));
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
        assertThat(JSON.readTree(body(first)).get("studentsPending").asLong()).isEqualTo(1);
        var guardian=userRepository.findById(parentRepository.findById(parent).orElseThrow().getUserId()).orElseThrow();
        var path="/api/app/students/"+bad.student().getId()+"/class-cancellations/"+bad.clazz().getId()+"/preview";
        var blocked=mockMvc.perform(MockMvcRequestBuilders.get(path).param("choice","REFUND").header("Authorization",bearer(guardian))).andReturn();
        assertThat(blocked.getResponse().getStatus()).as(body(blocked)).isBetween(400,499);
        assertThat(statusOf(bad)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(waitlist.offerFreeSeats(bad.clazz().getId())).isZero();
        jdbc.update("UPDATE session_ledger SET lot_amount=500000 WHERE ref_type='REGISTRATION' AND ref_id=?",bad.registration().getId());
        assertThat(refundQuote(bad.student().getId(),bad.clazz().getId(),guardian).get("amount").decimalValue()).isEqualByComparingTo("500000");
    }

    @Test void cancellationStatusDoesNotExposeAnotherTenant() throws Exception {
        var root=rootCenter("CancelStatusScope");var clazz=classOf(root);var other=rootCenter("CancelStatusOther");
        var result=mockMvc.perform(MockMvcRequestBuilders.get("/api/partner/enrollments/class-cancellations/"+clazz.getId())
                .header("Authorization",bearer(ownerUserOf(other)))).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(404);
    }

    @Test void concurrentClassCancellationCannotDecideForParents() throws Exception {
        var root=rootCenter("CancelRace");var e=enrolledFor(root,10,0,"1000000",parentIdOf(root));
        var start=new java.util.concurrent.CountDownLatch(1);
        try(var executor=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Boolean> task=() -> {start.await();return cancellations.cancel(e.clazz().getId(),"reason",root.getId(),null,root.getUserId()).completed();};
            var a=executor.submit(task);var b=executor.submit(task);start.countDown();
            assertThat(a.get(20,java.util.concurrent.TimeUnit.SECONDS)).isFalse();assertThat(b.get(20,java.util.concurrent.TimeUnit.SECONDS)).isFalse();
        }
        assertThat(exitRepository.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(e.student().getId(),e.clazz().getId())).isEmpty();
        assertThat(tuitionCredits.findByRootTenantIdAndStudentIdOrderByIdAsc(root.getId(),e.student().getId())).isEmpty();
    }

    @Test
    @DisplayName("Q13: retry cancellation never credits or withdraws without parent consent")
    void cancellationWithoutPointsIsIdempotent() throws Exception {
        Partner root=rootCenter("CancelRetry");
        Enrolled paying=enrolledFor(root,10,0,"1000000",parentIdOf(root));
        Student placed=studentOf(root,null);enrollStudent(placed,paying.clazz());
        var first=cancelClass(paying.clazz(),ownerUserOf(root));
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
        var json=JSON.readTree(body(first));
        assertThat(json.get("studentsExited").asInt()).isZero();
        assertThat(json.get("failures")).isEmpty();
        var second=cancelClass(paying.clazz(),ownerUserOf(root));
        assertThat(second.getResponse().getStatus()).as(body(second)).isEqualTo(200);
        assertThat(JSON.readTree(body(second)).get("studentsExited").asInt()).isZero();
        assertThat(tuitionCredits.findByRootTenantIdAndStudentIdOrderByIdAsc(root.getId(),paying.student().getId())).isEmpty();
        assertThat(statusOf(paying)).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(ledgerSum(root,"ENROLLMENT_REFUND")).isZero();
    }

    private JsonNode refundQuote(Integer student,Integer clazz,User guardian) throws Exception {
        var result=mockMvc.perform(MockMvcRequestBuilders.get("/api/app/students/"+student+"/class-cancellations/"+clazz+"/preview")
                .param("choice","REFUND").header("Authorization",bearer(guardian))).andReturn();
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);return JSON.readTree(body(result));
    }
    private MvcResult chooseRefund(Integer student,Integer clazz,User guardian,String hash) throws Exception {
        var result=mockMvc.perform(MockMvcRequestBuilders.post("/api/app/students/"+student+"/class-cancellations/"+clazz+"/choice")
                .contentType(MediaType.APPLICATION_JSON).content("{\"choice\":\"REFUND\",\"quoteHash\":\""+hash+"\"}")
                .header("Authorization",bearer(guardian))).andReturn();
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);return result;
    }
    private MvcResult recordRefund(Integer student,Integer clazz,String amount,User owner) throws Exception {
        return recordRefund(student,clazz,amount,"receipt-"+uid(),owner);
    }

    private MvcResult recordRefund(Integer student,Integer clazz,String amount,String reference,User owner) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/partner/enrollments/class-cancellations/"+clazz+"/students/"+student+"/refund")
                .contentType(MediaType.APPLICATION_JSON).content("{\"externalRef\":\""+reference+"\",\"amount\":"+amount+"}")
                .header("Authorization",bearer(owner))).andReturn();
    }

    /** Như {@link #enrolled} nhưng trên một tổ hợp đã tạo sẵn (để học viên thuộc phụ huynh của tổ hợp đó). */
    private Enrolled enrolledFor(Partner root, int total, int used, String paid, Integer parentId) {
        return enrolledIn(root, classOf(root), total, used, paid, parentId);
    }

    /** Như {@link #enrolledFor} nhưng vào một lớp có sẵn (nhiều học viên cùng lớp). */
    private Enrolled enrolledIn(Partner root, ClassEntity clazz, int total, int used, String paid, Integer parentId) {
        Student student = studentOf(root, parentId);
        enrollStudent(student, clazz);
        MoovPassKey key = keyRepository.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(total).remainingSessions(total)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        Invoice invoice = invoiceRepository.save(Invoice.builder().registrationRequestId(registration.getId())
                .partnerId(root.getId()).amount(new BigDecimal(paid)).status(InvoiceStatus.CONFIRMED).build());
        revenueLedgerService.recordRegistrationRevenue(registration, invoice);
        ledger.recordPurchase(key, total, "REGISTRATION", registration.getId(), null, new BigDecimal(paid),
                com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(root.getCountry()));
        if (used > 0) {
            ledgerRepository.save(SessionLedgerEntry.builder().studentId(student.getId()).classId(clazz.getId())
                    .moovPassKeyId(key.getId()).entryType(LedgerEntryType.CONSUME).quantity(-used).reason("test").build());
            key.setRemainingSessions(total - used);
            key = keyRepository.save(key);
        }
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
