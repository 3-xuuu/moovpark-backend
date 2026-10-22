package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** A5-04: HTTP quote confirmation, cash receipt, tuition liability, financial permissions and replay. */
class EnrollmentTransferIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON=new ObjectMapper();
    @Autowired EnrollmentChangeService changes;
    @Autowired SessionLedgerService sessions;
    @Autowired SessionLedgerRepository ledger;
    @Autowired MoovPassKeyRepository keys;
    @Autowired InvoiceRepository invoices;
    @Autowired RevenueLedgerService revenues;
    @Autowired EnrollmentExitService exits;
    @Autowired TuitionPlanRepository plans;
    @Autowired ClassTuitionPlanRepository links;
    @Autowired TuitionCreditEntryRepository credits;
    @Autowired EnrollmentTransferRepository transfers;
    @Autowired TuitionChargeRepository charges;
    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired ClassCancellationService cancellations;

    private final class Setup {
        final Partner root=rootCenter("A504"+uid());
        final User owner=ownerUserOf(root),parent=parentOf(root);
        final Integer parentId=parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        final Student child=studentOf(root,parentId);
        final ClassEntity from=classOf(root),to=classOf(root);
        final TuitionPlan plan;
        final MoovPassKey key;
        Setup(String targetUnit) throws Exception {
            root.setCountry("VN");partnerRepository.save(root);enrollStudent(child,from);
            var reg=registrationRequestRepository.save(RegistrationRequest.builder().studentId(child.getId()).classId(from.getId())
                    .partnerId(root.getId()).status(RegistrationStatus.CONFIRMED).termsVersion("old-signed")
                    .policySnapshot(JSON.readTree("{\"withdrawal\":{\"adminFeePercent\":0}}" )).build());
            var sc=studentClassRepository.findByStudentIdAndClassId(child.getId(),from.getId()).orElseThrow();
            sc.setRegistrationRequestId(reg.getId());studentClassRepository.save(sc);
            var invoice=invoices.save(Invoice.builder().registrationRequestId(reg.getId()).partnerId(root.getId())
                    .amount(new BigDecimal("1000000")).status(InvoiceStatus.CONFIRMED).build());
            revenues.recordRegistrationRevenue(reg,invoice);
            key=keys.save(MoovPassKey.builder().studentId(child.getId()).classId(from.getId()).partnerId(root.getId())
                    .registrationRequestId(reg.getId()).passType(3).passCategory(2).durationDays(0).totalSessions(10).remainingSessions(8)
                    .keyCode("A504"+uid()).generatedAt(LocalDateTime.now()).build());
            sessions.recordPurchase(key,10,"REGISTRATION",reg.getId(),null,new BigDecimal("1000000"),"VND");
            ledger.save(SessionLedgerEntry.builder().studentId(child.getId()).classId(from.getId()).moovPassKeyId(key.getId())
                    .entryType(LedgerEntryType.CONSUME).quantity(-2).build());
            plan=plans.save(TuitionPlan.builder().partnerId(root.getId()).name("Destination "+uid()).chargeType(TuitionChargeType.PER_SESSION)
                    .pricePerSession(new BigDecimal(targetUnit)).currencyCode("VND").effectiveFrom(LocalDateTime.now()).build());
            links.save(ClassTuitionPlan.builder().classId(to.getId()).tuitionPlanId(plan.getId()).build());
        }
        String quote() throws Exception {
            var response=mockMvc.perform(get("/api/partner/enrollments/transfer-preview").param("studentId",child.getId().toString())
                    .param("fromClassId",from.getId().toString()).param("toClassId",to.getId().toString())
                    .param("tuitionPlanId",plan.getId().toString()).header("Authorization",bearer(owner))).andReturn();
            assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
            return JSON.readTree(body(response)).get("quoteHash").asText();
        }
        org.springframework.test.web.servlet.MvcResult execute(String hash,User caller) throws Exception {
            String json="{\"studentId\":"+child.getId()+",\"fromClassId\":"+from.getId()+",\"toClassId\":"+to.getId()
                    +",\"tuitionPlanId\":"+plan.getId()+",\"quoteHash\":\""+hash+"\",\"paymentMethod\":\"CASH\",\"reason\":\"New schedule\"}";
            return mockMvc.perform(post("/api/partner/enrollments/transfer").header("Authorization",bearer(caller))
                    .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        }
    }
    @Test void higherPriceCreatesOnlyDifferenceReceiptAndKeepsSignedTerms() throws Exception {
        Setup s=new Setup("200000");var response=s.execute(s.quote(),s.owner);
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        var json=JSON.readTree(body(response));assertThat(json.get("difference").decimalValue()).isEqualByComparingTo("800000");
        var invoice=invoices.findById(json.get("invoiceId").asInt()).orElseThrow();
        assertThat(invoice.getAmount()).isEqualByComparingTo("800000");assertThat(invoice.getCustodianNodeId()).isEqualTo(s.root.getId());
        assertThat(sessions.lotValue(s.child.getId(),s.to.getId(),List.of(s.key.getId())).remainingValue()).isEqualByComparingTo("1600000");
        var destination=studentClassRepository.findByStudentIdAndClassId(s.child.getId(),s.to.getId()).orElseThrow();
        assertThat(destination.getTransferTermsVersion()).isEqualTo("old-signed");assertThat(destination.getRegistrationRequestId()).isNull();
    }
    @Test void cheaperPriceCreditsTuitionOnceAndParentCanReadOwnBalance() throws Exception {
        Setup s=new Setup("50000");String hash=s.quote();var response=s.execute(hash,s.owner);
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        int id=JSON.readTree(body(response)).get("transferId").asInt();
        assertThat(credits.findByTransferIdOrderByIdAsc(id).stream().map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("400000");
        var retry=s.execute(hash,s.owner);assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(JSON.readTree(body(retry)).get("transferId").asInt()).isEqualTo(id);
        assertThat(credits.findByTransferIdOrderByIdAsc(id)).hasSize(1);
        String url="/api/app/students/"+s.child.getId()+"/tuition-credits";
        var balance=mockMvc.perform(get(url).header("Authorization",bearer(s.parent))).andReturn();
        assertThat(balance.getResponse().getStatus()).as(body(balance)).isEqualTo(200);
        assertThat(JSON.readTree(body(balance)).get(0).get("amount").decimalValue()).isEqualByComparingTo("400000");
        assertThat(mockMvc.perform(get(url).header("Authorization",bearer(parentOf(s.root)))).andReturn().getResponse().getStatus()).isEqualTo(403);
    }
    @Test void transferCreditPaysNewTuitionOnceAndCanBeReturnedAsTuitionCredit() throws Exception {
        Setup s=new Setup("50000");var transfer=s.execute(s.quote(),s.owner);
        assertThat(transfer.getResponse().getStatus()).as(body(transfer)).isEqualTo(200);
        var next=classOf(s.root);
        var reg=registrationRequestRepository.save(RegistrationRequest.builder().partnerId(s.root.getId())
                .studentId(s.child.getId()).parentId(s.parentId).classId(next.getId()).status(RegistrationStatus.PAID).build());
        var charge=charges.save(TuitionCharge.builder().partnerId(s.root.getId()).registrationRequestId(reg.getId())
                .studentId(s.child.getId()).parentId(s.parentId).classId(next.getId()).sessions(4)
                .baseAmount(new BigDecimal("100000")).totalAmount(new BigDecimal("100000")).currencyCode("VND")
                .status(TuitionChargeStatus.DUE).build());
        String url="/api/app/tuition-charges/"+charge.getId()+"/pay-with-credit";
        assertThat(mockMvc.perform(post(url).header("Authorization",bearer(parentOf(s.root)))).andReturn().getResponse().getStatus()).isEqualTo(403);
        var paid=mockMvc.perform(post(url).header("Authorization",bearer(s.parent))).andReturn();
        assertThat(paid.getResponse().getStatus()).as(body(paid)).isEqualTo(200);
        int invoiceId=JSON.readTree(body(paid)).get("invoiceId").asInt();
        assertThat(invoices.findById(invoiceId).orElseThrow().getPaymentMethod()).isEqualTo(InvoicePaymentMethod.TUITION_CREDIT);
        assertThat(registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(credits.findByChargeIdOrderByIdAsc(charge.getId())).hasSize(1);
        var retry=mockMvc.perform(post(url).header("Authorization",bearer(s.parent))).andReturn();
        assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(JSON.readTree(body(retry)).get("invoiceId").asInt()).isEqualTo(invoiceId);
        assertThat(credits.findByChargeIdOrderByIdAsc(charge.getId())).hasSize(1);
        assertThat(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(s.root.getId(),s.child.getId()).stream()
                .map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("300000");
        exits.exit(new com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest(s.child.getId(),next.getId(),
                ExitOutcome.TUITION_CREDIT,new BigDecimal("100000"),"Withdraw new class",null),s.root.getId(),null,s.owner.getId(),true);
        assertThat(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(s.root.getId(),s.child.getId()).stream()
                .map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("400000");
    }

    @Test void academicCannotConfirmAdditionalPayment() throws Exception {
        Setup s=new Setup("200000");var response=s.execute(s.quote(),staffOf(s.root,StaffRole.ACADEMIC));
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(403);
        assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(s.from.getId());
    }
    @Test void sourceRegistrationCannotBeCancelledAfterItsValueMoves() throws Exception {
        Setup s=new Setup("200000");var response=s.execute(s.quote(),s.owner);
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        assertThatThrownBy(() -> exits.assertFullReversalAllowed(s.key.getRegistrationRequestId()))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class).hasMessageContaining("no longer owns");
    }

    @Test void changedPriceRejectsTheOldQuoteWithoutMovingTheStudent() throws Exception {
        Setup s=new Setup("200000");String hash=s.quote();s.plan.setPricePerSession(new BigDecimal("250000"));plans.save(s.plan);
        var response=s.execute(hash,s.owner);assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(400);
        assertThat(body(response)).contains("TRANSFER_QUOTE_CHANGED");
        assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(s.from.getId());
    }
    @Test void guardianEquivalentTransferRestoresFrozenCardAndPreservesValueDespiteHigherPrice() throws Exception {
        Setup s=new Setup("200000");
        var program=programRepository.save(AcademicProgram.builder().partnerId(s.root.getId()).name("Equivalent").build());
        var course=courseRepository.save(Course.builder().partnerId(s.root.getId()).programId(program.getId()).title("Level 1").build());
        s.from.setCourseId(course.getId());s.to.setCourseId(course.getId());classRepository.save(s.from);classRepository.save(s.to);
        var source=studentClassRepository.findByStudentIdAndClassId(s.child.getId(),s.from.getId()).orElseThrow();
        source.setStatus(EnrollmentStatus.FROZEN);studentClassRepository.save(source);s.key.revoke(MoovPassKey.REVOKE_REASON_FROZEN);keys.save(s.key);
        cancellations.cancel(s.from.getId(),"Class unavailable",s.root.getId(),null,s.owner.getId());
        String path="/api/app/students/"+s.child.getId()+"/class-cancellations/"+s.from.getId();
        var denied=mockMvc.perform(get(path+"/preview").param("choice","TRANSFER").param("destinationClassId",s.to.getId().toString())
                .header("Authorization",bearer(parentOf(s.root)))).andReturn();
        assertThat(denied.getResponse().getStatus()).as(body(denied)).isEqualTo(403);
        var preview=mockMvc.perform(get(path+"/preview").param("choice","TRANSFER").param("destinationClassId",s.to.getId().toString())
                .header("Authorization",bearer(s.parent))).andReturn();
        assertThat(preview.getResponse().getStatus()).as(body(preview)).isEqualTo(200);
        var quote=JSON.readTree(body(preview));assertThat(quote.get("amount").decimalValue()).isEqualByComparingTo("800000");
        String request="{\"choice\":\"TRANSFER\",\"destinationClassId\":"+s.to.getId()+",\"quoteHash\":\""+quote.get("quoteHash").asText()+"\"}";
        var result=mockMvc.perform(post(path+"/choice").contentType(MediaType.APPLICATION_JSON).content(request)
                .header("Authorization",bearer(s.parent))).andReturn();
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
        var decision=JSON.readTree(body(result));assertThat(decision.get("resolved").asBoolean()).isTrue();
        var moved=keys.findById(s.key.getId()).orElseThrow();assertThat(moved.isRevoked()).isFalse();assertThat(moved.getClassId()).isEqualTo(s.to.getId());
        assertThat(moved.getRemainingSessions()).isEqualTo(8);
        assertThat(sessions.lotValue(s.child.getId(),s.to.getId(),List.of(s.key.getId())).remainingValue()).isEqualByComparingTo("800000");
        assertThat(transfers.findById(decision.get("transferId").asInt()).orElseThrow().getInvoiceId()).isNull();
        assertThat(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(s.root.getId(),s.child.getId())).isEmpty();
        assertThat(classRepository.findById(s.from.getId()).orElseThrow().getClosedAt()).isNotNull();
        var replay=mockMvc.perform(post(path+"/choice").contentType(MediaType.APPLICATION_JSON).content(request)
                .header("Authorization",bearer(s.parent))).andReturn();
        assertThat(replay.getResponse().getStatus()).as(body(replay)).isEqualTo(200);
        assertThat(JSON.readTree(body(replay)).get("transferId").asInt()).isEqualTo(decision.get("transferId").asInt());
    }

}
