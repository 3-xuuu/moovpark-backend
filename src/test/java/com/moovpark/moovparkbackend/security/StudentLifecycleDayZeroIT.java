package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.repositories.UnappliedPaymentRepository;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplyDispatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md Đợt 0 — chạy trên Postgres thật với migration thật (V43 + Hibernate validate):
 * huỷ đơn chờ tiền qua HTTP, phân quyền, và đường webhook → sổ "tiền chưa áp được".
 */
class StudentLifecycleDayZeroIT extends RoleAuditTestSupport {

    @Autowired TuitionPaymentIntentRepository intentRepository;
    @Autowired TuitionChargeRepository chargeRepository;
    @Autowired UnappliedPaymentRepository unappliedPaymentRepository;
    @Autowired TuitionPaymentApplyDispatcher applyDispatcher;

    private Parent parentRowOf(User parentUser) {
        return parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId()))
                .findFirst().orElseThrow();
    }

    private RegistrationRequest awaitingPaymentRegistration(Partner root) {
        Parent parent = parentRowOf(parentOf(root));
        Student student = studentOf(root, parent.getId());
        ClassEntity clazz = classOf(root);
        return registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).parentId(parent.getId())
                .partnerId(root.getId()).status(RegistrationStatus.PAID).build());
    }

    private TuitionPaymentIntent pendingLink(Partner root, TuitionPaymentSourceType type, int refId) {
        return intentRepository.save(TuitionPaymentIntent.builder()
                .sourceType(type).sourceRefId(refId).partnerId(root.getId())
                .provider(TuitionPaymentProvider.PAYOS).amount(new BigDecimal("1500000"))
                .currencyCode("VND").status(TuitionPaymentIntentStatus.PENDING).build());
    }

    private TuitionCharge dueCharge(Partner root, RegistrationRequest reg) {
        return chargeRepository.save(TuitionCharge.builder()
                .partnerId(root.getId()).registrationRequestId(reg.getId()).studentId(reg.getStudentId())
                .classId(reg.getClassId()).baseAmount(new BigDecimal("1500000"))
                .totalAmount(new BigDecimal("1500000")).currencyCode("VND")
                .status(TuitionChargeStatus.DUE).build());
    }

    private int cancelAwaiting(RegistrationRequest reg, String bearer) throws Exception {
        return mockMvc.perform(patch("/api/partner/registrations/" + reg.getId() + "/cancel-awaiting")
                        .param("reason", "Parent changed their mind")
                        .header("Authorization", bearer))
                .andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("Đợt 0 / B4: lễ tân huỷ đơn đã duyệt chờ tiền → đơn, phiếu thu và mọi link thanh toán đều bị huỷ")
    void receptionCanCancelAnUnpaidApprovedOrder() throws Exception {
        Partner root = rootCenter("D0cancel");
        var reg = awaitingPaymentRegistration(root);
        var charge = dueCharge(root, reg);
        var ownLink = pendingLink(root, TuitionPaymentSourceType.REGISTRATION, reg.getId());
        var chargeLink = pendingLink(root, TuitionPaymentSourceType.TUITION_CHARGE, charge.getId());

        int status = cancelAwaiting(reg, bearer(staffOf(root, StaffRole.RECEPTION)));

        assertThat(status).isEqualTo(200);
        assertThat(registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus())
                .isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(chargeRepository.findById(charge.getId()).orElseThrow().getStatus())
                .isEqualTo(TuitionChargeStatus.CANCELLED);
        assertThat(intentRepository.findById(ownLink.getId()).orElseThrow().getStatus())
                .isEqualTo(TuitionPaymentIntentStatus.CANCELLED);
        assertThat(intentRepository.findById(chargeLink.getId()).orElseThrow().getStatus())
                .isEqualTo(TuitionPaymentIntentStatus.CANCELLED);
        // App phụ huynh không còn thấy "khoản cần trả" cho đơn này.
        assertThat(intentRepository.findPendingByParentId(reg.getParentId())).isEmpty();
    }

    @Test
    @DisplayName("L1: trả bằng link riêng của đơn khi đơn còn phiếu thu DUE → đơn vào lớp và phiếu thu cũng được đóng (không còn là khoản cần trả)")
    void payingThroughTheOrderLinkAlsoSettlesTheOpenCharge() throws Exception {
        Partner root = rootCenter("L1link");
        var reg = awaitingPaymentRegistration(root);
        var charge = dueCharge(root, reg);
        var link = pendingLink(root, TuitionPaymentSourceType.REGISTRATION, reg.getId());

        boolean applied = applyDispatcher.apply(link.getId(), 1_500_000L, "txn-link-1", "PAYOS");

        assertThat(applied).isTrue();
        assertThat(registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus())
                .isEqualTo(RegistrationStatus.CONFIRMED);
        var settled = chargeRepository.findById(charge.getId()).orElseThrow();
        assertThat(settled.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(settled.getPaidAt()).isNotNull();
        assertThat(settled.getInvoiceId()).isNotNull();
        assertThat(intentRepository.findById(link.getId()).orElseThrow().getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
    }

    @Test
    @DisplayName("Đợt 0 / B4: SALES không được huỷ đơn (tách vai: người chốt deal không tự xử lý tiền)")
    void salesCannotCancelAnUnpaidOrder() throws Exception {
        Partner root = rootCenter("D0sales");
        var reg = awaitingPaymentRegistration(root);

        int status = cancelAwaiting(reg, bearer(staffOf(root, StaffRole.SALES)));

        assertThat(status).isEqualTo(403);
        assertThat(registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus())
                .isEqualTo(RegistrationStatus.PAID);
    }

    @Test
    @DisplayName("Đợt 0 / B4: chủ trung tâm khác không huỷ được đơn của trung tâm này")
    void anotherTenantCannotCancelTheOrder() throws Exception {
        Partner root = rootCenter("D0owner");
        Partner other = rootCenter("D0other");
        var reg = awaitingPaymentRegistration(root);

        int status = cancelAwaiting(reg, bearer(ownerUserOf(other)));

        assertThat(status).isBetween(400, 403);
        assertThat(registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus())
                .isEqualTo(RegistrationStatus.PAID);
    }

    @Test
    @DisplayName("Đợt 0 / B4: đơn chưa duyệt (PENDING) không đi đường 'huỷ chờ tiền' → 400")
    void pendingOrderIsNotCancellableThisWay() throws Exception {
        Partner root = rootCenter("D0pending");
        var reg = awaitingPaymentRegistration(root);
        reg.setStatus(RegistrationStatus.PENDING);
        registrationRequestRepository.save(reg);

        assertThat(cancelAwaiting(reg, bearer(staffOf(root, StaffRole.RECEPTION)))).isEqualTo(400);
    }

    @Test
    @DisplayName("Đợt 0 / B3: link đã huỷ mà phụ huynh vẫn trả → webhook ghi sổ 'tiền chưa áp được', gửi lại không trùng")
    void paymentOnACancelledLinkLandsInTheUnappliedLedger() throws Exception {
        Partner root = rootCenter("D0webhook");
        var reg = awaitingPaymentRegistration(root);
        var link = pendingLink(root, TuitionPaymentSourceType.REGISTRATION, reg.getId());
        assertThat(cancelAwaiting(reg, bearer(ownerUserOf(root)))).isEqualTo(200);

        boolean applied = applyDispatcher.apply(link.getId(), 1_500_000L, "txn-late-1", "PAYOS");
        boolean retried = applyDispatcher.apply(link.getId(), 1_500_000L, "txn-late-1", "PAYOS");

        assertThat(applied).isFalse();
        assertThat(retried).isFalse();
        var rows = unappliedPaymentRepository.findAll().stream()
                .filter(r -> link.getId().equals(r.getIntentId())).toList();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getReason()).isEqualTo("INTENT_CANCELLED");
        assertThat(rows.get(0).getStatus()).isEqualTo("OPEN");
        assertThat(rows.get(0).getPartnerId()).isEqualTo(root.getId());
        // Đơn vẫn CANCELLED — khoản tiền không tự "sống lại" đơn.
        assertThat(registrationRequestRepository.findById(reg.getId()).orElseThrow().getStatus())
                .isEqualTo(RegistrationStatus.CANCELLED);
    }

    @Test
    @DisplayName("Đợt 0 / B3: màn kế toán chỉ thấy khoản của trung tâm mình; đóng khoản cần ghi chú; tenant khác không đóng được")
    void unappliedLedgerIsTenantScopedAndResolvable() throws Exception {
        Partner root = rootCenter("D0ledger");
        Partner other = rootCenter("D0ledgerOther");
        var reg = awaitingPaymentRegistration(root);
        var link = pendingLink(root, TuitionPaymentSourceType.REGISTRATION, reg.getId());
        assertThat(cancelAwaiting(reg, bearer(ownerUserOf(root)))).isEqualTo(200);
        applyDispatcher.apply(link.getId(), 1_500_000L, "txn-ledger-1", "PAYOS");
        Integer rowId = unappliedPaymentRepository.findAll().stream()
                .filter(r -> link.getId().equals(r.getIntentId())).findFirst().orElseThrow().getId();

        String mine = mockMvc.perform(get("/api/partner/collection/unapplied-payments")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn().getResponse().getContentAsString();
        String theirs = mockMvc.perform(get("/api/partner/collection/unapplied-payments")
                        .header("Authorization", bearer(ownerUserOf(other))))
                .andReturn().getResponse().getContentAsString();
        assertThat(mine).contains("\"intentId\":" + link.getId());
        assertThat(theirs).doesNotContain("\"intentId\":" + link.getId());

        String resolveUrl = "/api/partner/collection/unapplied-payments/" + rowId + "/resolve";
        // Thiếu ghi chú → 400.
        assertThat(mockMvc.perform(patch(resolveUrl).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"REFUNDED_OUTSIDE\",\"note\":\"\"}")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn().getResponse().getStatus()).isEqualTo(400);
        // Tenant khác → không thấy khoản này.
        assertThat(mockMvc.perform(patch(resolveUrl).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"REFUNDED_OUTSIDE\",\"note\":\"refunded\"}")
                        .header("Authorization", bearer(ownerUserOf(other))))
                .andReturn().getResponse().getStatus()).isEqualTo(404);
        // Chủ trung tâm đóng khoản kèm ghi chú → 200, trạng thái RESOLVED.
        assertThat(mockMvc.perform(patch(resolveUrl).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"REFUNDED_OUTSIDE\",\"note\":\"Refunded via bank ref 123\"}")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn().getResponse().getStatus()).isEqualTo(200);
        var resolved = unappliedPaymentRepository.findById(rowId).orElseThrow();
        assertThat(resolved.getStatus()).isEqualTo("RESOLVED");
        assertThat(resolved.getResolutionNote()).isEqualTo("Refunded via bank ref 123");
    }

    @Test
    @DisplayName("Đợt 0 / B5 + B9: đơn từ chối rồi đăng ký lại; học viên đã 'Finish' cũng đăng ký lại được qua app phụ huynh")
    void rejectedOrderAndFinishedStudentCanRegisterAgainFromTheApp() throws Exception {
        Partner root = rootCenter("D0again");
        User parentUser = parentOf(root);
        Parent parent = parentRowOf(parentUser);
        Student student = studentOf(root, parent.getId());
        student.setStatus("Finish");
        studentRepository.save(student);
        ClassEntity clazz = classOf(root);
        registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(student.getId()).classId(clazz.getId()).parentId(parent.getId())
                .partnerId(root.getId()).status(RegistrationStatus.CANCELLED).rejectedReason("Wrong age").build());
        MvcResult terms = mockMvc.perform(get("/api/app/registrations/terms")
                        .param("parentId", parent.getId().toString()).param("studentId", student.getId().toString())
                        .param("classId", clazz.getId().toString()).header("Authorization", bearer(parentUser)))
                .andReturn();
        String termsVersion = new ObjectMapper().readTree(body(terms)).get("version").asText();
        String body = "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId()
                + ",\"parentId\":" + parent.getId() + ",\"termsAccepted\":true,\"termsVersion\":\""
                + termsVersion + "\"}";

        int first = mockMvc.perform(post("/api/app/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(body).header("Authorization", bearer(parentUser)))
                .andReturn().getResponse().getStatus();
        // Đơn vừa tạo đang hiệu lực → đăng ký lần nữa bị chặn.
        int duplicate = mockMvc.perform(post("/api/app/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(body).header("Authorization", bearer(parentUser)))
                .andReturn().getResponse().getStatus();

        assertThat(first).isEqualTo(200);
        assertThat(duplicate).isBetween(400, 409);
        assertThat(registrationRequestRepository.findByStudentId(student.getId()))
                .extracting(RegistrationRequest::getStatus)
                .containsExactlyInAnyOrder(RegistrationStatus.CANCELLED, RegistrationStatus.PENDING);
    }
}
