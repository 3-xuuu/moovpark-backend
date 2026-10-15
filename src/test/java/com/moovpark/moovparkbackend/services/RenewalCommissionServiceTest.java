package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PayrollItem;
import com.moovpark.moovparkbackend.models.PayrollPeriod;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: chỉ TÁI TỤC mới sinh hoa hồng, tiền vào đúng giáo viên lớp cũ, và
 * không trả trùng khi kỳ lương được tạo lại.
 */
class RenewalCommissionServiceTest {

    private static final Integer ROOT_ID = 10;
    private static final Integer TEACHER_ID = 77;
    private static final Integer OLD_CLASS_ID = 501;

    private PartnerRepository partnerRepository;
    private TuitionChargeRepository tuitionChargeRepository;
    private InvoiceRepository invoiceRepository;
    private MoovPassTopUpRequestRepository topUpRequestRepository;
    private MoovPassKeyRepository moovPassKeyRepository;
    private ClassRepository classRepository;
    private TeacherRepository teacherRepository;
    private PayrollItemRepository payrollItemRepository;

    private RenewalCommissionService service;
    private PayrollPeriod period;

    @BeforeEach
    void setUp() {
        partnerRepository = mock(PartnerRepository.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        topUpRequestRepository = mock(MoovPassTopUpRequestRepository.class);
        moovPassKeyRepository = mock(MoovPassKeyRepository.class);
        classRepository = mock(ClassRepository.class);
        teacherRepository = mock(TeacherRepository.class);
        payrollItemRepository = mock(PayrollItemRepository.class);

        service = new RenewalCommissionService(partnerRepository, tuitionChargeRepository, invoiceRepository,
                topUpRequestRepository, moovPassKeyRepository, classRepository,
                teacherRepository, payrollItemRepository);

        period = PayrollPeriod.builder()
                .id(900).partnerId(ROOT_ID).period(LocalDate.of(2026, 9, 1)).currency("VND")
                .build();

        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root(new BigDecimal("10.00"))));
        when(partnerRepository.findByParentId(ROOT_ID)).thenReturn(List.of());
        when(classRepository.findById(OLD_CLASS_ID)).thenReturn(Optional.of(oldClass()));
        when(teacherRepository.findByIdAndRootTenantId(TEACHER_ID, ROOT_ID))
                .thenReturn(Optional.of(new Teacher()));
        // Mặc định: không có khoản thu nào — từng test tự nạp nguồn của mình.
        when(tuitionChargeRepository.findByPartnerIdInAndStatusAndPaidAtBetween(anyList(), any(), any(), any()))
                .thenReturn(List.of());
        when(topUpRequestRepository.findByPartnerIdInAndStatusAndPaidAtBetween(anyList(), any(), any(), any()))
                .thenReturn(List.of());
        when(invoiceRepository.findConfirmedRegistrationInvoicesInRange(anyList(), any(), any(), any()))
                .thenReturn(List.of());
    }

    @Test
    void tuitionRenewal_paysTeacherOfThePreviousClass() {
        TuitionCharge current = charge(1, LocalDateTime.of(2026, 9, 12, 9, 0), new BigDecimal("2000000"));
        givenPaidCharges(current);
        givenPreviousEnrolment(current);

        int created = service.accrueFor(period, List.of(ROOT_ID));

        assertThat(created).isEqualTo(1);
        PayrollItem saved = capturedItem();
        assertThat(saved.getSubjectType()).isEqualTo(PayrollSubjectType.TEACHER);
        assertThat(saved.getStaffId()).isEqualTo(TEACHER_ID);
        assertThat(saved.getItemType()).isEqualTo(PayrollItemType.COMMISSION);
        // 10% của 2.000.000 — VND không có phần lẻ nên không được ra 200000.00
        assertThat(saved.getAmount()).isEqualByComparingTo("200000");
        assertThat(saved.getAmount().scale()).isZero();
        assertThat(saved.getRulePercent()).isEqualByComparingTo("10.00");
        assertThat(saved.getBaseAmount()).isEqualByComparingTo("2000000");
        assertThat(saved.getSourceType()).isEqualTo(RenewalCommissionService.SOURCE_TUITION);
        assertThat(saved.getSourceRefId()).isEqualTo(1L);
        // Nhãn để trống: phiếu lương tự dịch "Hoa hồng" theo ngôn ngữ người xem.
        assertThat(saved.getLabel()).isNull();
    }

    @Test
    void firstEverPayment_isEnrolmentNotRenewal_soNoCommission() {
        TuitionCharge first = charge(2, LocalDateTime.of(2026, 9, 3, 9, 0), new BigDecimal("2000000"));
        givenPaidCharges(first);
        when(tuitionChargeRepository
                .findFirstByStudentIdAndPartnerIdInAndStatusAndPaidAtBeforeOrderByPaidAtDesc(
                        any(), anyList(), any(), any()))
                .thenReturn(Optional.empty());

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    @Test
    void regeneratingThePeriod_doesNotPayTwice() {
        TuitionCharge current = charge(3, LocalDateTime.of(2026, 9, 12, 9, 0), new BigDecimal("2000000"));
        givenPaidCharges(current);
        givenPreviousEnrolment(current);
        when(payrollItemRepository.existsByItemTypeAndSourceTypeAndSourceRefId(
                PayrollItemType.COMMISSION, RenewalCommissionService.SOURCE_TUITION, 3L))
                .thenReturn(true);

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    @Test
    void percentZero_meansTheCentreNeverOptedIn_soNothingIsRead() {
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root(BigDecimal.ZERO)));

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        // Không đọc dữ liệu tiền khi tính năng tắt.
        verifyNoInteractions(tuitionChargeRepository, invoiceRepository, topUpRequestRepository);
    }

    @Test
    void currencyDifferentFromThePeriod_isSkippedRatherThanConverted() {
        TuitionCharge current = charge(4, LocalDateTime.of(2026, 9, 12, 9, 0), new BigDecimal("120.50"));
        current.setCurrencyCode("SGD");
        givenPaidCharges(current);
        givenPreviousEnrolment(current);

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    @Test
    void moovPassTopUp_isRenewalOnItsOwn() {
        MoovPassTopUpRequest topUp = new MoovPassTopUpRequest();
        topUp.setId(55);
        topUp.setMoovPassKeyId(8);
        topUp.setStatus(MoovPassTopUpRequestStatus.PAID);
        topUp.setPaidAt(LocalDateTime.of(2026, 9, 20, 10, 0));
        topUp.setTotalAmount(new BigDecimal("500000"));
        topUp.setCurrencyCode("VND");
        when(topUpRequestRepository.findByPartnerIdInAndStatusAndPaidAtBetween(
                anyList(), eq(MoovPassTopUpRequestStatus.PAID), any(), any()))
                .thenReturn(List.of(topUp));

        MoovPassKey key = new MoovPassKey();
        key.setClassId(OLD_CLASS_ID);
        when(moovPassKeyRepository.findById(8)).thenReturn(Optional.of(key));

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isEqualTo(1);
        PayrollItem saved = capturedItem();
        assertThat(saved.getSourceType()).isEqualTo(RenewalCommissionService.SOURCE_MOOVPASS_TOPUP);
        assertThat(saved.getAmount()).isEqualByComparingTo("50000");
    }

    @Test
    void manuallyConfirmedRenewal_withoutAChargeIsPaidFromTheInvoice() {
        Invoice current = invoice(31, 801, LocalDateTime.of(2026, 9, 15, 9, 0), new BigDecimal("3000000"));
        givenInvoices(current);
        givenPreviousInvoice(current, OLD_CLASS_ID);

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isEqualTo(1);
        PayrollItem saved = capturedItem();
        assertThat(saved.getStaffId()).isEqualTo(TEACHER_ID);
        assertThat(saved.getSourceType()).isEqualTo(RenewalCommissionService.SOURCE_REGISTRATION_INVOICE);
        assertThat(saved.getSourceRefId()).isEqualTo(31L);
        assertThat(saved.getBaseAmount()).isEqualByComparingTo("3000000");
        assertThat(saved.getAmount()).isEqualByComparingTo("300000");
    }

    @Test
    void invoiceSettledByAChargeIsNotPaidTwice() {
        Invoice current = invoice(32, 802, LocalDateTime.of(2026, 9, 15, 9, 0), new BigDecimal("3000000"));
        givenInvoices(current);
        givenPreviousInvoice(current, OLD_CLASS_ID);
        TuitionCharge settling = charge(7, LocalDateTime.of(2026, 9, 15, 9, 0), new BigDecimal("3000000"));
        settling.setInvoiceId(32);
        when(tuitionChargeRepository.findByInvoiceIdIn(any())).thenReturn(List.of(settling));

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    @Test
    void firstEverInvoice_isEnrolmentNotRenewal() {
        Invoice first = invoice(33, 803, LocalDateTime.of(2026, 9, 15, 9, 0), new BigDecimal("3000000"));
        givenInvoices(first);
        when(invoiceRepository.findPreviousConfirmedRegistrationInvoices(
                eq(300), anyList(), eq(InvoiceStatus.CONFIRMED), eq(first.getConfirmedAt()), any()))
                .thenReturn(List.of());

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    @Test
    void regeneratingThePeriod_doesNotPayAnInvoiceTwice() {
        Invoice current = invoice(34, 804, LocalDateTime.of(2026, 9, 15, 9, 0), new BigDecimal("3000000"));
        givenInvoices(current);
        givenPreviousInvoice(current, OLD_CLASS_ID);
        when(payrollItemRepository.existsByItemTypeAndSourceTypeAndSourceRefId(
                PayrollItemType.COMMISSION, RenewalCommissionService.SOURCE_REGISTRATION_INVOICE, 34L))
                .thenReturn(true);

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    @Test
    void teacherFromAnotherTenant_neverGetsPaidFromThisPayroll() {
        TuitionCharge current = charge(6, LocalDateTime.of(2026, 9, 12, 9, 0), new BigDecimal("2000000"));
        givenPaidCharges(current);
        givenPreviousEnrolment(current);
        when(teacherRepository.findByIdAndRootTenantId(TEACHER_ID, ROOT_ID)).thenReturn(Optional.empty());

        assertThat(service.accrueFor(period, List.of(ROOT_ID))).isZero();
        verify(payrollItemRepository, never()).save(any());
    }

    // ── helpers ──

    private Partner root(BigDecimal percent) {
        Partner p = new Partner();
        p.setId(ROOT_ID);
        p.setRenewalCommissionPercent(percent);
        return p;
    }

    private ClassEntity oldClass() {
        ClassEntity c = new ClassEntity();
        c.setTeacherId(TEACHER_ID);
        return c;
    }

    private TuitionCharge charge(Integer id, LocalDateTime paidAt, BigDecimal total) {
        TuitionCharge c = new TuitionCharge();
        c.setId(id);
        c.setStudentId(300);
        c.setPartnerId(ROOT_ID);
        c.setStatus(TuitionChargeStatus.PAID);
        c.setPaidAt(paidAt);
        c.setTotalAmount(total);
        c.setCurrencyCode("VND");
        return c;
    }

    private void givenPaidCharges(TuitionCharge... charges) {
        when(tuitionChargeRepository.findByPartnerIdInAndStatusAndPaidAtBetween(
                anyList(), eq(TuitionChargeStatus.PAID), any(), any()))
                .thenReturn(List.of(charges));
    }

    /** Lần đóng tiền trước đó, ở lớp cũ — thứ biến khoản thu này thành "tái tục". */
    private void givenPreviousEnrolment(TuitionCharge current) {
        TuitionCharge previous = charge(999, current.getPaidAt().minusMonths(3), new BigDecimal("1800000"));
        previous.setClassId(OLD_CLASS_ID);
        when(tuitionChargeRepository
                .findFirstByStudentIdAndPartnerIdInAndStatusAndPaidAtBeforeOrderByPaidAtDesc(
                        eq(300), anyList(), eq(TuitionChargeStatus.PAID), eq(current.getPaidAt())))
                .thenReturn(Optional.of(previous));
    }

    private Invoice invoice(Integer id, Integer registrationId, LocalDateTime confirmedAt, BigDecimal amount) {
        RegistrationRequest registration = new RegistrationRequest();
        registration.setId(registrationId);
        registration.setStudentId(300);
        registration.setClassId(601);
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setPartnerId(ROOT_ID);
        invoice.setStatus(InvoiceStatus.CONFIRMED);
        invoice.setAmount(amount);
        invoice.setConfirmedAt(confirmedAt);
        invoice.setRegistrationRequestId(registrationId);
        invoice.setRegistrationRequest(registration);
        return invoice;
    }

    private void givenInvoices(Invoice... invoices) {
        when(invoiceRepository.findConfirmedRegistrationInvoicesInRange(
                anyList(), eq(InvoiceStatus.CONFIRMED), any(), any()))
                .thenReturn(List.of(invoices));
    }

    /** Hoá đơn học phí trước đó, ở lớp cũ — thứ biến khoản thu này thành "tái tục". */
    private void givenPreviousInvoice(Invoice current, Integer oldClassId) {
        Invoice previous = invoice(998, 700, current.getConfirmedAt().minusMonths(3), new BigDecimal("1800000"));
        previous.getRegistrationRequest().setClassId(oldClassId);
        when(invoiceRepository.findPreviousConfirmedRegistrationInvoices(
                eq(300), anyList(), eq(InvoiceStatus.CONFIRMED), eq(current.getConfirmedAt()), any()))
                .thenReturn(List.of(previous));
    }

    private PayrollItem capturedItem() {
        ArgumentCaptor<PayrollItem> captor = ArgumentCaptor.forClass(PayrollItem.class);
        verify(payrollItemRepository).save(captor.capture());
        return captor.getValue();
    }
}
