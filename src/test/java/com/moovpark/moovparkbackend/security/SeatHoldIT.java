package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.SeatHoldExpiryJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L1 (migration V48): đơn đã duyệt giữ chỗ có hạn, quá hạn mà chưa trả tiền thì nhả chỗ.
 * Chạy trên Postgres thật nên CHECK status mới và index của V48 được kiểm bằng migration thật.
 */
class SeatHoldIT extends RoleAuditTestSupport {

    @Autowired RegistrationService registrationService;
    @Autowired SeatHoldExpiryJob expiryJob;
    @Autowired TuitionChargeRepository chargeRepository;
    @Autowired TuitionPaymentIntentRepository intentRepository;
    @Autowired LeadRepository leadRepository;

    private Parent parentRowOf(User parentUser) {
        return parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
    }

    private RegistrationRequest registration(Partner root, ClassEntity clazz, RegistrationStatus status) {
        Parent parent = parentRowOf(parentOf(root));
        Student student = studentOf(root, parent.getId());
        return registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).parentId(parent.getId())
                .partnerId(root.getId()).status(status).build());
    }

    private RegistrationRequest heldUntil(RegistrationRequest reg, LocalDateTime until) {
        reg.setHoldExpiresAt(until);
        return registrationRequestRepository.save(reg);
    }

    private RegistrationStatus statusOf(RegistrationRequest reg) {
        return registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus();
    }

    private int approve(RegistrationRequest reg, User caller) throws Exception {
        return mockMvc.perform(patch("/api/partner/registrations/" + reg.getId() + "/approve")
                .header("Authorization", bearer(caller))).andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("L1: duyệt đơn đặt hạn giữ chỗ (mặc định 72 giờ)")
    void approveStartsTheSeatHold() throws Exception {
        Partner root = rootCenter("L1hold");
        var reg = registration(root, classOf(root), RegistrationStatus.PENDING);

        assertThat(approve(reg, staffOf(root, StaffRole.RECEPTION))).isEqualTo(200);

        var saved = registrationRequestRepository.findById(reg.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(RegistrationStatus.PAID);
        assertThat(saved.getHoldExpiresAt()).isBetween(
                LocalDateTime.now().plusHours(71), LocalDateTime.now().plusHours(73));
    }

    @Test
    @DisplayName("L1: quá hạn giữ chỗ → đơn EXPIRED, phiếu thu + link bị huỷ, chỗ được nhả cho đơn khác")
    void overdueHoldReleasesTheSeat() throws Exception {
        Partner root = rootCenter("L1expire");
        ClassEntity clazz = classOf(root);
        clazz.setCapacity(1);
        classRepository.save(clazz);
        var held = heldUntil(registration(root, clazz, RegistrationStatus.PAID), LocalDateTime.now().minusMinutes(5));
        var charge = chargeRepository.save(TuitionCharge.builder()
                .partnerId(root.getId()).registrationRequestId(held.getId()).studentId(held.getStudentId())
                .classId(clazz.getId()).baseAmount(new BigDecimal("1000000")).totalAmount(new BigDecimal("1000000"))
                .currencyCode("VND").status(TuitionChargeStatus.DUE).build());
        var waiting = registration(root, clazz, RegistrationStatus.PENDING);
        User reception = staffOf(root, StaffRole.RECEPTION);

        // Lớp 1 chỗ đang bị đơn kia giữ → đơn sau không duyệt được.
        assertThat(approve(waiting, reception)).isEqualTo(400);

        assertThat(registrationService.expireAwaitingPayment(held.getId())).isTrue();

        assertThat(statusOf(held)).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(chargeRepository.findById(charge.getId()).orElseThrow().getStatus())
                .isEqualTo(TuitionChargeStatus.CANCELLED);
        assertThat(approve(waiting, reception)).isEqualTo(200);
    }

    @Test
    @DisplayName("L1: đơn hết hạn không chặn đăng ký lại cùng lớp")
    void expiredOrderDoesNotBlockRegisteringAgain() {
        Partner root = rootCenter("L1again");
        ClassEntity clazz = classOf(root);
        var held = heldUntil(registration(root, clazz, RegistrationStatus.PAID), LocalDateTime.now().minusMinutes(5));

        registrationService.expireAwaitingPayment(held.getId());

        var again = registrationService.registerClass(held.getStudentId(), clazz.getId(), held.getParentId());
        assertThat(again.getStatus()).isEqualTo(RegistrationStatus.PENDING);
    }

    @Test
    @DisplayName("L1: chưa quá hạn, đã vào lớp, hoặc đã huỷ → không nhả")
    void onlyOverdueAwaitingOrdersAreReleased() {
        Partner root = rootCenter("L1guard");
        ClassEntity clazz = classOf(root);
        var future = heldUntil(registration(root, clazz, RegistrationStatus.PAID), LocalDateTime.now().plusHours(2));
        var noDeadline = heldUntil(registration(root, clazz, RegistrationStatus.PAID), null);
        var enrolled = heldUntil(registration(root, clazz, RegistrationStatus.CONFIRMED), LocalDateTime.now().minusDays(1));

        assertThat(registrationService.expireAwaitingPayment(future.getId())).isFalse();
        assertThat(registrationService.expireAwaitingPayment(noDeadline.getId())).isFalse();
        assertThat(registrationService.expireAwaitingPayment(enrolled.getId())).isFalse();
        assertThat(statusOf(future)).isEqualTo(RegistrationStatus.PAID);
        assertThat(statusOf(enrolled)).isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    @DisplayName("L1: phụ huynh vừa mở link thanh toán (trong 1 giờ) → chưa nhả chỗ")
    void recentPaymentLinkDelaysTheRelease() {
        Partner root = rootCenter("L1grace");
        var held = heldUntil(registration(root, classOf(root), RegistrationStatus.PAID), LocalDateTime.now().minusMinutes(1));
        intentRepository.save(TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.REGISTRATION).sourceRefId(held.getId()).partnerId(root.getId())
                .provider(TuitionPaymentProvider.PAYOS).amount(new BigDecimal("1000000"))
                .currencyCode("VND").status(TuitionPaymentIntentStatus.PENDING).build());

        assertThat(registrationService.expireAwaitingPayment(held.getId())).isFalse();
        assertThat(statusOf(held)).isEqualTo(RegistrationStatus.PAID);
    }

    @Test
    @DisplayName("L1: lead đã chốt quay về CONSULTED khi đơn của nó hết hạn")
    void leadGoesBackToConsulted() {
        Partner root = rootCenter("L1lead");
        var held = heldUntil(registration(root, classOf(root), RegistrationStatus.PAID), LocalDateTime.now().minusMinutes(5));
        Lead lead = leadRepository.save(Lead.builder().partnerId(root.getId()).sourcePartnerId(root.getId())
                .assignedPartnerId(root.getId()).parentName("Parent").stage(LeadStage.WON).build());
        held.setLeadId(lead.getId());
        registrationRequestRepository.save(held);

        registrationService.expireAwaitingPayment(held.getId());

        assertThat(leadRepository.findById(lead.getId()).orElseThrow().getStage()).isEqualTo(LeadStage.CONSULTED);
    }

    @Test
    @DisplayName("L1: job hằng giờ nhả mọi đơn quá hạn trong một lượt; đơn còn hạn giữ nguyên")
    void theJobReleasesAllOverdueOrders() {
        Partner root = rootCenter("L1job");
        ClassEntity clazz = classOf(root);
        var overdue = heldUntil(registration(root, clazz, RegistrationStatus.PAID), LocalDateTime.now().minusHours(3));
        var fresh = heldUntil(registration(root, clazz, RegistrationStatus.PAID), LocalDateTime.now().plusHours(3));

        expiryJob.run();

        assertThat(statusOf(overdue)).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(statusOf(fresh)).isEqualTo(RegistrationStatus.PAID);
    }

    @Test
    @DisplayName("L1: gia hạn giữ chỗ cộng thêm giờ; chỉ đơn đang chờ tiền; trung tâm khác không gia hạn được")
    void extendingTheHold() throws Exception {
        Partner root = rootCenter("L1extend");
        ClassEntity clazz = classOf(root);
        LocalDateTime until = LocalDateTime.now().plusHours(10);
        var held = heldUntil(registration(root, clazz, RegistrationStatus.PAID), until);
        User reception = staffOf(root, StaffRole.RECEPTION);

        int status = mockMvc.perform(patch("/api/partner/registrations/" + held.getId() + "/extend-hold")
                .param("hours", "24").header("Authorization", bearer(reception))).andReturn().getResponse().getStatus();
        assertThat(status).isEqualTo(200);
        assertThat(registrationRequestRepository.findById(held.getId()).orElseThrow().getHoldExpiresAt())
                .isAfter(until.plusHours(23)).isBefore(until.plusHours(25));

        var pending = registration(root, clazz, RegistrationStatus.PENDING);
        assertThat(mockMvc.perform(patch("/api/partner/registrations/" + pending.getId() + "/extend-hold")
                .header("Authorization", bearer(reception))).andReturn().getResponse().getStatus()).isEqualTo(400);

        User stranger = ownerUserOf(rootCenter("L1stranger"));
        assertThat(mockMvc.perform(patch("/api/partner/registrations/" + held.getId() + "/extend-hold")
                .header("Authorization", bearer(stranger))).andReturn().getResponse().getStatus()).isBetween(400, 404);
    }
}
