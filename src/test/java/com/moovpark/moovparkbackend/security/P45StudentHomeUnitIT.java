package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P4.5 (docs/ROLE_FUNCTION_MAP.md §11.7) — học viên của cây CENTER luôn có chi nhánh nhà: chuỗi
 * một chi nhánh thì gán luôn, nhiều chi nhánh thì trụ sở phải chọn.
 */
class P45StudentHomeUnitIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P4.5a: chuỗi một chi nhánh — trụ sở tạo học viên không chọn chi nhánh → gán chi nhánh đó")
    void singleBranchCenterAssignsTheOnlyBranch() throws Exception {
        Partner center = rootCenter("P45a");
        Partner branch = branchOf(center, "only");

        int status = createStudent(center, null);

        assertThat(status).isBetween(200, 299);
        assertThat(studentsOf(center)).singleElement()
                .extracting(Student::getBranchId).isEqualTo(branch.getId());
    }

    @Test
    @DisplayName("P4.5b: chuỗi nhiều chi nhánh — không chọn → 400; chọn → đúng chi nhánh")
    void multiBranchCenterMustChoose() throws Exception {
        Partner center = rootCenter("P45b");
        branchOf(center, "one");
        Partner two = branchOf(center, "two");

        assertThat(createStudent(center, null)).isEqualTo(400);
        assertThat(createStudent(center, two.getId())).isBetween(200, 299);
        assertThat(studentsOf(center)).singleElement()
                .extracting(Student::getBranchId).isEqualTo(two.getId());
    }

    private List<Student> studentsOf(Partner root) {
        return studentRepository.findAll().stream()
                .filter(s -> root.getId().equals(s.getRootTenantId()))
                .toList();
    }

    private int createStudent(Partner root, Integer branchId) throws Exception {
        Integer parentUserId = parentOf(root).getId();
        Integer parentId = parentRepository.findAll().stream()
                .filter(p -> parentUserId.equals(p.getUserId()))
                .map(Parent::getId).findFirst().orElseThrow();
        String body = "{\"fullName\":\"Be " + uid() + "\",\"parentId\":" + parentId
                + (branchId == null ? "" : ",\"branchId\":" + branchId) + "}";
        return mockMvc.perform(post("/api/partner/students")
                        .header("Authorization", bearer(ownerUserOf(root)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse().getStatus();
    }
}
