package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** TC-E-09: RECEPTION and ACCOUNTANT (listed on the endpoint) may create a plan; another tenant's charge stays out of reach. */
@TestPropertySource(properties = "app.tuition-installments.enabled=true")
class TuitionInstallmentPlanAccessIT extends RoleAuditTestSupport {
    @Autowired TuitionChargeRepository charges;

    private TuitionCharge charge(Partner root) {
        Student student = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .partnerId(root.getId()).studentId(student.getId()).classId(clazz.getId())
                .status(RegistrationStatus.PAID).build());
        return charges.save(TuitionCharge.builder().partnerId(root.getId())
                .registrationRequestId(registration.getId()).studentId(student.getId()).classId(clazz.getId())
                .baseAmount(new BigDecimal("90000")).totalAmount(new BigDecimal("90000"))
                .currencyCode("VND").status(TuitionChargeStatus.DUE).build());
    }

    private int createPlan(TuitionCharge charge, User actor) throws Exception {
        return mockMvc.perform(post("/api/partner/tuition-charges/" + charge.getId() + "/installment-plan")
                .header("Authorization", bearer(actor)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"periods\":3,\"firstDueDate\":\"2027-01-10\",\"intervalDays\":30}"))
                .andReturn().getResponse().getStatus();
    }

    @Test void receptionAndAccountantCanCreateAPlan() throws Exception {
        Partner root = rootCenter("PlanRoles" + uid());
        assertThat(createPlan(charge(root), staffOf(root, StaffRole.RECEPTION))).isEqualTo(200);
        assertThat(createPlan(charge(root), staffOf(root, StaffRole.ACCOUNTANT))).isEqualTo(200);
    }

    @Test void salesAndOtherTenantsCannotCreateOrReadAPlan() throws Exception {
        Partner root = rootCenter("PlanOwn" + uid());
        Partner other = rootCenter("PlanOther" + uid());
        TuitionCharge charge = charge(root);

        assertThat(createPlan(charge, staffOf(root, StaffRole.SALES))).isEqualTo(403);
        assertThat(createPlan(charge, staffOf(other, StaffRole.RECEPTION))).isEqualTo(403);
        assertThat(createPlan(charge, staffOf(root, StaffRole.RECEPTION))).isEqualTo(200);
        assertThat(mockMvc.perform(get("/api/partner/tuition-charges/" + charge.getId() + "/installment-plan")
                .header("Authorization", bearer(staffOf(other, StaffRole.ACCOUNTANT)))).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mockMvc.perform(get("/api/partner/tuition-charges/" + charge.getId() + "/installment-plan")
                .header("Authorization", bearer(staffOf(root, StaffRole.ACCOUNTANT)))).andReturn().getResponse().getStatus()).isEqualTo(200);
    }
}
