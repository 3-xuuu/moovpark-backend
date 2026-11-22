package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentGuardian;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.EnrollmentExitRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentGuardianRepository;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.SessionLedgerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Q13 HTTP: guardian consent, stale quote, refund evidence and staff scope over the real filter chain. */
class ClassCancellationChoiceIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired MoovPassKeyRepository keys;
    @Autowired SessionLedgerRepository ledgerRows;
    @Autowired SessionLedgerService ledger;
    @Autowired InvoiceRepository invoices;
    @Autowired RevenueLedgerService revenue;
    @Autowired EnrollmentExitRepository exits;
    @Autowired StudentClassRepository enrollments;
    @Autowired StudentGuardianRepository guardians;
    @Autowired AcademicProgramRepository programs;
    @Autowired CourseRepository courses;

    private record Fixture(Partner root, User owner, User parent, Student student, ClassEntity clazz, MoovPassKey key) {}

    private Fixture fixture(String name) {
        Partner root = rootCenter(name);
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student student = studentOf(root, parent.getId());
        ClassEntity clazz = classOf(root);
        enrollStudent(student, clazz);
        MoovPassKey key = keys.save(MoovPassKey.builder()
                .partnerId(root.getId()).classId(clazz.getId()).studentId(student.getId())
                .passCategory(2).passType(3).durationDays(0).totalSessions(10).remainingSessions(10)
                .keyCode("K" + uid()).generatedAt(LocalDateTime.now()).build());
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).partnerId(root.getId())
                .status(RegistrationStatus.CONFIRMED).build());
        Invoice invoice = invoices.save(Invoice.builder().registrationRequestId(registration.getId())
                .partnerId(root.getId()).amount(new BigDecimal("1000000"))
                .currencyCode("VND").status(InvoiceStatus.CONFIRMED).build());
        revenue.recordRegistrationRevenue(registration, invoice);
        ledger.recordPurchase(key, 10, "REGISTRATION", registration.getId(), null,
                new BigDecimal("1000000"), "VND");
        return new Fixture(root, ownerUserOf(root), parentUser, student, clazz, key);
    }

    private MvcResult cancel(Fixture f) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/partner/enrollments/cancel-class")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"classId\":" + f.clazz().getId() + ",\"reason\":\"Center closed the class\"}")
                .header("Authorization", bearer(f.owner()))).andReturn();
    }

    private MvcResult preview(Fixture f, User caller, String choice, Integer destination) throws Exception {
        var request = MockMvcRequestBuilders.get("/api/app/students/" + f.student().getId()
                        + "/class-cancellations/" + f.clazz().getId() + "/preview")
                .param("choice", choice)
                .header("Authorization", bearer(caller));
        if (destination != null) request.param("destinationClassId", destination.toString());
        return mockMvc.perform(request).andReturn();
    }

    private MvcResult choose(Fixture f, User caller, String choice, String hash) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/app/students/" + f.student().getId()
                        + "/class-cancellations/" + f.clazz().getId() + "/choice")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"choice\":\"" + choice + "\",\"quoteHash\":\"" + hash + "\"}")
                .header("Authorization", bearer(caller))).andReturn();
    }

    private MvcResult refund(Fixture f, User caller, String reference, String amount) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/partner/enrollments/class-cancellations/"
                        + f.clazz().getId() + "/students/" + f.student().getId() + "/refund")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"externalRef\":\"" + reference + "\",\"amount\":" + amount + "}")
                .header("Authorization", bearer(caller))).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return JSON.readTree(body(result));
    }

    @Test
    void guardianChoosesRefundAndOwnerRecordsEvidenceOnce() throws Exception {
        Fixture f = fixture("Q13Refund");
        MvcResult cancelled = cancel(f);
        assertThat(cancelled.getResponse().getStatus()).as(body(cancelled)).isEqualTo(200);

        MvcResult quote = preview(f, f.parent(), "REFUND", null);
        assertThat(quote.getResponse().getStatus()).as(body(quote)).isEqualTo(200);
        JsonNode quoteJson = json(quote);
        String hash = quoteJson.get("quoteHash").asText();
        String amount = quoteJson.get("amount").decimalValue().toPlainString();
        assertThat(quoteJson.get("sessions").asInt()).isEqualTo(10);

        MvcResult chosen = choose(f, f.parent(), "REFUND", hash);
        assertThat(chosen.getResponse().getStatus()).as(body(chosen)).isEqualTo(200);
        int decisionId = json(chosen).get("id").asInt();
        assertThat(json(chosen).get("resolved").asBoolean()).isFalse();

        MvcResult replay = choose(f, f.parent(), "REFUND", hash);
        assertThat(replay.getResponse().getStatus()).as(body(replay)).isEqualTo(200);
        assertThat(json(replay).get("id").asInt()).isEqualTo(decisionId);

        MvcResult changed = choose(f, f.parent(), "REFUND", "b".repeat(64));
        assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(400);
        assertThat(body(changed)).contains("CANCELLATION_CHOICE_EXISTS");

        MvcResult wrongAmount = refund(f, f.owner(), "Q13-RECEIPT-WRONG", "1");
        assertThat(wrongAmount.getResponse().getStatus()).as(body(wrongAmount)).isEqualTo(400);
        assertThat(body(wrongAmount)).contains("REFUND_AMOUNT_MISMATCH");

        MvcResult paid = refund(f, f.owner(), "Q13-RECEIPT-1", amount);
        assertThat(paid.getResponse().getStatus()).as(body(paid)).isEqualTo(200);
        assertThat(json(paid).get("resolved").asBoolean()).isTrue();
        assertThat(json(paid).get("refundReference").asText()).isEqualTo("Q13-RECEIPT-1");
        assertThat(json(paid).get("exitId").asInt()).isPositive();

        MvcResult paidAgain = refund(f, f.owner(), "Q13-RECEIPT-1", amount);
        assertThat(paidAgain.getResponse().getStatus()).as(body(paidAgain)).isEqualTo(200);
        assertThat(json(paidAgain).get("exitId").asInt()).isEqualTo(json(paid).get("exitId").asInt());
        assertThat(exits.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(f.student().getId(), f.clazz().getId()))
                .hasSize(1);

        MvcResult different = refund(f, f.owner(), "Q13-RECEIPT-2", amount);
        assertThat(different.getResponse().getStatus()).as(body(different)).isEqualTo(400);
        assertThat(body(different)).contains("REFUND_REFERENCE_MISMATCH");

        assertThat(enrollments.findByStudentIdAndClassId(f.student().getId(), f.clazz().getId())
                .orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.WITHDRAWN);
    }

    @Test
    void guardianChoosesTuitionCreditAndItResolvesWithoutCenterStep() throws Exception {
        // TC-B-05: prod CHECK constraints/triggers only knew TRANSFER and REFUND, so CREDIT returned 500.
        Fixture f = fixture("Q13Credit");
        assertThat(cancel(f).getResponse().getStatus()).isEqualTo(200);
        JsonNode quote = json(preview(f, f.parent(), "CREDIT", null));
        MvcResult chosen = choose(f, f.parent(), "CREDIT", quote.get("quoteHash").asText());
        assertThat(chosen.getResponse().getStatus()).as(body(chosen)).isEqualTo(200);
        assertThat(json(chosen).get("choice").asText()).isEqualTo("CREDIT");
        assertThat(json(chosen).get("resolved").asBoolean()).isTrue();
        assertThat(enrollments.findByStudentIdAndClassId(f.student().getId(), f.clazz().getId())
                .orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.WITHDRAWN);
    }

    @Test
    void guardianConfirmsMakeupAndItResolves() throws Exception {
        Fixture f = fixture("Q13Makeup");
        assertThat(cancel(f).getResponse().getStatus()).isEqualTo(200);
        JsonNode quote = json(preview(f, f.parent(), "MAKEUP", null));
        MvcResult chosen = choose(f, f.parent(), "MAKEUP", quote.get("quoteHash").asText());
        assertThat(chosen.getResponse().getStatus()).as(body(chosen)).isEqualTo(200);
        assertThat(json(chosen).get("choice").asText()).isEqualTo("MAKEUP");
        assertThat(json(chosen).get("resolved").asBoolean()).isTrue();
    }

    @Test
    void parentAndStaffListsExposePendingAndResolvedChoices() throws Exception {
        Fixture f = fixture("Q13Lists");
        MvcResult cancelled = cancel(f);
        assertThat(cancelled.getResponse().getStatus()).as(body(cancelled)).isEqualTo(200);

        MvcResult parentList = mockMvc.perform(MockMvcRequestBuilders.get(
                        "/api/app/students/" + f.student().getId() + "/class-cancellations")
                .header("Authorization", bearer(f.parent()))).andReturn();
        assertThat(parentList.getResponse().getStatus()).as(body(parentList)).isEqualTo(200);
        JsonNode pending = json(parentList).get(0);
        assertThat(pending.get("id").isNull()).isTrue();
        assertThat(pending.get("choice").isNull()).isTrue();
        assertThat(pending.get("studentName").asText()).isEqualTo(f.student().getFullName());

        MvcResult staffPending = mockMvc.perform(MockMvcRequestBuilders.get(
                        "/api/partner/enrollments/class-cancellations/" + f.clazz().getId() + "/choices")
                .header("Authorization", bearer(f.owner()))).andReturn();
        assertThat(staffPending.getResponse().getStatus()).as(body(staffPending)).isEqualTo(200);
        assertThat(json(staffPending).get(0).get("studentId").asInt()).isEqualTo(f.student().getId());
        assertThat(json(staffPending).get(0).get("studentName").asText()).isEqualTo(f.student().getFullName());
        assertThat(json(staffPending).get(0).get("refundReference").isNull()).isTrue();

        MvcResult salesList = mockMvc.perform(MockMvcRequestBuilders.get(
                        "/api/partner/enrollments/class-cancellations/" + f.clazz().getId() + "/choices")
                .header("Authorization", bearer(staffOf(f.root(), StaffRole.SALES)))).andReturn();
        assertThat(salesList.getResponse().getStatus()).as(body(salesList)).isEqualTo(403);

        String hash = json(preview(f, f.parent(), "REFUND", null)).get("quoteHash").asText();
        MvcResult chosen = choose(f, f.parent(), "REFUND", hash);
        assertThat(chosen.getResponse().getStatus()).as(body(chosen)).isEqualTo(200);

        MvcResult resolved = mockMvc.perform(MockMvcRequestBuilders.get(
                        "/api/app/students/" + f.student().getId() + "/class-cancellations")
                .header("Authorization", bearer(f.parent()))).andReturn();
        assertThat(resolved.getResponse().getStatus()).as(body(resolved)).isEqualTo(200);
        assertThat(json(resolved).get(0).get("choice").asText()).isEqualTo("REFUND");
        // Parent responses no longer leak internal guardian/staff user ids (P5-2).
        assertThat(json(resolved).get(0).get("guardianUserId").isNull()).isTrue();
        assertThat(json(resolved).get(0).get("refundRecordedByUserId").isNull()).isTrue();
        assertThat(json(resolved).get(0).get("refundReference").isNull()).isTrue();
    }

    @Test
    void secondGuardianCannotReplaceTheFirstGuardianChoice() throws Exception {
        Fixture f = fixture("Q13Dispute");
        AcademicProgram program = programs.save(AcademicProgram.builder()
                .partnerId(f.root().getId()).name("Q13 program " + uid()).build());
        Course course = courses.save(Course.builder().partnerId(f.root().getId())
                .programId(program.getId()).title("Q13 course " + uid()).build());
        f.clazz().setCourseId(course.getId());
        classRepository.save(f.clazz());
        ClassEntity destination = classOf(f.root());
        destination.setCourseId(course.getId());
        classRepository.save(destination);

        User secondUser = parentOf(f.root());
        Parent second = parentRepository.findAll().stream()
                .filter(p -> secondUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        guardians.save(StudentGuardian.builder().studentId(f.student().getId()).parentId(second.getId())
                .relationship("Guardian").canView(true).canReceiveNotices(true).canPay(true)
                .canPickup(false).restricted(false).build());

        MvcResult cancelled = cancel(f);
        assertThat(cancelled.getResponse().getStatus()).as(body(cancelled)).isEqualTo(200);

        String refundHash = json(preview(f, f.parent(), "REFUND", null)).get("quoteHash").asText();
        MvcResult first = choose(f, f.parent(), "REFUND", refundHash);
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);

        String transferHash = json(preview(f, secondUser, "TRANSFER", destination.getId()))
                .get("quoteHash").asText();
        MvcResult conflict = choose(f, secondUser, "TRANSFER", transferHash);
        assertThat(conflict.getResponse().getStatus()).as(body(conflict)).isEqualTo(400);
        assertThat(body(conflict)).contains("CANCELLATION_CHOICE_EXISTS");

        MvcResult replay = choose(f, secondUser, "REFUND", refundHash);
        assertThat(replay.getResponse().getStatus()).as(body(replay)).isEqualTo(200);
        assertThat(json(replay).get("id").asInt()).isEqualTo(json(first).get("id").asInt());
    }

    @Test
    void staleQuoteCannotCreateConsentAndForeignOrStaffCannotRecordRefund() throws Exception {
        Fixture f = fixture("Q13Stale");
        assertThat(cancel(f).getResponse().getStatus()).isEqualTo(200);
        String hash = json(preview(f, f.parent(), "REFUND", null)).get("quoteHash").asText();

        ledgerRows.save(SessionLedgerEntry.builder().studentId(f.student().getId()).classId(f.clazz().getId())
                .moovPassKeyId(f.key().getId()).entryType(LedgerEntryType.CONSUME).quantity(-1)
                .reason("stale quote").build());
        f.key().setRemainingSessions(9);
        keys.save(f.key());

        MvcResult stale = choose(f, f.parent(), "REFUND", hash);
        assertThat(stale.getResponse().getStatus()).as(body(stale)).isEqualTo(400);
        assertThat(body(stale)).contains("CANCELLATION_QUOTE_CHANGED");
        assertThat(enrollments.findByStudentIdAndClassId(f.student().getId(), f.clazz().getId())
                .orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);

        User otherParent = parentOf(f.root());
        MvcResult foreign = preview(f, otherParent, "REFUND", null);
        assertThat(foreign.getResponse().getStatus()).as(body(foreign)).isEqualTo(403);

        String fresh = json(preview(f, f.parent(), "REFUND", null)).get("quoteHash").asText();
        assertThat(choose(f, f.parent(), "REFUND", fresh).getResponse().getStatus()).isEqualTo(200);
        MvcResult staffRefund = refund(f, staffOf(f.root(), StaffRole.RECEPTION), "Q13-STAFF", "1000000");
        assertThat(staffRefund.getResponse().getStatus()).as(body(staffRefund)).isEqualTo(403);
        assertThat(exits.findByStudentIdAndClassIdOrderByCreatedAtDescIdDesc(f.student().getId(), f.clazz().getId()))
                .isEmpty();
    }
}
