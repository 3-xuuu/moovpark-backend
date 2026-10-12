package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.SeatWaitlistJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L1 (migration V49): lớp đầy → vào hàng chờ; có chỗ → mời người đầu hàng, giữ chỗ cho họ;
 * nhận / từ chối / quá hạn thì chuyển cho người kế.
 */
class SeatWaitlistIT extends RoleAuditTestSupport {

    @Autowired RegistrationService registrationService;
    @Autowired SeatWaitlistJob waitlistJob;

    private final class Family {
        final User user;
        final Parent parent;
        final Student student;

        Family(Partner root) {
            user = parentOf(root);
            parent = parentRepository.findAll().stream().filter(p -> user.getId().equals(p.getUserId())).findFirst().orElseThrow();
            student = studentOf(root, parent.getId());
        }
    }

    /** Lớp 1 chỗ, đã có một học viên đang học. */
    private ClassEntity fullClass(Partner root) {
        ClassEntity clazz = classOf(root);
        clazz.setCapacity(1);
        classRepository.save(clazz);
        Student occupant = studentOf(root, null);
        enrollStudent(occupant, clazz);
        return clazz;
    }

    private RegistrationRequest waitlist(Family f, ClassEntity clazz) {
        return registrationService.registerClass(f.student.getId(), clazz.getId(), f.parent.getId());
    }

    private RegistrationRequest reload(RegistrationRequest r) {
        return registrationRequestRepository.findById(r.getId()).orElseThrow();
    }

    /** Nhả chỗ duy nhất: đơn giữ chỗ chờ tiền bị huỷ qua API. */
    private void freeTheSeat(Partner root, ClassEntity clazz) throws Exception {
        // Học viên đang học rút lớp bằng cách chuyển ghi danh sang WITHDRAWN rồi để job mời.
        var enrollment = studentClassRepository.findByClassId(clazz.getId()).get(0);
        enrollment.setStatus(com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.WITHDRAWN);
        studentClassRepository.save(enrollment);
        waitlistJob.run();
    }

    @Test
    @DisplayName("L1: lớp đầy → đơn vào hàng chờ (WAITLISTED), không bị từ chối; đăng ký lại cùng lớp vẫn bị chặn trùng")
    void aFullClassQueuesTheRegistration() {
        Partner root = rootCenter("L1wl");
        ClassEntity clazz = fullClass(root);
        Family f = new Family(root);

        RegistrationRequest r = waitlist(f, clazz);

        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.WAITLISTED);
        assertThat(r.getWaitlistOfferExpiresAt()).isNull();
        org.junit.jupiter.api.Assertions.assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> waitlist(f, clazz));
    }

    @Test
    @DisplayName("L1: lớp còn chỗ → đơn chờ duyệt bình thường (PENDING)")
    void aClassWithRoomDoesNotQueue() {
        Partner root = rootCenter("L1room");
        ClassEntity clazz = classOf(root);
        clazz.setCapacity(5);
        classRepository.save(clazz);

        assertThat(waitlist(new Family(root), clazz).getStatus()).isEqualTo(RegistrationStatus.PENDING);
    }

    @Test
    @DisplayName("L1: có chỗ → mời đúng người đầu hàng (đến trước ra trước); người sau chưa được mời")
    void theFirstInLineGetsTheOffer() throws Exception {
        Partner root = rootCenter("L1offer");
        ClassEntity clazz = fullClass(root);
        RegistrationRequest first = waitlist(new Family(root), clazz);
        RegistrationRequest second = waitlist(new Family(root), clazz);

        freeTheSeat(root, clazz);

        assertThat(reload(first).hasLiveOffer(LocalDateTime.now())).isTrue();
        assertThat(reload(first).getWaitlistOfferExpiresAt()).isAfter(LocalDateTime.now().plusHours(47));
        assertThat(reload(second).getWaitlistOfferExpiresAt()).isNull();
        // Chạy job lần nữa không mời thừa: chỗ đã có người giữ.
        waitlistJob.run();
        assertThat(reload(second).getWaitlistOfferExpiresAt()).isNull();
    }

    @Test
    @DisplayName("L1: phụ huynh nhận chỗ → đơn thành 'đã duyệt chờ tiền' có hạn giữ chỗ; lớp kín chỗ với người khác")
    void acceptingTheOffer() throws Exception {
        Partner root = rootCenter("L1accept");
        ClassEntity clazz = fullClass(root);
        Family f = new Family(root);
        RegistrationRequest r = waitlist(f, clazz);
        freeTheSeat(root, clazz);

        MvcResult result = mockMvc.perform(post("/api/app/registrations/" + r.getId() + "/accept-offer")
                .header("Authorization", bearer(f.user))).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        RegistrationRequest accepted = reload(r);
        assertThat(accepted.getStatus()).isEqualTo(RegistrationStatus.PAID);
        assertThat(accepted.getHoldExpiresAt()).isAfter(LocalDateTime.now().plusHours(71));
        assertThat(accepted.getWaitlistOfferExpiresAt()).isNull();
        // Người đến sau vẫn phải chờ: chỗ giờ là của đơn đã nhận.
        RegistrationRequest next = waitlist(new Family(root), clazz);
        assertThat(next.getStatus()).isEqualTo(RegistrationStatus.WAITLISTED);
    }

    @Test
    @DisplayName("L1: từ chối chỗ được mời → rời hàng chờ, chỗ chuyển cho người kế")
    void decliningPassesTheSeatOn() throws Exception {
        Partner root = rootCenter("L1decline");
        ClassEntity clazz = fullClass(root);
        Family f1 = new Family(root);
        RegistrationRequest first = waitlist(f1, clazz);
        RegistrationRequest second = waitlist(new Family(root), clazz);
        freeTheSeat(root, clazz);

        MvcResult result = mockMvc.perform(post("/api/app/registrations/" + first.getId() + "/decline-offer")
                .header("Authorization", bearer(f1.user))).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(reload(first).getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(reload(second).hasLiveOffer(LocalDateTime.now())).isTrue();
    }

    @Test
    @DisplayName("L1: lời mời quá hạn → EXPIRED, chỗ chuyển cho người kế (job)")
    void aLapsedOfferGoesToTheNextFamily() throws Exception {
        Partner root = rootCenter("L1lapse");
        ClassEntity clazz = fullClass(root);
        RegistrationRequest first = waitlist(new Family(root), clazz);
        RegistrationRequest second = waitlist(new Family(root), clazz);
        freeTheSeat(root, clazz);
        var offered = reload(first);
        offered.setWaitlistOfferExpiresAt(LocalDateTime.now().minusMinutes(1));
        registrationRequestRepository.save(offered);

        waitlistJob.run();

        assertThat(reload(first).getStatus()).isEqualTo(RegistrationStatus.EXPIRED);
        assertThat(reload(second).hasLiveOffer(LocalDateTime.now())).isTrue();
    }

    @Test
    @DisplayName("L1: nhận chỗ khi lời mời đã hết hạn → 400; phụ huynh khác nhận hộ → 404")
    void onlyTheOfferedFamilyCanAcceptAndOnlyInTime() throws Exception {
        Partner root = rootCenter("L1idor");
        ClassEntity clazz = fullClass(root);
        Family f = new Family(root);
        RegistrationRequest r = waitlist(f, clazz);
        freeTheSeat(root, clazz);

        Family intruder = new Family(root);
        assertThat(mockMvc.perform(post("/api/app/registrations/" + r.getId() + "/accept-offer")
                .header("Authorization", bearer(intruder.user))).andReturn().getResponse().getStatus()).isEqualTo(404);

        var late = reload(r);
        late.setWaitlistOfferExpiresAt(LocalDateTime.now().minusMinutes(1));
        registrationRequestRepository.save(late);
        assertThat(mockMvc.perform(post("/api/app/registrations/" + r.getId() + "/accept-offer")
                .header("Authorization", bearer(f.user))).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(reload(r).getStatus()).isEqualTo(RegistrationStatus.WAITLISTED);
    }

    @Test
    @DisplayName("L1: nhân viên từ chối đơn đang chờ → rời hàng chờ; từ chối đơn giữ lời mời nhả chỗ cho người kế")
    void rejectingAWaitlistedOrder() throws Exception {
        Partner root = rootCenter("L1reject");
        ClassEntity clazz = fullClass(root);
        RegistrationRequest first = waitlist(new Family(root), clazz);
        RegistrationRequest second = waitlist(new Family(root), clazz);
        freeTheSeat(root, clazz);
        User reception = staffOf(root, StaffRole.RECEPTION);

        assertThat(mockMvc.perform(patch("/api/partner/registrations/" + first.getId() + "/reject")
                .param("reason", "Duplicate").header("Authorization", bearer(reception)))
                .andReturn().getResponse().getStatus()).isEqualTo(200);

        assertThat(reload(first).getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(reload(second).hasLiveOffer(LocalDateTime.now())).isTrue();
    }

    @Test
    @DisplayName("L1: lớp tăng sĩ số → mời ngay người chờ")
    void raisingTheCapacityInvitesTheQueue() throws Exception {
        Partner root = rootCenter("L1cap");
        Partner branch = branchOf(root, "b");
        ClassEntity clazz = classOf(branch);
        clazz.setCapacity(1);
        classRepository.save(clazz);
        enrollStudent(studentOf(root, null), clazz);
        RegistrationRequest r = waitlist(new Family(root), clazz);
        assertThat(r.getStatus()).isEqualTo(RegistrationStatus.WAITLISTED);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/partner/classes/" + clazz.getId()).param("zoneId", String.valueOf(branch.getId()))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("{\"className\":\"" + clazz.getClassName() + "\",\"capacity\":2}")
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn();

        assertThat(reload(r).hasLiveOffer(LocalDateTime.now())).isTrue();
    }

    @Test
    @DisplayName("L1: app phụ huynh thấy lớp đầy theo chỗ đang giữ, và trạng thái đơn của con (WAITLISTED + hạn nhận)")
    void theParentAppReflectsHeldSeatsAndTheOffer() throws Exception {
        Partner root = rootCenter("L1app");
        ClassEntity clazz = fullClass(root);
        Family f = new Family(root);
        RegistrationRequest r = waitlist(f, clazz);

        String queued = body(mockMvc.perform(get("/api/app/classes/open").param("studentId", String.valueOf(f.student.getId()))
                .param("parentId", String.valueOf(f.parent.getId()))
                .header("Authorization", bearer(f.user))).andReturn());
        assertThat(queued).contains("\"full\":true").contains("\"registrationStatus\":\"WAITLISTED\"")
                .contains("\"registrationId\":" + r.getId()).contains("\"offerExpiresAt\":null");

        freeTheSeat(root, clazz);
        String offered = body(mockMvc.perform(get("/api/app/classes/open").param("studentId", String.valueOf(f.student.getId()))
                .param("parentId", String.valueOf(f.parent.getId()))
                .header("Authorization", bearer(f.user))).andReturn());
        assertThat(offered).contains("\"registrationStatus\":\"WAITLISTED\"").doesNotContain("\"offerExpiresAt\":null");
        // Lời mời đang giữ chỗ → lớp vẫn "đầy" với người khác.
        assertThat(offered).contains("\"full\":true");
    }
}
