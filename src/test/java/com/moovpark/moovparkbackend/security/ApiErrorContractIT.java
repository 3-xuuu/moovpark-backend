package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retest production 16/11, phần J: đầu vào sai/không tồn tại phải ra 4xx đúng nghĩa, không phải 500.
 * Mỗi case một request, kiểm mã HTTP.
 */
class ApiErrorContractIT extends RoleAuditTestSupport {

    private int status(MockHttpServletRequestBuilder req, User caller) throws Exception {
        MvcResult res = mockMvc.perform(req.contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", bearer(caller))).andReturn();
        return res.getResponse().getStatus();
    }

    private User owner() {
        Partner root = rootCenter("EC" + uid());
        return userRepository.findById(root.getUserId()).orElseThrow();
    }

    @Test
    @DisplayName("J-296: testimonial thiếu tên/nội dung → 400; sửa/xoá id không có → 404")
    void testimonialErrors() throws Exception {
        User owner = owner();
        assertThat(status(MockMvcRequestBuilders.post("/api/testimonials").content("{}"), owner)).isEqualTo(400);
        assertThat(status(MockMvcRequestBuilders.put("/api/testimonials/999999999")
                .content("{\"content\":\"abcdefghijkl\"}"), owner)).isEqualTo(404);
        assertThat(status(MockMvcRequestBuilders.delete("/api/testimonials/999999999"), owner)).isEqualTo(404);
    }

    @Test
    @DisplayName("J-291: gán/gỡ giáo viên không tồn tại → 404")
    void teacherAssignmentUnknownTeacher() throws Exception {
        Partner root = rootCenter("TA" + uid());
        Partner branch = branchOf(root, "br");
        User zoneOwner = userRepository.findById(branch.getUserId()).orElseThrow();
        assertThat(status(MockMvcRequestBuilders.post("/api/partner/teacher-assignments/999999"), zoneOwner)).isEqualTo(404);
        assertThat(status(MockMvcRequestBuilders.delete("/api/partner/teacher-assignments/999999"), zoneOwner)).isEqualTo(404);
    }

    @Test
    @DisplayName("J-299: translation review không tồn tại → 404")
    void translationReviewUnknownId() throws Exception {
        User owner = owner();
        assertThat(status(MockMvcRequestBuilders.get("/api/translation-reviews/999999999"), owner)).isEqualTo(404);
    }

    @Test
    @DisplayName("J-170: đổi trạng thái phỏng vấn thiếu/sai status → 400")
    void interviewStatusValidation() throws Exception {
        User owner = owner();
        String url = "/api/partner/job-posts/1/interviews/1/status";
        assertThat(status(MockMvcRequestBuilders.patch(url).content("{}"), owner)).isEqualTo(400);
        assertThat(status(MockMvcRequestBuilders.patch(url).content("{\"status\":\"NOT_A_STATUS\"}"), owner)).isEqualTo(400);
    }

    @Test
    @DisplayName("J-112: phụ huynh nộp bài cho assignment không tồn tại → 404")
    void submitUnknownAssignment() throws Exception {
        Partner root = rootCenter("AS" + uid());
        User parentUser = parentOf(root);
        com.moovpark.moovparkbackend.models.Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        com.moovpark.moovparkbackend.models.Student student = studentOf(root, parent.getId());
        MvcResult res = mockMvc.perform(MockMvcRequestBuilders.multipart("/api/app/assignments/submissions")
                .param("assignmentId", "999999999")
                .param("studentId", String.valueOf(student.getId()))
                .param("parentId", String.valueOf(parent.getId()))
                .header("Authorization", bearer(parentUser))).andReturn();
        assertThat(res.getResponse().getStatus()).as(res.getResponse().getContentAsString()).isEqualTo(404);
    }

    @org.springframework.beans.factory.annotation.Autowired
    com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository keyRepository;

    @Test
    @DisplayName("J-183: danh sách và tra cứu thẻ chưa quét (firstScanAt null) → 200")
    void moovPassKeyListAndLookupWithUnscannedKey() throws Exception {
        Partner root = rootCenter("MP" + uid());
        User owner = userRepository.findById(root.getUserId()).orElseThrow();
        String code = "K" + uid();
        keyRepository.save(com.moovpark.moovparkbackend.models.MoovPassKey.builder()
                .partnerId(root.getId()).passCategory(2).passType(3).durationDays(30)
                .keyCode(code).generatedAt(java.time.LocalDateTime.now()).build());
        assertThat(status(MockMvcRequestBuilders.get("/api/moovpass/keys")
                .param("partnerId", String.valueOf(root.getId())), owner)).isEqualTo(200);
        assertThat(status(MockMvcRequestBuilders.get("/api/moovpass/keys/lookup")
                .param("keyCode", code), owner)).isEqualTo(200);
    }

    @Test
    @DisplayName("J-211: payroll sessions/pending với month sai định dạng → 400, đúng định dạng → 200")
    void payrollPendingMonthValidation() throws Exception {
        User owner = owner();
        assertThat(status(MockMvcRequestBuilders.get("/api/partner/payroll/sessions/pending")
                .param("month", "2026-13"), owner)).isEqualTo(400);
        assertThat(status(MockMvcRequestBuilders.get("/api/partner/payroll/sessions/pending")
                .param("month", "abc"), owner)).isEqualTo(400);
        assertThat(status(MockMvcRequestBuilders.get("/api/partner/payroll/sessions/pending")
                .param("month", "2026-11"), owner)).isEqualTo(200);
    }

    @Test
    @DisplayName("J-107: phụ huynh xem giáo viên của parentId khác → 403; rewards/run month sai → 400")
    void forParentIsolationAndRewardMonth() throws Exception {
        Partner root = rootCenter("FP" + uid());
        User parentUser = parentOf(root);
        User otherParent = parentOf(root);
        com.moovpark.moovparkbackend.models.Parent other = parentRepository.findAll().stream()
                .filter(p -> otherParent.getId().equals(p.getUserId())).findFirst().orElseThrow();
        assertThat(status(MockMvcRequestBuilders.get("/api/app/teachers/for-parent")
                .param("parentId", String.valueOf(other.getId()))
                .param("partnerId", String.valueOf(root.getId()))
                .param("fromDate", "2026-11-01").param("toDate", "2026-11-30"), parentUser)).isEqualTo(403);

        User owner = userRepository.findById(root.getUserId()).orElseThrow();
        assertThat(status(MockMvcRequestBuilders.post("/api/partner/points/rewards/run")
                .param("month", "not-a-month"), owner)).isEqualTo(400);
    }

    @Test
    @DisplayName("TC-J-122: bài blog không tồn tại → 404")
    void unknownBlogSlug() throws Exception {
        Partner root = rootCenter("BL" + uid());
        assertThat(mockMvc.perform(MockMvcRequestBuilders.get("/api/public/blog/" + root.getId() + "/khong-co"))
                .andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("TC-I-01: JWT không ký → 401, không phải 500")
    void unsignedTokenIsUnauthorized() throws Exception {
        String unsigned = "Bearer eyJhbGciOiJub25lIn0.eyJzdWIiOiJ4In0.";
        for (String url : new String[] {"/api/partner/students", "/api/public/talent/fee-rate"}) {
            assertThat(mockMvc.perform(MockMvcRequestBuilders.get(url).header("Authorization", unsigned))
                    .andReturn().getResponse().getStatus()).as(url).isEqualTo(401);
        }
    }
}
