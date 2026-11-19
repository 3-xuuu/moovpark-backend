package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterRequest;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.services.PartnerService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P4.7 (docs/ROLE_FUNCTION_MAP.md §11.8) — CENTER một cơ sở: tạo CENTER là có ngay chi nhánh đầu
 * tiên (không tài khoản riêng); CENTER cũ được V16 backfill; chủ chuỗi vận hành chi nhánh qua bộ
 * chọn chi nhánh.
 */
class P47CenterFirstBranchIT extends RoleAuditTestSupport {

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    private Integer courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build()).getId();
    }

    private static final String V16 = "db/migration/V16__center_first_branch.sql";

    @Autowired PartnerService partnerService;
    @Autowired JdbcTemplate jdbc;

    @Test
    @DisplayName("P4.7a: tạo CENTER Hyper là có chi nhánh đầu tiên — không login, trụ sở trả lương")
    void newCenterGetsItsFirstBranch() {
        String email = "p47a-" + uid() + "@test.local";
        var result = partnerService.createCenter(new RegisterRequest(
                "Trung tâm P47a", null, email, "0900000047", null, "CENTER", null,
                null, null, null, null, null, null, "VN", null, null, null));

        List<Partner> branches = partnerRepository.findByParentId(result.partnerId());
        assertThat(branches).hasSize(1);
        Partner branch = branches.get(0);
        assertThat(branch.getName()).isEqualTo("Trung tâm P47a");
        assertThat(branch.getType()).isEqualTo(PartnerType.PARTNER);
        assertThat(branch.getUserId()).as("Chi nhánh đầu tiên không có tài khoản riêng").isNull();
        assertThat(branch.getEmail()).isNull();
        assertThat(branch.getOperatedBy()).isEqualTo(OperatedBy.ROOT);
        assertThat(branch.getDelegatedCapabilities())
                .containsExactlyInAnyOrderElementsOf(DelegatedCapability.firstBranchDefaults())
                .doesNotContain(DelegatedCapability.PREPARE_BRANCH_PAYROLL);
    }

    @Test
    @DisplayName("P4.7b: V16 tạo chi nhánh cho CENTER chưa có node con, bỏ qua CENTER đã có, chạy lại không trùng")
    void v16BackfillsCentersWithoutBranches() {
        transactionTemplate.executeWithoutResult(status -> {
            status.setRollbackOnly(); // V16 chạm mọi CENTER trong DB test — không để lại gì.
            Partner lonely = rootCenter("P47b-lonely");
            Partner chain = rootCenter("P47b-chain");
            branchOf(chain, "existing");
            partnerRepository.flush();

            runV16();
            runV16();

            List<Partner> backfilled = partnerRepository.findByParentId(lonely.getId());
            assertThat(backfilled).hasSize(1);
            assertThat(backfilled.get(0).getName()).isEqualTo(lonely.getName());
            assertThat(backfilled.get(0).getUserId()).isNull();
            assertThat(backfilled.get(0).getDelegatedCapabilities())
                    .as("V16 phải ghi đúng DelegatedCapability.firstBranchDefaults()")
                    .containsExactlyInAnyOrderElementsOf(DelegatedCapability.firstBranchDefaults());
            assertThat(partnerRepository.findByParentId(chain.getId())).hasSize(1);
        });
    }

    @Test
    @DisplayName("P4.7c: chủ CENTER ghi lớp cho chi nhánh qua bộ chọn; không chọn chi nhánh → 400")
    void centerOwnerRunsClassesThroughTheBranchPicker() throws Exception {
        Partner center = rootCenter("P47c");
        Partner branch = branchOf(center, "first");

        assertEquals(201, createClass(center, branch.getId()));
        assertEquals(400, createClass(center, null), "Trụ sở không vận hành lớp — phải chọn chi nhánh.");
    }

    private void runV16() {
        jdbc.execute((ConnectionCallback<Void>) con -> {
            ScriptUtils.executeSqlScript(con, new ClassPathResource(V16));
            return null;
        });
    }

    private int createClass(Partner root, Integer zoneId) throws Exception {
        var request = post("/api/partner/classes" + (zoneId == null ? "" : "?zoneId=" + zoneId))
                .header("Authorization", bearer(ownerUserOf(root)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"className\":\"Lop " + uid() + "\",\"capacity\":10,\"numberOfSessions\":8,\"courseId\":" + courseOf(root) + "}");
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }
}
