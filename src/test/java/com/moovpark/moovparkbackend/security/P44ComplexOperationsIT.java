package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P4.4 (docs/ROLE_FUNCTION_MAP.md §11.4, §11.5) — chủ tổ hợp COMPLEX vận hành lớp của khu tự vận
 * hành qua bộ chọn khu; khu cho thuê chỉ xem. Ma trận khu giữ dòng của chính tổ hợp (vé cổng,
 * MoovPass, sự kiện tổ hợp tự bán).
 */
class P44ComplexOperationsIT extends RoleAuditTestSupport {

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    private Integer courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build()).getId();
    }

    private Partner rootComplex(String name) {
        User owner = user("owner-" + name, UserRole.COMPLEX);
        return partnerRepository.save(Partner.builder()
                .name(name + "-" + uid())
                .type(PartnerType.COMPLEX)
                .userId(owner.getId())
                .status(PartnerStatus.ACTIVATE)
                .planName("PRO")
                .build());
    }

    private Partner leasedZoneOf(Partner complex) {
        Partner zone = branchOf(complex, "leased");
        zone.setOperatedBy(OperatedBy.THIRD_PARTY);
        return partnerRepository.save(zone);
    }

    @Test
    @DisplayName("P4.4a: danh sách khu cho bộ chọn mang operatedBy — FE đánh dấu khu cho thuê là chỉ xem")
    void zoneListCarriesTheOperator() throws Exception {
        Partner complex = rootComplex("P44a");
        Partner own = branchOf(complex, "own");
        Partner leased = leasedZoneOf(complex);

        String zones = body(mockMvc.perform(get("/api/partners/zones")
                .header("Authorization", bearer(ownerUserOf(complex)))).andReturn());

        assertTrue(zones.contains("{\"id\":" + own.getId() + ",\"name\":\"" + own.getName() + "\",\"operatedBy\":\"ROOT\"}"), zones);
        assertTrue(zones.contains("{\"id\":" + leased.getId() + ",\"name\":\"" + leased.getName() + "\",\"operatedBy\":\"THIRD_PARTY\"}"), zones);
    }

    @Test
    @DisplayName("P4.4b: chủ tổ hợp tạo lớp cho khu tự vận hành; khu cho thuê → 403")
    void complexOwnerRunsClassesOfSelfOperatedZonesOnly() throws Exception {
        Partner complex = rootComplex("P44b");
        Partner own = branchOf(complex, "own");
        Partner leased = leasedZoneOf(complex);

        assertEquals(201, createClass(ownerUserOf(complex), own.getId()));
        assertEquals(403, createClass(ownerUserOf(complex), leased.getId()),
                "Khu cho thuê là của khách thuê — tổ hợp chỉ xem (P4.3).");
        assertEquals(400, createClass(ownerUserOf(complex), null), "Root ghi lớp phải chọn khu.");
    }

    @Test
    @DisplayName("P4.4c: ma trận của tổ hợp có dòng chính tổ hợp; trụ sở CENTER thì không")
    void complexMatrixKeepsTheVenueRow() throws Exception {
        Partner complex = rootComplex("P44c");
        branchOf(complex, "own");
        String complexMatrix = body(mockMvc.perform(get("/api/executive/branch-matrix")
                .header("Authorization", bearer(ownerUserOf(complex)))).andReturn());
        assertTrue(complexMatrix.contains("\"branchId\":" + complex.getId() + ","), complexMatrix);
        assertTrue(complexMatrix.contains("\"isRoot\":true"), complexMatrix);

        Partner center = rootCenter("P44c");
        branchOf(center, "branch");
        String centerMatrix = body(mockMvc.perform(get("/api/executive/branch-matrix")
                .header("Authorization", bearer(ownerUserOf(center)))).andReturn());
        assertTrue(!centerMatrix.contains("\"branchId\":" + center.getId() + ","),
                "Trụ sở CENTER chỉ quản lý chuỗi — không có dòng riêng (c7833d7).");
    }

    private int createClass(User as, Integer zoneId) throws Exception {
        var request = post("/api/partner/classes" + (zoneId == null ? "" : "?zoneId=" + zoneId))
                .header("Authorization", bearer(as))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"className\":\"Lop " + uid() + "\",\"capacity\":10,\"numberOfSessions\":8,\"courseId\":" + courseOf(partnerRepository.findByUserId(as.getId()).orElseThrow()) + "}");
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }
}
