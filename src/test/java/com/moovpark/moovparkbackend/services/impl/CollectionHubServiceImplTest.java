package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.GuestOrderRepository;
import com.moovpark.moovparkbackend.repositories.ManualPaymentProofRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** COLLECTION_HUB_PLAN đợt C — khoản phải thu (overdue dẫn xuất, tổng theo scope) + giao dịch (chuẩn hoá status). */
class CollectionHubServiceImplTest {

    private static final int P = 10;

    private TuitionChargeRepository chargeRepository;
    private TuitionPaymentIntentRepository intentRepository;
    private ManualPaymentProofRepository proofRepository;
    private StudentRepository studentRepository;
    private ParentRepository parentRepository;
    private PartnerRepository partnerRepository;
    private CollectionHubServiceImpl service;

    @BeforeEach
    void setUp() {
        chargeRepository = mock(TuitionChargeRepository.class);
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        proofRepository = mock(ManualPaymentProofRepository.class);
        studentRepository = mock(StudentRepository.class);
        parentRepository = mock(ParentRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        service = new CollectionHubServiceImpl(chargeRepository, intentRepository, proofRepository,
                mock(RegistrationRequestRepository.class), mock(GuestOrderRepository.class),
                mock(MoovPassTopUpRequestRepository.class), mock(MoovPassKeyRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.PointTopupRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.PointWalletRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.TeacherRepository.class),
                studentRepository, parentRepository, partnerRepository);
        when(partnerRepository.findById(P)).thenReturn(Optional.of(
                Partner.builder().id(P).type(PartnerType.CENTER).country("VN").name("Center").build()));
    }

    private TuitionCharge charge(int id, TuitionChargeStatus st, LocalDate due, long amount) {
        return TuitionCharge.builder().id(id).partnerId(P).studentId(100 + id).parentId(200)
                .classNameSnapshot("Lop " + id).status(st).dueDate(due)
                .totalAmount(BigDecimal.valueOf(amount)).currencyCode("VND").build();
    }

    @Test
    void receivables_summaryFromScope_overdueDerived_filterAndSearch() {
        var today = LocalDate.now();
        var c1 = charge(1, TuitionChargeStatus.DUE, today.plusDays(3), 1_000_000);   // DUE
        var c2 = charge(2, TuitionChargeStatus.DUE, today.minusDays(1), 2_000_000);  // OVERDUE
        var c3 = charge(3, TuitionChargeStatus.PAID, today.minusDays(9), 3_000_000); // PAID
        when(chargeRepository.findByPartnerIdInOrderByCreatedAtDesc(List.of(P))).thenReturn(List.of(c1, c2, c3));
        when(studentRepository.findAllById(any())).thenReturn(List.of(
                Student.builder().id(101).fullName("Be Mot").build(),
                Student.builder().id(102).fullName("Be Hai").build(),
                Student.builder().id(103).fullName("Be Ba").build()));
        when(proofRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                eq(TuitionPaymentSourceType.TUITION_CHARGE), any(), eq(ManualPaymentProofStatus.PENDING)))
                .thenReturn(List.of(ManualPaymentProof.builder().sourceRefId(2).build()));
        when(intentRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                eq(TuitionPaymentSourceType.TUITION_CHARGE), any(), eq(TuitionPaymentIntentStatus.PENDING)))
                .thenReturn(List.of(TuitionPaymentIntent.builder().sourceRefId(1)
                        .expiresAt(LocalDateTime.now().plusMinutes(10)).build()));

        var all = service.listReceivables(List.of(P), null, null, 0, 20);
        assertThat(all.totalElements()).isEqualTo(3);
        var s = all.summary();
        assertThat(s.dueCount()).isEqualTo(1);
        assertThat(s.dueTotal()).isEqualByComparingTo("1000000");
        assertThat(s.overdueCount()).isEqualTo(1);
        assertThat(s.overdueTotal()).isEqualByComparingTo("2000000");
        assertThat(s.paidCount()).isEqualTo(1);
        assertThat(s.aging1To30()).isEqualByComparingTo("2000000");
        assertThat(s.currencyCode()).isEqualTo("VND");

        var overdue = service.listReceivables(List.of(P), "OVERDUE", null, 0, 20);
        assertThat(overdue.items()).extracting("id").containsExactly(2);
        assertThat(overdue.items().get(0).overdue()).isTrue();
        assertThat(overdue.items().get(0).agingDays()).isEqualTo(1);
        assertThat(overdue.items().get(0).agingBucket()).isEqualTo("1-30");
        assertThat(overdue.items().get(0).pendingProof()).isTrue();
        // Tổng KHÔNG đổi theo filter.
        assertThat(overdue.summary().dueCount()).isEqualTo(1);

        var due = service.listReceivables(List.of(P), "DUE", null, 0, 20);
        assertThat(due.items()).extracting("id").containsExactly(1, 2);
        assertThat(due.items().get(0).pendingIntent()).isTrue();

        assertThat(service.listReceivables(List.of(P), null, "be ba", 0, 20).items()).extracting("id").containsExactly(3);
        assertThat(service.listReceivables(List.of(P), null, "HP2", 0, 20).items()).extracting("id").containsExactly(2);
    }

    @Test
    void transactions_normalizesStatusAcrossOnlineAndManual() {
        var now = LocalDateTime.now();
        var expired = TuitionPaymentIntent.builder().id(1L).partnerId(P)
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE).sourceRefId(7)
                .provider(TuitionPaymentProvider.PAYOS).status(TuitionPaymentIntentStatus.PENDING)
                .amount(BigDecimal.valueOf(500_000)).currencyCode("VND")
                .expiresAt(now.minusMinutes(1)).createdAt(now.minusHours(2)).build();
        var paid = TuitionPaymentIntent.builder().id(2L).partnerId(P)
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE).sourceRefId(7)
                .provider(TuitionPaymentProvider.VNPAY).status(TuitionPaymentIntentStatus.PAID)
                .amount(BigDecimal.valueOf(500_000)).currencyCode("VND")
                .paidTransactionId("VNP123").createdAt(now.minusHours(1)).paidAt(now).build();
        when(intentRepository.findByPartnerIdInOrderByCreatedAtDesc(List.of(P))).thenReturn(List.of(paid, expired));
        var rejected = ManualPaymentProof.builder().id(9).partnerId(P).parentId(200)
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE).sourceRefId(7)
                .status(ManualPaymentProofStatus.REJECTED).amount(BigDecimal.valueOf(500_000)).currencyCode("VND")
                .sender(PaymentSenderInfo.of("BA NOI", null, null, null, "FT777"))
                .submittedAt(now.minusMinutes(30)).build();
        when(proofRepository.findByPartnerIdInOrderBySubmittedAtDesc(List.of(P))).thenReturn(List.of(rejected));
        when(chargeRepository.findAllById(any())).thenReturn(List.of(
                charge(7, TuitionChargeStatus.DUE, null, 500_000)));
        when(studentRepository.findAllById(any())).thenReturn(List.of(Student.builder().id(107).fullName("Be Bay").build()));

        var page = service.listTransactions(List.of(P), null, null, null, 0, 20);
        assertThat(page.totalElements()).isEqualTo(3);
        // Sort createdAt desc: rejected proof (-30m), paid (-1h), expired (-2h).
        assertThat(page.items()).extracting("status").containsExactly("REJECTED", "SUCCEEDED", "EXPIRED");
        assertThat(page.items()).extracting("kind").containsExactly("MANUAL", "ONLINE", "ONLINE");
        assertThat(page.items().get(1).reference()).isEqualTo("VNP123");
        assertThat(page.items().get(0).reference()).isEqualTo("FT777");
        assertThat(page.items().get(0).studentName()).isEqualTo("Be Bay");
        assertThat(page.items().get(0).sourceLabel()).isEqualTo("Học phí — Lop 7");

        assertThat(service.listTransactions(List.of(P), "ONLINE", "EXPIRED", null, 0, 20).items())
                .extracting("id").containsExactly(1L);
        assertThat(service.listTransactions(List.of(P), null, null, "ft777", 0, 20).items())
                .extracting("kind").containsExactly("MANUAL");
    }
}
