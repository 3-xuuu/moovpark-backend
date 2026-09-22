package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * ROLE-AUDIT P0-11 (Đợt D, 22/09/2026) — FE cần biết đơn đăng ký ĐÃ có khoản thu
 * (TuitionCharge) hay chưa để ẩn/disable 2 nút "Xác nhận thanh toán" / "Tạo link
 * thanh toán" cho nhân viên khi chưa có (staff bị 403 ở backend nếu vẫn gọi — xem
 * {@code RegistrationServiceImpl.assertAmountAllowedForRegistration}). Trước sửa,
 * {@code RegistrationSummary} không có field nào cho biết điều này — FE không thể
 * quyết định ẩn/hiện.
 */
class P011HasTuitionChargeFlagIT extends RoleAuditTestSupport {

    @Autowired TuitionChargeRepository tuitionChargeRepository;

    private RegistrationRequest paidRegistration(Partner root, ClassEntity clazz, Student student) {
        RegistrationRequest r = RegistrationRequest.builder()
                .studentId(student.getId())
                .classId(clazz.getId())
                .partnerId(root.getId())
                .status(RegistrationStatus.PAID)
                .build();
        return registrationRequestRepository.save(r);
    }

    @Test
    @DisplayName("P0-11: đơn ĐÃ có TuitionCharge DUE -> hasTuitionCharge=true trong /page")
    void registrationWithActiveChargeReportsTrue() throws Exception {
        Partner center = rootCenter("A");
        User owner = ownerUserOf(center);
        ClassEntity clazz = classOf(center);
        Student student = studentOf(center, null);
        RegistrationRequest reg = paidRegistration(center, clazz, student);

        tuitionChargeRepository.save(TuitionCharge.builder()
                .registrationRequestId(reg.getId()).partnerId(center.getId())
                .studentId(student.getId()).classId(clazz.getId())
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000))
                .currencyCode("VND").status(TuitionChargeStatus.DUE).build());

        mockMvc.perform(get("/api/partner/registrations/page")
                        .param("page", "0").param("size", "20")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(reg.getId()))
                .andExpect(jsonPath("$.content[0].hasTuitionCharge").value(true));
    }

    @Test
    @DisplayName("P0-11: đơn CHƯA có TuitionCharge -> hasTuitionCharge=false trong /page")
    void registrationWithoutChargeReportsFalse() throws Exception {
        Partner center = rootCenter("B");
        User owner = ownerUserOf(center);
        ClassEntity clazz = classOf(center);
        Student student = studentOf(center, null);
        RegistrationRequest reg = paidRegistration(center, clazz, student);

        mockMvc.perform(get("/api/partner/registrations/page")
                        .param("page", "0").param("size", "20")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(reg.getId()))
                .andExpect(jsonPath("$.content[0].hasTuitionCharge").value(false));
    }

    @Test
    @DisplayName("P0-11: đơn có TuitionCharge nhưng đã CANCELLED -> vẫn hasTuitionCharge=false")
    void registrationWithCancelledChargeReportsFalse() throws Exception {
        Partner center = rootCenter("C");
        User owner = ownerUserOf(center);
        ClassEntity clazz = classOf(center);
        Student student = studentOf(center, null);
        RegistrationRequest reg = paidRegistration(center, clazz, student);

        tuitionChargeRepository.save(TuitionCharge.builder()
                .registrationRequestId(reg.getId()).partnerId(center.getId())
                .studentId(student.getId()).classId(clazz.getId())
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000))
                .currencyCode("VND").status(TuitionChargeStatus.CANCELLED).build());

        mockMvc.perform(get("/api/partner/registrations/page")
                        .param("page", "0").param("size", "20")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(reg.getId()))
                .andExpect(jsonPath("$.content[0].hasTuitionCharge").value(false));
    }
}
