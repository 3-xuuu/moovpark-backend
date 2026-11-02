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
    @Autowired RegistrationService registrations;
    @Autowired MoovPassTopUpRequestRepository topUpRequests;
    @Autowired TuitionPaymentIntentRepository paymentIntents;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** planQuotaValidator là @MockBean: không bật MOOVPASS thì đơn trả bằng credit không được cấp thẻ buổi. */
    @org.junit.jupiter.api.BeforeEach
    void planAllowsMoovPass() {
        org.mockito.Mockito.when(planQuotaValidator.isFeatureAllowed(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(true);
    }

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
            // Root thu học phí: credit hoàn lại khi chuyển lớp mang theo người giữ tiền của doanh thu gốc.
            var invoice=invoices.save(Invoice.builder().registrationRequestId(reg.getId()).partnerId(root.getId()).custodianNodeId(root.getId())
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
            return executeWith(hash,caller,"\"paymentMethod\":\"CASH\"");
        }
        /** {@code payment} is the JSON fragment with the payment fields, e.g. {@code "paymentMethod":"CASH"}. */
        org.springframework.test.web.servlet.MvcResult executeWith(String hash,User caller,String payment) throws Exception {
            String json="{\"studentId\":"+child.getId()+",\"fromClassId\":"+from.getId()+",\"toClassId\":"+to.getId()
                    +",\"tuitionPlanId\":"+plan.getId()+",\"quoteHash\":\""+hash+"\","+payment+",\"reason\":\"New schedule\"}";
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

    private final class NextTransfer {
        final Setup setup;
        final ClassEntity destination;
        final TuitionPlan plan;
        final String hash;
        NextTransfer() throws Exception {
            this("50000","100000",null);
        }
        /**
         * A non-null {@code firstBankReference} makes the first transfer a bank transfer into the root's only account; it only
         * leaves a receipt when {@code firstUnit} prices above the 100000 the source sessions were bought at.
         */
        NextTransfer(String firstUnit,String secondUnit,String firstBankReference) throws Exception {
            setup=new Setup(firstUnit);
            if (firstBankReference==null) {
                assertThat(setup.execute(setup.quote(),setup.owner).getResponse().getStatus()).isEqualTo(200);
            } else {
                setup.root.setBankAccounts(new java.util.ArrayList<>(List.of(new BankAccount("0011","VCB","ROOT",null,true,"970436"))));
                partnerRepository.save(setup.root);
                var first=setup.executeWith(setup.quote(),setup.owner,bank(0,firstBankReference));
                assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
            }
            destination=classOf(setup.root);
            plan=plans.save(TuitionPlan.builder().partnerId(setup.root.getId()).name("Credit destination "+uid())
                    .chargeType(TuitionChargeType.PER_SESSION).pricePerSession(new BigDecimal(secondUnit))
                    .currencyCode("VND").effectiveFrom(LocalDateTime.now()).build());
            links.save(ClassTuitionPlan.builder().classId(destination.getId()).tuitionPlanId(plan.getId()).build());
            var response=mockMvc.perform(get("/api/partner/enrollments/transfer-preview")
                    .param("studentId",setup.child.getId().toString()).param("fromClassId",setup.to.getId().toString())
                    .param("toClassId",destination.getId().toString()).param("tuitionPlanId",plan.getId().toString())
                    .header("Authorization",bearer(setup.owner))).andReturn();
            assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
            hash=JSON.readTree(body(response)).get("quoteHash").asText();
        }
        org.springframework.test.web.servlet.MvcResult pay(User caller,String method) throws Exception {
            return payWith(caller,"\"paymentMethod\":\""+method+"\"");
        }
        org.springframework.test.web.servlet.MvcResult payWith(User caller,String payment) throws Exception {
            String json="{\"studentId\":"+setup.child.getId()+",\"fromClassId\":"+setup.to.getId()+",\"toClassId\":"+destination.getId()
                    +",\"tuitionPlanId\":"+plan.getId()+",\"quoteHash\":\""+hash+"\","+payment+",\"reason\":\"Credit transfer\"}";
            return mockMvc.perform(post("/api/partner/enrollments/transfer").header("Authorization",bearer(caller))
                    .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        }
        BigDecimal balance() {
            return credits.findByRootTenantIdAndStudentIdOrderByIdAsc(setup.root.getId(),setup.child.getId()).stream()
                    .map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
        }
    }
    @Test void creditPaysTransferDifferenceOnceKeepsValueAndRefundsDestinationFunding() throws Exception {
        var next=new NextTransfer();var s=next.setup;
        var academic=staffOf(s.root,StaffRole.ACADEMIC);
        assertThat(next.pay(academic,"TUITION_CREDIT").getResponse().getStatus()).isEqualTo(403);
        assertThat(next.pay(s.parent,"TUITION_CREDIT").getResponse().getStatus()).isEqualTo(403);
        var response=next.pay(s.owner,"TUITION_CREDIT");
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        var json=JSON.readTree(body(response));int transfer=json.get("transferId").asInt(),invoice=json.get("invoiceId").asInt();
        assertThat(json.get("difference").decimalValue()).isEqualByComparingTo("400000");
        assertThat(credits.findByAppliedTransferIdOrderByIdAsc(transfer)).singleElement().satisfies(d -> {
            assertThat(d.getAmount()).isEqualByComparingTo("-400000");assertThat(d.getEntryType()).isEqualTo("TRANSFER_APPLICATION");
            assertThat(d.getStudentId()).isEqualTo(s.child.getId());assertThat(d.getCustodianNodeId()).isEqualTo(s.root.getId());
        });
        var receipt=invoices.findById(invoice).orElseThrow();
        assertThat(receipt.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.TUITION_CREDIT);
        assertThat(receipt.getAmount()).isEqualByComparingTo("400000");assertThat(receipt.getCustodianNodeId()).isNull();
        assertThat(next.balance()).isZero();
        var value=sessions.lotValue(s.child.getId(),next.destination.getId(),List.of(s.key.getId()));
        assertThat(value.balance()).isEqualTo(8);assertThat(value.remainingValue()).isEqualByComparingTo("800000");
        assertThat(studentClassRepository.findByStudentIdAndClassId(s.child.getId(),next.destination.getId()).orElseThrow()
                .getTransferTermsVersion()).isEqualTo("old-signed");
        var retry=next.pay(s.owner,"TUITION_CREDIT");assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(JSON.readTree(body(retry)).get("invoiceId").asInt()).isEqualTo(invoice);
        assertThat(next.pay(academic,"TUITION_CREDIT").getResponse().getStatus()).isEqualTo(403);
        var mismatch=next.pay(s.owner,"CASH");assertThat(mismatch.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(mismatch)).contains("TRANSFER_PAYMENT_MISMATCH");
        exits.exit(new com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest(s.child.getId(),next.destination.getId(),
                ExitOutcome.TUITION_CREDIT,new BigDecimal("800000"),"Withdraw credit transfer",null),s.root.getId(),null,s.owner.getId(),true);
        assertThat(next.balance()).isEqualByComparingTo("800000");
        assertThat(next.pay(s.owner,"TUITION_CREDIT").getResponse().getStatus()).isEqualTo(200);
        assertThat(credits.findByAppliedTransferIdOrderByIdAsc(transfer)).hasSize(1);
        assertThat(keys.findById(s.key.getId()).orElseThrow().isRevoked()).isTrue();
    }
    @Test void insufficientTransferCreditLeavesSourceAndExistingCashBehaviorIntact() throws Exception {
        Setup s=new Setup("200000");String hash=s.quote();
        String json="{\"studentId\":"+s.child.getId()+",\"fromClassId\":"+s.from.getId()+",\"toClassId\":"+s.to.getId()
                +",\"tuitionPlanId\":"+s.plan.getId()+",\"quoteHash\":\""+hash+"\",\"paymentMethod\":\"TUITION_CREDIT\"}";
        var response=mockMvc.perform(post("/api/partner/enrollments/transfer").header("Authorization",bearer(s.owner))
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(400);
        assertThat(body(response)).contains("TUITION_CREDIT_INSUFFICIENT");
        assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(s.from.getId());
        assertThat(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(s.root.getId(),s.child.getId())).isEmpty();
        assertThat(transfers.findByRootTenantIdAndQuoteHash(s.root.getId(),hash)).isEmpty();
        assertThat(s.execute(hash,s.owner).getResponse().getStatus()).isEqualTo(200);
    }
    private static String bank(int index,String reference) {
        return "\"paymentMethod\":\"BANK_TRANSFER\",\"bankAccountIndex\":"+index+",\"paymentReference\":\""+reference+"\"";
    }
    @Test void bankTransferRecordsAccountAndReferenceAndRejectsReuse() throws Exception {
        String used="FT"+uid(),fresh="FT"+uid();
        var next=new NextTransfer("150000","300000",used);var s=next.setup;
        assertThat(invoices.findAll()).filteredOn(i -> used.equals(i.getPaymentReference())).singleElement().satisfies(i -> {
            assertThat(i.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
            assertThat(i.getCustodianNodeId()).isEqualTo(s.root.getId());assertThat(i.getBankInfoSnapshot()).isNotNull();
            assertThat(i.getEnrollmentTransferId()).isNotNull();
        });
        var reused=next.payWith(s.owner,bank(0,used));
        assertThat(reused.getResponse().getStatus()).as(body(reused)).isEqualTo(400);
        assertThat(body(reused)).contains("TRANSFER_PAYMENT_REFERENCE_USED");
        assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(s.to.getId());
        var response=next.payWith(s.owner,bank(0,fresh));
        assertThat(response.getResponse().getStatus()).as(body(response)).isEqualTo(200);
        var receipt=invoices.findById(JSON.readTree(body(response)).get("invoiceId").asInt()).orElseThrow();
        assertThat(receipt.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
        assertThat(receipt.getPaymentReference()).isEqualTo(fresh);assertThat(receipt.getCustodianNodeId()).isEqualTo(s.root.getId());
        assertThat(receipt.getAmount()).isEqualByComparingTo("1200000");
        assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(next.destination.getId());
    }
    @Test void invalidManualEvidenceChangesNothingThenCashStillWorks() throws Exception {
        var next=new NextTransfer();var s=next.setup;
        s.root.setBankAccounts(new java.util.ArrayList<>(List.of(new BankAccount("0011","VCB","ROOT",null,true,"970436"))));
        partnerRepository.save(s.root);
        String[][] rejected={
                {"\"paymentMethod\":\"BANK_TRANSFER\"","TRANSFER_BANK_EVIDENCE_REQUIRED"},
                {"\"paymentMethod\":\"BANK_TRANSFER\",\"bankAccountIndex\":0,\"paymentReference\":\"   \"","TRANSFER_BANK_EVIDENCE_REQUIRED"},
                {bank(7,"FT"+uid()),"TRANSFER_BANK_INVALID"},
                {bank(-1,"FT"+uid()),"TRANSFER_PAYMENT_EVIDENCE_INVALID"},
                {bank(0,"X".repeat(201)),"size must be between 0 and 200"},
                {"\"paymentMethod\":\"CASH\",\"bankAccountIndex\":0","TRANSFER_PAYMENT_EVIDENCE_INVALID"}};
        for (var c:rejected) {
            var response=next.payWith(s.owner,c[0]);
            assertThat(response.getResponse().getStatus()).as(c[0]+" "+body(response)).isEqualTo(400);
            assertThat(body(response)).contains(c[1]);
        }
        assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(s.to.getId());
        assertThat(next.payWith(s.owner,"\"paymentMethod\":\"CASH\"").getResponse().getStatus()).isEqualTo(200);
    }
    @Test void concurrentSameCreditTransferUsesOneSettlement() throws Exception {
        var next=new NextTransfer();var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var first=pool.submit(() -> next.pay(next.setup.owner,"TUITION_CREDIT"));
            var second=pool.submit(() -> next.pay(next.setup.owner,"TUITION_CREDIT"));
            var a=first.get(20,java.util.concurrent.TimeUnit.SECONDS);var b=second.get(20,java.util.concurrent.TimeUnit.SECONDS);
            assertThat(a.getResponse().getStatus()).as(body(a)).isEqualTo(200);
            assertThat(b.getResponse().getStatus()).as(body(b)).isEqualTo(200);
            int id=JSON.readTree(body(a)).get("transferId").asInt();
            assertThat(JSON.readTree(body(b)).get("transferId").asInt()).isEqualTo(id);
            assertThat(credits.findByAppliedTransferIdOrderByIdAsc(id)).hasSize(1);
            assertThat(next.balance()).isZero();assertThat(keys.findById(next.setup.key.getId()).orElseThrow().getRemainingSessions()).isEqualTo(8);
        } finally {pool.shutdownNow();}
    }
    @Test void failedTransferLotWriteRollsBackCreditInvoiceAndEnrollment() throws Exception {
        var next=new NextTransfer();var s=next.setup;String name="fail_credit_transfer_"+java.util.UUID.randomUUID().toString().replace("-","");
        jdbc.execute("CREATE FUNCTION "+name+"() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.ref_type='TRANSFER_PRICED' AND NEW.student_id="
                +s.child.getId()+" AND NEW.class_id="+next.destination.getId()+" THEN RAISE EXCEPTION 'credit transfer test failure'; END IF; RETURN NEW; END $$");
        jdbc.execute("CREATE TRIGGER "+name+" BEFORE INSERT ON session_ledger FOR EACH ROW EXECUTE FUNCTION "+name+"()");
        try {
            try {assertThat(next.pay(s.owner,"TUITION_CREDIT").getResponse().getStatus()).isGreaterThanOrEqualTo(400);}
            catch (jakarta.servlet.ServletException expected) {assertThat(expected).hasStackTraceContaining("credit transfer test failure");}
            assertThat(next.balance()).isEqualByComparingTo("400000");
            assertThat(transfers.findByRootTenantIdAndQuoteHash(s.root.getId(),next.hash)).isEmpty();
            assertThat(keys.findById(s.key.getId()).orElseThrow().getClassId()).isEqualTo(s.to.getId());
            assertThat(studentClassRepository.findByStudentIdAndClassId(s.child.getId(),s.to.getId()).orElseThrow().getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
            assertThat(ledger.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(s.child.getId(),next.destination.getId())).isEmpty();
        } finally {jdbc.execute("DROP TRIGGER "+name+" ON session_ledger");jdbc.execute("DROP FUNCTION "+name+"()");}
    }
    @Test void creditTransferAndTopUpCannotSpendTheSameBalance() throws Exception {
        var next=new NextTransfer();var s=next.setup;var topUp=creditTopUp(s,"100000");
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var transfer=pool.submit(() -> next.pay(s.owner,"TUITION_CREDIT"));
            var topup=pool.submit(() -> payCreditTopUp(topUp,s.parent,false));
            var a=transfer.get(20,java.util.concurrent.TimeUnit.SECONDS);var b=topup.get(20,java.util.concurrent.TimeUnit.SECONDS);
            assertThat(List.of(a.getResponse().getStatus(),b.getResponse().getStatus())).containsExactlyInAnyOrder(200,400);
            var key=keys.findById(s.key.getId()).orElseThrow();
            if (a.getResponse().getStatus()==200) {
                assertThat(next.balance()).isZero();assertThat(key.getClassId()).isEqualTo(next.destination.getId());
                assertThat(key.getRemainingSessions()).isEqualTo(8);
                assertThat(topUpRequests.findById(topUp.getId()).orElseThrow().getStatus()).isEqualTo(MoovPassTopUpRequestStatus.APPROVED);
            } else {
                assertThat(next.balance()).isEqualByComparingTo("300000");assertThat(key.getClassId()).isEqualTo(s.to.getId());
                assertThat(key.getRemainingSessions()).isEqualTo(13);
                assertThat(transfers.findByRootTenantIdAndQuoteHash(s.root.getId(),next.hash)).isEmpty();
            }
        } finally {pool.shutdownNow();}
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
        // The mocked plan validator denies every feature by default, so no bundled MoovPass (and no priced lot) would be issued.
        org.mockito.Mockito.when(planQuotaValidator.isFeatureAllowed(org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.any())).thenReturn(true);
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

    private TuitionCharge mixedCharge(Setup s,String amount) {
        var next=classOf(s.root);
        var reg=registrationRequestRepository.save(RegistrationRequest.builder().partnerId(s.root.getId())
                .studentId(s.child.getId()).parentId(s.parentId).classId(next.getId()).status(RegistrationStatus.PAID).build());
        return charges.save(TuitionCharge.builder().partnerId(s.root.getId()).registrationRequestId(reg.getId())
                .studentId(s.child.getId()).parentId(s.parentId).classId(next.getId()).sessions(4)
                .baseAmount(new BigDecimal(amount)).totalAmount(new BigDecimal(amount)).currencyCode("VND")
                .status(TuitionChargeStatus.DUE).build());
    }
    private org.springframework.test.web.servlet.MvcResult mixedPayment(TuitionCharge charge,User caller,String credit,String cash) throws Exception {
        return mockMvc.perform(post("/api/partner/tuition-charges/"+charge.getId()+"/pay-with-credit-and-cash")
                .header("Authorization",bearer(caller)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"creditAmount\":"+credit+",\"collectedAmount\":"+cash+",\"paymentMethod\":\"CASH\"}")).andReturn();
    }
    @Test void mixedPaymentDebitsOnlyChosenCreditAndReplaysOneReceipt() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var charge=mixedCharge(s,"100000");
        assertThat(mixedPayment(charge,s.parent,"30000","70000").getResponse().getStatus()).isEqualTo(403);
        assertThat(mixedPayment(charge,staffOf(s.root,StaffRole.ACADEMIC),"30000","70000").getResponse().getStatus()).isEqualTo(403);
        assertThat(mixedPayment(charge,ownerUserOf(rootCenter("foreign"+uid())),"30000","70000").getResponse().getStatus()).isEqualTo(403);
        assertThat(mixedPayment(charge,s.owner,"30000","69999").getResponse().getStatus()).isEqualTo(400);
        var paid=mixedPayment(charge,s.owner,"30000","70000");
        assertThat(paid.getResponse().getStatus()).as(body(paid)).isEqualTo(200);
        var json=JSON.readTree(body(paid));int invoiceId=json.get("invoiceId").asInt();
        assertThat(json.get("creditAmount").decimalValue()).isEqualByComparingTo("30000");
        assertThat(json.get("collectedAmount").decimalValue()).isEqualByComparingTo("70000");
        assertThat(json.get("currencyCode").asText()).isEqualTo("VND");
        var invoice=invoices.findById(invoiceId).orElseThrow();
        assertThat(invoice.getAmount()).isEqualByComparingTo("100000");
        assertThat(invoice.getTuitionCreditAmount()).isEqualByComparingTo("30000");
        assertThat(invoice.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.CASH);
        assertThat(credits.findByChargeIdOrderByIdAsc(charge.getId())).singleElement()
                .satisfies(e -> assertThat(e.getAmount()).isEqualByComparingTo("-30000"));
        assertThat(charges.findById(charge.getId()).orElseThrow().getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        var retry=mixedPayment(charge,s.owner,"30000","70000");
        assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(JSON.readTree(body(retry)).get("invoiceId").asInt()).isEqualTo(invoiceId);
        assertThat(mixedPayment(charge,s.owner,"20000","80000").getResponse().getStatus()).isEqualTo(400);
        assertThat(credits.findByChargeIdOrderByIdAsc(charge.getId())).hasSize(1);
        assertThatThrownBy(() -> registrations.cancelConfirmed(charge.getRegistrationRequestId(),s.root.getId(),"Cancel mixed"))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class).hasMessageContaining("withdrawal");
    }
    @Test void failedMixedConfirmationRollsBackCreditApplications() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var charge=mixedCharge(s,"100000");
        var reg=registrationRequestRepository.findById(charge.getRegistrationRequestId()).orElseThrow();
        reg.setStatus(RegistrationStatus.CANCELLED);registrationRequestRepository.save(reg);
        var result=mixedPayment(charge,s.owner,"30000","70000");
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(400);
        assertThat(credits.findByChargeIdOrderByIdAsc(charge.getId())).isEmpty();
        assertThat(charges.findById(charge.getId()).orElseThrow().getStatus()).isEqualTo(TuitionChargeStatus.DUE);
        assertThat(invoices.findByRegistrationRequestId(reg.getId())).isEmpty();
    }
    @Test void concurrentMixedChargesCannotSpendTheSameCreditTwice() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var first=mixedCharge(s,"400000");var second=mixedCharge(s,"400000");
        var ready=new java.util.concurrent.CountDownLatch(2);var go=new java.util.concurrent.CountDownLatch(1);
        try(var executor=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var results=List.of(first,second).stream().map(c -> executor.submit(() -> {
                ready.countDown();if (!go.await(10,java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("start timeout");
                return mixedPayment(c,s.owner,"300000","100000");
            })).toList();
            assertThat(ready.await(10,java.util.concurrent.TimeUnit.SECONDS)).isTrue();go.countDown();
            var statuses=new java.util.ArrayList<Integer>();
            for (var result:results) statuses.add(result.get(30,java.util.concurrent.TimeUnit.SECONDS).getResponse().getStatus());
            assertThat(statuses).containsExactlyInAnyOrder(200,400);
        }
        var applications=new java.util.ArrayList<TuitionCreditEntry>();
        applications.addAll(credits.findByChargeIdOrderByIdAsc(first.getId()));applications.addAll(credits.findByChargeIdOrderByIdAsc(second.getId()));
        assertThat(applications.stream().map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("-300000");
        assertThat(List.of(charges.findById(first.getId()).orElseThrow(),charges.findById(second.getId()).orElseThrow()))
                .filteredOn(c -> c.getStatus()==TuitionChargeStatus.PAID).hasSize(1);
    }

    private MoovPassTopUpRequest creditTopUp(Setup s,String amount) {
        return topUpRequests.save(MoovPassTopUpRequest.builder().partnerId(s.root.getId()).studentId(s.child.getId())
                .parentId(s.parentId).moovPassKeyId(s.key.getId()).requestedSessions(5).approvedSessions(5)
                .baseAmount(new BigDecimal(amount)).totalAmount(new BigDecimal(amount)).currencyCode("VND")
                .status(MoovPassTopUpRequestStatus.APPROVED).approvedAt(LocalDateTime.now()).build());
    }
    private org.springframework.test.web.servlet.MvcResult payCreditTopUp(MoovPassTopUpRequest request,User caller,boolean staff) throws Exception {
        String path=staff?"/api/partner/moovpass-topup-requests/":"/api/app/moovpass/top-up-requests/";
        return mockMvc.perform(post(path+request.getId()+"/pay-with-credit").header("Authorization",bearer(caller))).andReturn();
    }
    @Test void approvedTopUpCanUseCreditOnceAndItsValueReturnsThroughWithdrawal() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var request=creditTopUp(s,"100000");
        assertThat(payCreditTopUp(request,parentOf(s.root),false).getResponse().getStatus()).isEqualTo(403);
        assertThat(payCreditTopUp(request,staffOf(s.root,StaffRole.ACADEMIC),true).getResponse().getStatus()).isEqualTo(403);
        var paid=payCreditTopUp(request,s.parent,false);
        assertThat(paid.getResponse().getStatus()).as(body(paid)).isEqualTo(200);
        var json=JSON.readTree(body(paid));int invoiceId=json.get("invoiceId").asInt();
        assertThat(json.get("sessions").asInt()).isEqualTo(5);assertThat(json.get("amount").decimalValue()).isEqualByComparingTo("100000");
        assertThat(keys.findById(s.key.getId()).orElseThrow().getRemainingSessions()).isEqualTo(13);
        assertThat(topUpRequests.findById(request.getId()).orElseThrow().getStatus()).isEqualTo(MoovPassTopUpRequestStatus.PAID);
        assertThat(invoices.findById(invoiceId).orElseThrow().getPaymentMethod()).isEqualTo(InvoicePaymentMethod.TUITION_CREDIT);
        assertThat(credits.findByTopupRequestIdOrderByIdAsc(request.getId())).singleElement()
                .satisfies(e -> assertThat(e.getAmount()).isEqualByComparingTo("-100000"));
        assertThat(sessions.lotRows(s.child.getId(),s.to.getId()).stream()
                .filter(e -> "TOPUP_TUITION_CREDIT".equals(e.getRefType()) && request.getId().equals(e.getRefId())).toList())
                .singleElement().satisfies(e -> {assertThat(e.getQuantity()).isEqualTo(5);assertThat(e.getLotAmount()).isEqualByComparingTo("100000");});
        var repeated=payCreditTopUp(request,s.owner,true);
        assertThat(repeated.getResponse().getStatus()).as(body(repeated)).isEqualTo(200);
        assertThat(JSON.readTree(body(repeated)).get("invoiceId").asInt()).isEqualTo(invoiceId);
        var accountant=staffOf(s.root,StaffRole.ACCOUNTANT);
        assertThat(payCreditTopUp(request,accountant,true).getResponse().getStatus()).isEqualTo(403);
        s.root.setFinanceSettings(new FinanceSettings(List.of(StaffRole.ACCOUNTANT),null,null));partnerRepository.save(s.root);
        var accountantReplay=payCreditTopUp(request,accountant,true);
        assertThat(accountantReplay.getResponse().getStatus()).as(body(accountantReplay)).isEqualTo(200);
        assertThat(JSON.readTree(body(accountantReplay)).get("invoiceId").asInt()).isEqualTo(invoiceId);
        assertThat(mockMvc.perform(post("/api/partner/moovpass-topup-requests/"+request.getId()+"/approve")
                .header("Authorization",bearer(accountant)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approvedSessions\":5,\"discountAmount\":0}")).andReturn().getResponse().getStatus()).isEqualTo(403);
        exits.exit(new com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest(s.child.getId(),s.to.getId(),
                ExitOutcome.TUITION_CREDIT,new BigDecimal("500000"),"Withdraw after topup",null),s.root.getId(),null,s.owner.getId(),true);
        assertThat(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(s.root.getId(),s.child.getId()).stream()
                .map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("800000");
        assertThat(payCreditTopUp(request,s.parent,false).getResponse().getStatus()).isEqualTo(200);
        assertThat(credits.findByTopupRequestIdOrderByIdAsc(request.getId())).hasSize(1);
    }
    @Test void topUpCreditRejectsInsufficientBalanceAndExistingExternalHistory() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var request=creditTopUp(s,"500000");
        var result=payCreditTopUp(request,s.parent,false);
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(400);
        assertThat(credits.findByTopupRequestIdOrderByIdAsc(request.getId())).isEmpty();
        assertThat(keys.findById(s.key.getId()).orElseThrow().getRemainingSessions()).isEqualTo(8);
        paymentIntents.saveAndFlush(TuitionPaymentIntent.builder().sourceType(TuitionPaymentSourceType.MOOVPASS_TOPUP)
                .sourceRefId(request.getId()).partnerId(s.root.getId()).provider(TuitionPaymentProvider.PAYOS)
                .amount(request.getTotalAmount()).currencyCode("VND").status(TuitionPaymentIntentStatus.CANCELLED)
                .expiresAt(LocalDateTime.now().plusMinutes(15)).build());
        var blocked=payCreditTopUp(request,s.parent,false);
        assertThat(blocked.getResponse().getStatus()).as(body(blocked)).isEqualTo(400);
        assertThat(body(blocked)).contains("TOPUP_EXTERNAL_PAYMENT_HISTORY");
        assertThat(topUpRequests.findById(request.getId()).orElseThrow().getStatus()).isEqualTo(MoovPassTopUpRequestStatus.APPROVED);
    }
    @Test void simultaneousCreditTopUpCallsIssueOnlyOneLotAndOneReceipt() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var request=creditTopUp(s,"100000");
        try(var executor=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var start=new java.util.concurrent.CountDownLatch(1);
            var calls=java.util.stream.IntStream.range(0,2).mapToObj(i -> executor.submit(() -> {
                if (!start.await(10,java.util.concurrent.TimeUnit.SECONDS)) throw new AssertionError("start timeout");
                return payCreditTopUp(request,s.parent,false);
            })).toList();start.countDown();
            Integer invoiceId=null;
            for (var call:calls) {
                var result=call.get(30,java.util.concurrent.TimeUnit.SECONDS);
                assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
                int id=JSON.readTree(body(result)).get("invoiceId").asInt();
                if (invoiceId==null) invoiceId=id;else assertThat(id).isEqualTo(invoiceId);
            }
        }
        assertThat(keys.findById(s.key.getId()).orElseThrow().getRemainingSessions()).isEqualTo(13);
        assertThat(credits.findByTopupRequestIdOrderByIdAsc(request.getId())).hasSize(1);
    }
    @Test void creditTopUpAndExternalIntentCannotBothCommit() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var request=creditTopUp(s,"100000");
        try(var executor=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var start=new java.util.concurrent.CountDownLatch(1);
            var credit=executor.submit(() -> {start.await();return payCreditTopUp(request,s.parent,false);});
            var external=executor.submit(() -> {
                start.await();
                try {
                    transactionTemplate.execute(status -> paymentIntents.saveAndFlush(TuitionPaymentIntent.builder()
                            .sourceType(TuitionPaymentSourceType.MOOVPASS_TOPUP).sourceRefId(request.getId()).partnerId(s.root.getId())
                            .provider(TuitionPaymentProvider.PAYOS).amount(request.getTotalAmount()).currencyCode("VND")
                            .expiresAt(LocalDateTime.now().plusMinutes(15)).build()));
                    return true;
                } catch(org.springframework.dao.DataAccessException conflict) {return false;}
            });start.countDown();
            var result=credit.get(30,java.util.concurrent.TimeUnit.SECONDS);boolean inserted=external.get(30,java.util.concurrent.TimeUnit.SECONDS);
            assertThat(result.getResponse().getStatus()).isIn(200,400);
            assertThat(result.getResponse().getStatus()==200).isEqualTo(!inserted);
            assertThat(credits.findByTopupRequestIdOrderByIdAsc(request.getId())).hasSize(inserted?0:1);
            assertThat(keys.findById(s.key.getId()).orElseThrow().getRemainingSessions()).isEqualTo(inserted?8:13);
        }
    }
    @Test void failedCreditTopUpLotWriteRollsBackEveryFinancialAndCardChange() throws Exception {
        Setup s=new Setup("50000");assertThat(s.execute(s.quote(),s.owner).getResponse().getStatus()).isEqualTo(200);
        var request=creditTopUp(s,"100000");String name="fail_credit_topup_"+java.util.UUID.randomUUID().toString().replace("-","");
        jdbc.execute("CREATE FUNCTION "+name+"() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN "
                +"IF NEW.ref_type='TOPUP_TUITION_CREDIT' AND NEW.ref_id="+request.getId()+" THEN "
                +"RAISE EXCEPTION 'Injected credit topup lot failure'; END IF; RETURN NEW; END $$");
        try {
            jdbc.execute("CREATE TRIGGER "+name+" BEFORE INSERT ON session_ledger FOR EACH ROW EXECUTE FUNCTION "+name+"()");
            var result=payCreditTopUp(request,s.parent,false);
            assertThat(result.getResponse().getStatus()).as(body(result)).isGreaterThanOrEqualTo(400);
            assertThat(credits.findByTopupRequestIdOrderByIdAsc(request.getId())).isEmpty();
            assertThat(invoices.findByTuitionCreditTopupId(request.getId())).isEmpty();
            assertThat(topUpRequests.findById(request.getId()).orElseThrow().getStatus()).isEqualTo(MoovPassTopUpRequestStatus.APPROVED);
            assertThat(keys.findById(s.key.getId()).orElseThrow().getRemainingSessions()).isEqualTo(8);
            assertThat(sessions.lotRows(s.child.getId(),s.to.getId()).stream()
                    .filter(e -> "TOPUP_TUITION_CREDIT".equals(e.getRefType()) && request.getId().equals(e.getRefId()))).isEmpty();
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS "+name+" ON session_ledger");jdbc.execute("DROP FUNCTION "+name+"()");
        }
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
        var available=mockMvc.perform(get(path+"/options").header("Authorization",bearer(s.parent))).andReturn();
        assertThat(available.getResponse().getStatus()).as(body(available)).isEqualTo(200);
        assertThat(JSON.readTree(body(available))).anySatisfy(row -> assertThat(row.get("id").asInt()).isEqualTo(s.to.getId()));

        var deniedOptions=mockMvc.perform(get(path+"/options").header("Authorization",bearer(parentOf(s.root)))).andReturn();
        assertThat(deniedOptions.getResponse().getStatus()).as(body(deniedOptions)).isEqualTo(403);
        var classDetail=mockMvc.perform(get("/api/partner/classes/"+s.from.getId())
                .header("Authorization",bearer(s.owner))).andReturn();
        assertThat(classDetail.getResponse().getStatus()).as(body(classDetail)).isEqualTo(200);
        assertThat(JSON.readTree(body(classDetail)).get("cancellationStartedAt").isNull()).isFalse();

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
        assertThat(decision.get("className").asText()).isEqualTo(s.from.getClassName());
        assertThat(decision.get("destinationClassName").asText()).isEqualTo(s.to.getClassName());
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
