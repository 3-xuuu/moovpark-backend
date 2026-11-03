package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.services.TuitionInstallmentCollectionService;
import com.moovpark.moovparkbackend.services.TuitionInstallmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@TestPropertySource(properties = "app.tuition-installments.enabled=true")
class TuitionInstallmentCollectionIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired TuitionChargeRepository charges;
    @Autowired TuitionChargeAllocationRepository allocations;
    @Autowired InvoiceRepository invoices;
    @Autowired TuitionInstallmentCollectionService collectionService;

    private record Fixture(Partner root, User owner, Student student, TuitionCharge charge) {}

    private Fixture fixture(boolean bank) {
        Partner root = rootCenter("Installment" + uid());
        if (bank) {
            root.setBankAccounts(List.of(new BankAccount("0123456789", "Test Bank", "MOOV PARK",
                    "https://qr.test", true, "970000", "bank-fixture")));
            root = partnerRepository.save(root);
        }
        User owner = userRepository.findById(root.getUserId()).orElseThrow();
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .partnerId(root.getId()).studentId(student.getId()).classId(clazz.getId())
                .status(RegistrationStatus.PAID).build());
        TuitionCharge charge = charges.save(TuitionCharge.builder().partnerId(root.getId())
                .registrationRequestId(registration.getId()).studentId(student.getId()).classId(clazz.getId())
                .baseAmount(new BigDecimal("100000")).totalAmount(new BigDecimal("100000"))
                .currencyCode("VND").status(TuitionChargeStatus.DUE).build());
        return new Fixture(root, owner, student, charge);
    }

    private MvcResult collect(Fixture f, User actor, String body) throws Exception {
        return mockMvc.perform(post("/api/partner/tuition-charges/" + f.charge().getId() + "/installment-collections")
                .header("Authorization", bearer(actor)).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return JSON.readTree(body(result));
    }

    @Test
    void twoCashCollectionsSettleTheDebtAndBalanceKeepsBothReceipts() throws Exception {
        Fixture f = fixture(false);
        MvcResult first = collect(f, f.owner(), """
                {"amount":30000,"paymentMethod":"CASH","idempotencyKey":"cash-1"}
                """);
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
        assertThat(json(first).get("totalAmount").decimalValue()).isEqualByComparingTo("100000");
        assertThat(json(first).get("paidAmount").decimalValue()).isEqualByComparingTo("30000");
        assertThat(json(first).get("outstandingAmount").decimalValue()).isEqualByComparingTo("70000");
        assertThat(json(first).get("status").asText()).isEqualTo("DUE");

        MvcResult balance = mockMvc.perform(get("/api/partner/registrations/" + f.charge().getRegistrationRequestId() + "/installment-balance")
                .header("Authorization", bearer(f.owner()))).andReturn();
        assertThat(balance.getResponse().getStatus()).as(body(balance)).isEqualTo(200);
        assertThat(json(balance).get("chargeId").asInt()).isEqualTo(f.charge().getId());
        assertThat(json(balance).get("totalAmount").decimalValue()).isEqualByComparingTo("100000");
        assertThat(json(balance).get("outstandingAmount").decimalValue()).isEqualByComparingTo("70000");

        MvcResult second = collect(f, f.owner(), """
                {"amount":70000,"paymentMethod":"CASH","idempotencyKey":"cash-2"}
                """);
        assertThat(second.getResponse().getStatus()).as(body(second)).isEqualTo(200);
        assertThat(json(second).get("outstandingAmount").decimalValue()).isEqualByComparingTo("0");
        assertThat(json(second).get("status").asText()).isEqualTo("PAID");
        assertThat(allocations.findByChargeIdOrderById(f.charge().getId())).hasSize(2);
        assertThat(invoices.findByRegistrationRequestId(f.charge().getRegistrationRequestId())).hasSize(2);
    }

    @Test
    void replayReturnsOriginalReceiptAndChangedRequestIsRejected() throws Exception {
        Fixture f = fixture(false);
        String firstBody = "{\"amount\":30000,\"paymentMethod\":\"CASH\",\"idempotencyKey\":\"retry-1\"}";
        MvcResult first = collect(f, f.owner(), firstBody);
        MvcResult retry = collect(f, f.owner(), firstBody);
        assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(json(retry).get("invoiceId").asInt()).isEqualTo(json(first).get("invoiceId").asInt());

        MvcResult changed = collect(f, f.owner(),
                "{\"amount\":40000,\"paymentMethod\":\"CASH\",\"idempotencyKey\":\"retry-1\"}");
        assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(400);
        assertThat(body(changed)).contains("TUITION_INSTALLMENT_REQUEST_CHANGED");
        assertThat(allocations.findByChargeIdOrderById(f.charge().getId())).hasSize(1);
        assertThat(invoices.findByRegistrationRequestId(f.charge().getRegistrationRequestId())).hasSize(1);
    }

    @Test
    void bankCollectionFreezesAccountAndReferenceCannotBeReused() throws Exception {
        Fixture f = fixture(true);
        String request = """
                {"amount":30000,"paymentMethod":"BANK_TRANSFER","bankAccountIndex":0,
                 "paymentReference":" BANK-001 ","idempotencyKey":"bank-1"}
                """;
        MvcResult first = collect(f, f.owner(), request);
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);
        Invoice invoice = invoices.findById(json(first).get("invoiceId").asInt()).orElseThrow();
        assertThat(invoice.getPaymentReference()).isEqualTo("BANK-001");
        assertThat(invoice.getBankInfoSnapshot().bankAccountNumber()).isEqualTo("0123456789");
        assertThat(invoice.getCustodianNodeId()).isEqualTo(f.root().getId());

        MvcResult reused = collect(f, f.owner(), """
                {"amount":10000,"paymentMethod":"BANK_TRANSFER","bankAccountIndex":0,
                 "paymentReference":"BANK-001","idempotencyKey":"bank-2"}
                """);
        assertThat(reused.getResponse().getStatus()).as(body(reused)).isEqualTo(400);
        assertThat(body(reused)).contains("TUITION_PAYMENT_REFERENCE_USED");
        assertThat(allocations.findByChargeIdOrderById(f.charge().getId())).hasSize(1);
    }

    @Test
    void parentAndAnotherTenantCannotReadOrCollectTheDebt() throws Exception {
        Fixture f = fixture(false);
        User parent = parentOf(f.root());
        User otherOwner = userRepository.findById(rootCenter("Other" + uid()).getUserId()).orElseThrow();
        String path = "/api/partner/tuition-charges/" + f.charge().getId();
        String registrationPath = "/api/partner/registrations/"
                + f.charge().getRegistrationRequestId() + "/installment-balance";

        assertThat(mockMvc.perform(get(path + "/installment-balance").header("Authorization", bearer(parent)))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(get(registrationPath).header("Authorization", bearer(parent)))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(get(registrationPath).header("Authorization", bearer(otherOwner)))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        MvcResult crossTenant = collect(f, otherOwner,
                "{\"amount\":30000,\"paymentMethod\":\"CASH\",\"idempotencyKey\":\"scope-1\"}");
        assertThat(crossTenant.getResponse().getStatus()).as(body(crossTenant)).isEqualTo(403);
        assertThat(allocations.findByChargeIdOrderById(f.charge().getId())).isEmpty();
    }

    @Test
    void registrationBalanceRejectsRegistrationWithoutCharge() throws Exception {
        Fixture f = fixture(false);
        MvcResult missing = mockMvc.perform(get("/api/partner/registrations/"
                        + (f.charge().getRegistrationRequestId() + 1_000_000) + "/installment-balance")
                .header("Authorization", bearer(f.owner()))).andReturn();
        assertThat(missing.getResponse().getStatus()).as(body(missing)).isEqualTo(400);
        assertThat(body(missing)).contains("TUITION_INSTALLMENT_CHARGE_NOT_FOUND");
    }

    @Test
    void missingBankEvidenceAndOverpaymentCreateNoReceipt() throws Exception {
        Fixture f = fixture(true);
        MvcResult missingReference = collect(f, f.owner(), """
                {"amount":30000,"paymentMethod":"BANK_TRANSFER","bankAccountIndex":0,
                 "idempotencyKey":"invalid-bank"}
                """);
        assertThat(missingReference.getResponse().getStatus()).as(body(missingReference)).isEqualTo(400);
        assertThat(body(missingReference)).contains("TUITION_BANK_EVIDENCE_REQUIRED");

        MvcResult overpayment = collect(f, f.owner(),
                "{\"amount\":100001,\"paymentMethod\":\"CASH\",\"idempotencyKey\":\"overpay\"}");
        assertThat(overpayment.getResponse().getStatus()).as(body(overpayment)).isEqualTo(400);
        assertThat(body(overpayment)).contains("TUITION_INSTALLMENT_AMOUNT_INVALID");
        assertThat(allocations.findByChargeIdOrderById(f.charge().getId())).isEmpty();
        assertThat(invoices.findByRegistrationRequestId(f.charge().getRegistrationRequestId())).isEmpty();
    }

    @Test
    void concurrentCollectionsCannotExceedOutstandingDebt() throws Exception {
        Fixture f = fixture(false);
        MvcResult first = collect(f, f.owner(),
                "{\"amount\":30000,\"paymentMethod\":\"CASH\",\"idempotencyKey\":\"race-base\"}");
        assertThat(first.getResponse().getStatus()).as(body(first)).isEqualTo(200);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var futures = List.of("race-a", "race-b").stream().map(key -> pool.submit(() -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                try {
                    return collectionService.collect(f.charge().getId(),
                            new TuitionInstallmentCollectionService.Request(new BigDecimal("70000"),
                                    com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod.CASH,
                                    null, null, key), f.owner());
                } catch (RuntimeException failure) {
                    return failure;
                }
            })).toList();
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Object> outcomes = futures.stream().map(future -> {
                try {
                    return future.get(20, TimeUnit.SECONDS);
                } catch (Exception failure) {
                    throw new AssertionError(failure);
                }
            }).toList();
            assertThat(outcomes).filteredOn(TuitionInstallmentService.Result.class::isInstance).hasSize(1);
            assertThat(outcomes).filteredOn(RuntimeException.class::isInstance).singleElement()
                    .satisfies(failure -> assertThat(((BusinessException) failure).getErrorCode())
                            .isEqualTo("TUITION_INSTALLMENT_CHARGE_NOT_DUE"));
        }

        TuitionCharge paid = charges.findById(f.charge().getId()).orElseThrow();
        assertThat(paid.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(allocations.allocatedAmount(paid.getId())).isEqualByComparingTo("100000");
        assertThat(allocations.findByChargeIdOrderById(paid.getId())).hasSize(2);
        assertThat(invoices.findByRegistrationRequestId(paid.getRegistrationRequestId())).hasSize(2);
    }
}
