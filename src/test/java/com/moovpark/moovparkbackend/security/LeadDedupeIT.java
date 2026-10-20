package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.services.LeadService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A1-01 / Q20: một phụ huynh chỉ có một lead mở trong cả chuỗi — form website, webhook và nhập tay quay lại lead cũ, ghi hoạt
 * động "quay lại qua kênh X"; lead LOST được mở lại, lead WON thì không.
 */
class LeadDedupeIT extends RoleAuditTestSupport {

    @Autowired LeadService leadService;
    @Autowired LeadRepository leadRepository;
    @Autowired LeadActivityRepository activityRepository;

    private static CreateLeadRequest manual(String name, String phone) {
        return new CreateLeadRequest(name, phone, null, "Be An", null, "first call", null, null,
                BigDecimal.ZERO, null, null);
    }

    private static PublicLeadRequest web(String name, String phone, Integer branchId) {
        return PublicLeadRequest.builder().parentName(name).parentPhone(phone).childName("Be An")
                .source("WEB_FORM").note("form").branchId(branchId).build();
    }

    private Partner withSlug(Partner root) {
        root.setSlug("dd-" + uid());
        return partnerRepository.save(root);
    }

    private long leadsOf(Partner root, String phone) {
        return leadRepository.findSiblingLeads(root.getId(), -1, null, phone).size();
    }

    /** Lead mới nhất của SĐT trong cả chuỗi. */
    private Lead newest(Partner root, String phone) {
        return leadRepository.findSiblingLeads(root.getId(), -1, null, phone).get(0);
    }

    private Lead submit(Partner root, String name, String phone, Integer branchId) {
        leadService.submitFromWebhook(root.getSlug(), web(name, phone, branchId));
        return newest(root, phone);
    }

    @Test
    @DisplayName("A1-01: form website rồi nhập tay cùng SĐT → một lead, có hoạt động 'Returned via'")
    void sameParentAcrossChannelsIsOneLead() {
        Partner root = withSlug(rootCenter("DD"));
        User owner = ownerUserOf(root);
        String phone = "09" + System.nanoTime() % 100000000;

        Lead first = submit(root, "Me An", phone, null);
        var again = leadService.create(owner, manual("Me An", phone));

        assertThat(again.id()).isEqualTo(first.getId());
        assertThat(leadsOf(root, phone)).isEqualTo(1);
        assertThat(activityRepository.findAll().stream()
                .filter(a -> a.getLeadId() == first.getId() && a.getContent().startsWith("Returned via MANUAL")))
                .hasSize(1);
    }

    @Test
    @DisplayName("A1-01: chống trùng trong cả chuỗi — lead ở chi nhánh khác của cùng trung tâm cũng được dùng lại")
    void duplicatesAreDetectedAcrossBranches() {
        Partner root = withSlug(rootCenter("DD"));
        Partner branch = branchOf(root, "ddbranch");
        String phone = "09" + System.nanoTime() % 100000000;

        Lead first = submit(root, "Me An", phone, branch.getId());
        Lead second = submit(root, "Me An", phone, null);

        assertThat(second.getId()).isEqualTo(first.getId());
        assertThat(leadsOf(root, phone)).isEqualTo(1);
    }

    @Test
    @DisplayName("A1-01: lead LOST quay lại được mở lại về NEW; lead WON thì tạo lead mới")
    void lostIsReopenedAndWonIsNot() {
        Partner root = withSlug(rootCenter("DD"));
        String lostPhone = "09" + System.nanoTime() % 100000000;
        String wonPhone = "08" + System.nanoTime() % 100000000;

        Lead lost = submit(root, "Me Binh", lostPhone, null);
        lost.setStage(LeadStage.LOST);
        leadRepository.save(lost);
        Lead won = submit(root, "Me Cuc", wonPhone, null);
        won.setStage(LeadStage.WON);
        leadRepository.save(won);

        Lead lostAgain = submit(root, "Me Binh", lostPhone, null);
        Lead wonAgain = submit(root, "Me Cuc", wonPhone, null);

        assertThat(lostAgain.getId()).isEqualTo(lost.getId());
        assertThat(leadRepository.findById(lost.getId()).orElseThrow().getStage()).isEqualTo(LeadStage.NEW);
        assertThat(wonAgain.getId()).isNotEqualTo(won.getId());
        assertThat(leadsOf(root, wonPhone)).isEqualTo(2);
    }

    @Test
    @DisplayName("A1-01: khác trung tâm thì không gộp")
    void otherCentersAreNotMerged() {
        Partner a = withSlug(rootCenter("DDa"));
        Partner b = withSlug(rootCenter("DDb"));
        String phone = "09" + System.nanoTime() % 100000000;

        Lead inA = submit(a, "Me An", phone, null);
        Lead inB = submit(b, "Me An", phone, null);

        assertThat(inB.getId()).isNotEqualTo(inA.getId());
    }
}
