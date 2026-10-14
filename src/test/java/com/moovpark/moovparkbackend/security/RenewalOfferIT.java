package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.RenewalOfferExpiryJob;
import com.moovpark.moovparkbackend.services.RenewalOfferService;
import com.moovpark.moovparkbackend.services.SeatWaitlistService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L5a (migration V65): đề nghị tái tục giữ một chỗ của lớp đích; nhận → đơn đăng ký đã duyệt;
 * từ chối / quá hạn → nhả chỗ.
 */
class RenewalOfferIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String STAFF = "/api/partner/enrollments/renewals/offers";

    @Autowired RenewalOfferRepository offerRepository;
    @Autowired RenewalOfferService offerService;
    @Autowired RenewalOfferExpiryJob expiryJob;
    @Autowired SeatWaitlistService seatService;
    @Autowired RegistrationService registrationService;

    private final class Setup {
        final Partner root = rootCenter("L5" + uid());
        final User owner = ownerUserOf(root);
        final User parentUser = parentOf(root);
        final Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        final Student student = studentOf(root, parent.getId());
        final ClassEntity from = classOf(root);
        final ClassEntity next;

        Setup(int nextCapacity) {
            enrollStudent(student, from);
            ClassEntity c = classOf(root);
            c.setCapacity(nextCapacity);
            next = classRepository.save(c);
        }

        String offerBody() {
            return "{\"offers\":[{\"studentId\":" + student.getId() + ",\"fromClassId\":" + from.getId()
                    + ",\"toClassId\":" + next.getId() + "}]}";
        }

        JsonNode createOffer() throws Exception {
            MvcResult res = call(post(STAFF), owner, offerBody());
            assertThat(res.getResponse().getStatus()).as(body(res)).isEqualTo(201);
            return JSON.readTree(body(res));
        }
    }

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    @Test
    @DisplayName("L5: đề nghị còn hiệu lực giữ 1 chỗ của lớp đích; lớp đầy thì không giữ thêm được")
    void liveOfferHoldsASeat() throws Exception {
        Setup s = new Setup(1);

        JsonNode created = s.createOffer();

        assertThat(created.get("failures")).isEmpty();
        assertThat(created.at("/created/0/status").asText()).isEqualTo("OFFERED");
        assertThat(seatService.seatsTaken(s.next.getId())).isEqualTo(1);
        assertThat(seatService.isFull(classRepository.findById(s.next.getId()).orElseThrow())).isTrue();

        Student other = studentOf(s.root, null);
        enrollStudent(other, s.from);
        String second = "{\"offers\":[{\"studentId\":" + other.getId() + ",\"fromClassId\":" + s.from.getId()
                + ",\"toClassId\":" + s.next.getId() + "}]}";
        JsonNode full = JSON.readTree(body(call(post(STAFF), s.owner, second)));
        assertThat(full.get("created")).isEmpty();
        assertThat(full.at("/failures/0/message").asText()).contains("no free seat");
    }

    @Test
    @DisplayName("L5: không đề nghị trùng, không đề nghị học viên không còn học lớp hiện tại")
    void validatesOffers() throws Exception {
        Setup s = new Setup(5);
        s.createOffer();

        JsonNode duplicate = JSON.readTree(body(call(post(STAFF), s.owner, s.offerBody())));
        assertThat(duplicate.at("/failures/0/message").asText()).contains("already an open offer");

        Student stranger = studentOf(s.root, null);
        String notEnrolled = "{\"offers\":[{\"studentId\":" + stranger.getId() + ",\"fromClassId\":" + s.from.getId()
                + ",\"toClassId\":" + s.next.getId() + "}]}";
        JsonNode bad = JSON.readTree(body(call(post(STAFF), s.owner, notEnrolled)));
        assertThat(bad.at("/failures/0/message").asText()).contains("not an active student");
    }

    @Test
    @DisplayName("L5: phụ huynh nhận đề nghị (đúng phiên bản điều khoản) → đơn được duyệt, đề nghị ACCEPTED, chỗ giữ chuyển thành chỗ của đơn")
    void acceptCreatesAnApprovedRegistration() throws Exception {
        Setup s = new Setup(1);
        int offerId = s.createOffer().at("/created/0/id").asInt();

        MvcResult mine = call(get("/api/app/renewal-offers"), s.parentUser, null);
        assertThat(JSON.readTree(body(mine)).findValuesAsText("toClassName")).hasSize(1);

        MvcResult noTerms = call(post("/api/app/renewal-offers/" + offerId + "/accept"), s.parentUser,
                "{\"termsAccepted\":false,\"termsVersion\":\"x\"}");
        assertThat(noTerms.getResponse().getStatus()).isEqualTo(400);
        assertThat(offerRepository.findById(offerId).orElseThrow().getStatus()).as("rolled back").isEqualTo(RenewalOfferStatus.OFFERED);

        String version = registrationService.registrationTerms(s.student.getId(), s.next.getId()).version();
        MvcResult ok = call(post("/api/app/renewal-offers/" + offerId + "/accept"), s.parentUser,
                "{\"termsAccepted\":true,\"termsVersion\":\"" + version + "\"}");
        assertThat(ok.getResponse().getStatus()).as(body(ok)).isEqualTo(200);

        RenewalOffer offer = offerRepository.findById(offerId).orElseThrow();
        assertThat(offer.getStatus()).isEqualTo(RenewalOfferStatus.ACCEPTED);
        assertThat(offer.getRegistrationRequestId()).isNotNull();
        var registration = registrationRequestRepository.findById(offer.getRegistrationRequestId()).orElseThrow();
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.PAID); // PAID = approved, awaiting payment
        assertThat(registration.getTermsAcceptedBy()).isEqualTo(s.parent.getId());
        assertThat(seatService.seatsTaken(s.next.getId())).as("one seat, counted once").isEqualTo(1);
    }

    @Test
    @DisplayName("L5: từ chối hoặc hết hạn giữ chỗ → nhả chỗ; phụ huynh khác không thấy / không nhận được đề nghị")
    void declineExpireAndOwnership() throws Exception {
        Setup s = new Setup(1);
        int offerId = s.createOffer().at("/created/0/id").asInt();

        User otherParent = parentOf(s.root);
        assertThat(call(post("/api/app/renewal-offers/" + offerId + "/decline"), otherParent, "{}").getResponse().getStatus()).isEqualTo(404);
        assertThat(JSON.readTree(body(call(get("/api/app/renewal-offers"), otherParent, null)))).isEmpty();

        MvcResult declined = call(post("/api/app/renewal-offers/" + offerId + "/decline"), s.parentUser, "{\"reason\":\"Changing schedule\"}");
        assertThat(declined.getResponse().getStatus()).as(body(declined)).isEqualTo(200);
        assertThat(seatService.seatsTaken(s.next.getId())).isZero();

        int secondId = s.createOffer().at("/created/0/id").asInt();
        assertThat(seatService.seatsTaken(s.next.getId())).isEqualTo(1);
        RenewalOffer second = offerRepository.findById(secondId).orElseThrow();
        second.setPriorityHoldUntil(LocalDateTime.now().minusMinutes(1));
        offerRepository.save(second);
        assertThat(seatService.seatsTaken(s.next.getId())).as("an overdue hold no longer counts").isZero();

        assertThat(offerService.expireDue(LocalDateTime.now())).isEqualTo(1);
        assertThat(offerRepository.findById(secondId).orElseThrow().getStatus()).isEqualTo(RenewalOfferStatus.EXPIRED);
        MvcResult late = call(post("/api/app/renewal-offers/" + secondId + "/accept"), s.parentUser,
                "{\"termsAccepted\":true,\"termsVersion\":\"x\"}");
        assertThat(late.getResponse().getStatus()).isEqualTo(400);
        expiryJob.run();
    }

    @Test
    @DisplayName("L5: nhân viên rút đề nghị; trung tâm khác không thấy đề nghị")
    void withdrawAndTenantIsolation() throws Exception {
        Setup s = new Setup(3);
        int offerId = s.createOffer().at("/created/0/id").asInt();
        User stranger = ownerUserOf(rootCenter("L5stranger" + uid()));

        assertThat(call(post(STAFF + "/" + offerId + "/withdraw"), stranger, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(JSON.readTree(body(call(get(STAFF), stranger, null)))).isEmpty();

        MvcResult withdrawn = call(post(STAFF + "/" + offerId + "/withdraw"), s.owner, null);
        assertThat(withdrawn.getResponse().getStatus()).as(body(withdrawn)).isEqualTo(200);
        assertThat(offerRepository.findById(offerId).orElseThrow().getStatus()).isEqualTo(RenewalOfferStatus.WITHDRAWN);
        assertThat(seatService.seatsTaken(s.next.getId())).isZero();
    }
}
