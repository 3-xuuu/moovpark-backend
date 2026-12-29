package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPlanRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** NEW-SEC-01 / TC-C-04: tạo đơn ghi danh chỉ trong phạm vi người gọi; đơn thuộc về đơn vị của lớp. */
class RegistrationCreateScopeIT extends RoleAuditTestSupport {

    @Autowired TuitionPlanRepository tuitionPlanRepository;
    @Autowired TuitionChargeRepository tuitionChargeRepository;

    private int create(User caller, Student student, ClassEntity clazz, Integer parentId) throws Exception {
        String json = "{\"studentId\":%d,\"classId\":%d,\"parentId\":%s}"
                .formatted(student.getId(), clazz.getId(), parentId);
        return mockMvc.perform(post("/api/partner/registrations")
                        .header("Authorization", bearer(caller))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andReturn().getResponse().getStatus();
    }

    private Integer parentIdOf(Partner partner) {
        User u = parentOf(partner);
        return parentRepository.findByUserId(u.getId()).map(Parent::getId).orElseThrow();
    }

    private List<RegistrationRequest> ordersOf(ClassEntity clazz) {
        return registrationRequestRepository.findOpenByClassId(clazz.getId());
    }

    @Test
    @DisplayName("Lớp, học viên hoặc phụ huynh của trung tâm khác -> 404, không lưu đơn")
    void foreignIdsAreRejected() throws Exception {
        Partner a = rootCenter("RegScopeA");
        Partner b = rootCenter("RegScopeB");
        User ownerB = ownerUserOf(b);
        Integer parentA = parentIdOf(a);
        Student studentA = studentOf(a, parentA);
        ClassEntity classA = classOf(a);
        Student studentB = studentOf(b, null);
        ClassEntity classB = classOf(b);

        assertEquals(404, create(ownerB, studentA, classA, parentA));
        assertEquals(404, create(ownerB, studentB, classA, null));
        assertEquals(404, create(ownerB, studentA, classB, null));
        assertEquals(404, create(ownerB, studentB, classB, parentA));
        assertEquals(0, ordersOf(classA).size());
        assertEquals(0, ordersOf(classB).size());
    }

    @Test
    @DisplayName("Chi nhánh không tạo đơn cho lớp / học viên của chi nhánh khác")
    void branchStaysInsideItsOwnScope() throws Exception {
        Partner root = rootCenter("RegScopeC");
        Partner one = branchOf(root, "RegScopeC1");
        Partner two = branchOf(root, "RegScopeC2");
        User ownerOne = ownerUserOf(one);
        Student ofTwo = studentOf(root, null);
        ofTwo.setBranchId(two.getId());
        studentRepository.save(ofTwo);
        Student shared = studentOf(root, null);

        assertEquals(404, create(ownerOne, shared, classOf(two), null));
        assertEquals(404, create(ownerOne, shared, classOf(root), null));
        assertEquals(404, create(ownerOne, ofTwo, classOf(one), null));
        assertEquals(201, create(ownerOne, shared, classOf(one), null));
    }

    @Test
    @DisplayName("Chủ trung tâm tạo đơn cho lớp chi nhánh: đơn thuộc chi nhánh, tạo được khoản thu")
    void rootOrderForBranchClassBelongsToTheBranch() throws Exception {
        Partner root = rootCenter("RegScopeD");
        Partner branch = branchOf(root, "RegScopeD1");
        User owner = ownerUserOf(root);
        Integer parentId = parentIdOf(root);
        Student student = studentOf(root, parentId);

        for (Partner planOwner : List.of(branch, root)) {
            ClassEntity clazz = classOf(branch);
            assertEquals(201, create(owner, student, clazz, parentId));
            RegistrationRequest order = ordersOf(clazz).get(0);
            assertEquals(branch.getId(), order.getPartnerId());

            assertEquals(200, mockMvc.perform(patch("/api/partner/registrations/" + order.getId() + "/approve")
                    .header("Authorization", bearer(owner))).andReturn().getResponse().getStatus());

            TuitionPlan plan = tuitionPlanRepository.save(TuitionPlan.builder()
                    .partnerId(planOwner.getId()).name("Plan " + uid()).chargeType(TuitionChargeType.ONE_TIME)
                    .price(new BigDecimal("600000")).currencyCode("VND").effectiveFrom(LocalDateTime.now())
                    .build());
            assertEquals(201, mockMvc.perform(post("/api/partner/registrations/" + order.getId() + "/tuition-charge")
                    .header("Authorization", bearer(owner))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"tuitionPlanId\":" + plan.getId() + "}"))
                    .andReturn().getResponse().getStatus());
        }
    }
}
