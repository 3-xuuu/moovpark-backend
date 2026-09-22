package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

/**
 * P0-14 (ROLE-AUDIT PHẦN 4) — ghi/duyệt báo cáo phải qua
 * {@code DelegationGuard.assertDelegated(MANAGE_REPORTS)} cho caller chi nhánh (zone).
 * Trước sửa: {@code ReportController.updateReportApproval} chỉ kiểm role
 * ({@code hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')}) + phạm vi tenant
 * ({@code assertReportInScope}) — chủ chi nhánh (PARTNER zone) duyệt được báo cáo dù
 * trung tâm chưa hề bật {@code MANAGE_REPORTS} cho chi nhánh đó.
 */
class P014ReportDelegationIT extends RoleAuditTestSupport {

    @Autowired ReportRepository reportRepository;

    @Test
    @DisplayName("P0-14: chủ chi nhánh CHƯA được uỷ quyền MANAGE_REPORTS duyệt báo cáo phải bị chặn")
    void branchOwnerWithoutDelegationCannotApproveReport() throws Exception {
        Partner root = rootCenter("A");
        Partner branch = branchOf(root, "Z"); // KHÔNG bật delegatedCapabilities — mặc định null.
        User branchOwner = ownerUserOf(branch);

        ClassEntity clazz = classOf(branch);
        Student student = studentOf(root, null);
        Report report = Report.builder()
                .classId(clazz.getId())
                .rootTenantId(root.getId())
                .studentId(student.getId())
                .status("PENDING")
                .build();
        report = reportRepository.saveAndFlush(report);

        String body = "{\"status\":\"APPROVED\"}";
        MvcResult r = mockMvc.perform(patch("/api/reports/" + report.getId() + "/approval")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(branchOwner)))
                .andReturn();

        System.out.println("[P0-14] status=" + r.getResponse().getStatus() + " body=" + body(r));
        assertEquals(400, r.getResponse().getStatus(),
                "Chi nhánh chưa được uỷ quyền MANAGE_REPORTS phải bị chặn (DelegationGuard -> "
                        + "BusinessException -> 400, xem GlobalExceptionHandler.handleBusinessException).");
        assertEquals("PENDING", reportRepository.findById(report.getId()).orElseThrow().getStatus(),
                "Báo cáo không được đổi trạng thái khi bị chặn.");
    }
}
