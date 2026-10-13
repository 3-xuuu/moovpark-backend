package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.AssessmentFrameworkRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md H2 (migration V55): vòng đời khung đánh giá — soạn, kiểm, công bố bất biến, phiên bản mới, xem
 * trước, xuất / nhập; quyền theo vai trò và theo trung tâm.
 */
class AssessmentFrameworkIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired AssessmentFrameworkRepository frameworkRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;

    /** Khung IELTS rút gọn: 2 kỹ năng, điểm tổng làm tròn bước 0,5, xếp loại theo điểm tổng. */
    private static final String VALID = """
            {"scales":[{"code":"band","kind":"NUMERIC","direction":"HIGHER_IS_BETTER","min":0,"max":9,"step":0.5}],
             "rounding":{"mode":"HALF_UP","step":0.5,"stage":"FINAL_ONLY"},
             "items":[{"code":"overall","type":"GROUP","scale":"band","aggregation":"AVERAGE","children":[
                {"code":"reading","scale":"band"},{"code":"writing","scale":"band"}]}],
             "classifications":[{"code":"result","rules":[
                {"level":"advanced","when":{"op":"gte","args":[{"ref":"overall"},7]}},
                {"level":"basic","when":true}]}]}""";

    private static String body(String name, String definition) {
        return "{\"name\":\"" + name + "\"" + (definition == null ? "" : ",\"definition\":" + definition) + "}";
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        MockHttpServletRequestBuilder builder = request.header("Authorization", bearer(caller));
        if (json != null) builder = builder.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(builder).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return JSON.readTree(body(result));
    }

    private int create(Partner root, String name, String definition) throws Exception {
        MvcResult r = call(post("/api/assessment-frameworks"), ownerUserOf(root), body(name, definition));
        assertThat(r.getResponse().getStatus()).as(body(r)).isEqualTo(201);
        return json(r).get("id").asInt();
    }

    @Test
    @DisplayName("H2: tạo → sửa → kiểm → xem trước → công bố; bản đã công bố sửa / xoá 409; phiên bản mới công bố thì bản cũ ARCHIVED")
    void lifecycle() throws Exception {
        Partner root = rootCenter("FwLife");
        User owner = ownerUserOf(root);
        int id = create(root, "IELTS", null);

        MvcResult updated = call(put("/api/assessment-frameworks/" + id), owner, body("IELTS 2026", VALID));
        assertThat(updated.getResponse().getStatus()).as(body(updated)).isEqualTo(200);
        assertThat(json(updated).get("name").asText()).isEqualTo("IELTS 2026");

        MvcResult checked = call(post("/api/assessment-frameworks/" + id + "/validate"), owner, null);
        assertThat(json(checked).get("valid").asBoolean()).as(body(checked)).isTrue();

        MvcResult preview = call(post("/api/assessment-frameworks/" + id + "/preview"), owner, """
                {"entries":[{"item":"reading","score":7},{"item":"writing","score":6.5}]}""");
        assertThat(preview.getResponse().getStatus()).as(body(preview)).isEqualTo(200);
        JsonNode out = json(preview);
        assertThat(out.get("items").get("overall").get("score").decimalValue()).as("6,75 → 7").isEqualByComparingTo("7");
        assertThat(out.get("classifications").get("result").get("level").asText()).isEqualTo("advanced");

        MvcResult published = call(post("/api/assessment-frameworks/" + id + "/publish"), owner, null);
        assertThat(published.getResponse().getStatus()).as(body(published)).isEqualTo(200);
        assertThat(json(published).get("status").asText()).isEqualTo("PUBLISHED");
        assertThat(call(put("/api/assessment-frameworks/" + id), owner, body("changed", VALID)).getResponse().getStatus()).isEqualTo(409);
        assertThat(call(delete("/api/assessment-frameworks/" + id), owner, null).getResponse().getStatus()).isEqualTo(409);

        MvcResult v2 = call(post("/api/assessment-frameworks/" + id + "/new-version"), owner, null);
        assertThat(v2.getResponse().getStatus()).as(body(v2)).isEqualTo(201);
        int v2Id = json(v2).get("id").asInt();
        assertThat(json(v2).get("version").asInt()).isEqualTo(2);
        assertThat(json(v2).get("lineageId").asText()).isEqualTo(json(published).get("lineageId").asText());
        assertThat(json(v2).get("definition").get("items").get(0).get("code").asText()).as("sao nội dung").isEqualTo("overall");
        assertThat(call(post("/api/assessment-frameworks/" + id + "/new-version"), owner, null).getResponse().getStatus())
                .as("mỗi khung một bản nháp").isEqualTo(409);

        assertThat(call(post("/api/assessment-frameworks/" + v2Id + "/publish"), owner, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(frameworkRepository.findById(id).orElseThrow().getStatus().name()).isEqualTo("ARCHIVED");
        assertThat(frameworkRepository.findById(v2Id).orElseThrow().getStatus().name()).isEqualTo("PUBLISHED");

        int draft = create(root, "Scratch", null);
        assertThat(call(delete("/api/assessment-frameworks/" + draft), owner, null).getResponse().getStatus()).isEqualTo(204);
        assertThat(frameworkRepository.findById(draft)).isEmpty();
    }

    @Test
    @DisplayName("H2: khung sai không công bố được (400 FRAMEWORK_INVALID, vẫn là nháp); JSON sai kiểu bị từ chối khi lưu")
    void invalidFrameworksAreRefused() throws Exception {
        Partner root = rootCenter("FwInvalid");
        User owner = ownerUserOf(root);
        int id = create(root, "Broken", """
                {"scales":[],"items":[{"code":"x","scale":"missing"}]}""");

        MvcResult checked = call(post("/api/assessment-frameworks/" + id + "/validate"), owner, null);
        assertThat(json(checked).get("valid").asBoolean()).isFalse();
        assertThat(json(checked).get("issues").get(0).get("code").asText()).isEqualTo("UNKNOWN_SCALE");

        MvcResult publish = call(post("/api/assessment-frameworks/" + id + "/publish"), owner, null);
        assertThat(publish.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(publish)).contains("FRAMEWORK_INVALID");
        assertThat(frameworkRepository.findById(id).orElseThrow().isDraft()).isTrue();

        MvcResult malformed = call(put("/api/assessment-frameworks/" + id), owner,
                body("Broken", "{\"scales\":[{\"code\":\"s\",\"kind\":\"SIDEWAYS\"}]}"));
        assertThat(malformed.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(malformed)).contains("FRAMEWORK_MALFORMED");

        int cyclic = create(root, "Cyclic", """
                {"scales":[{"code":"s","kind":"NUMERIC","min":0,"max":10}],"items":[
                  {"code":"x","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"y"},1]}},
                  {"code":"y","type":"COMPUTED","scale":"s","expression":{"op":"add","args":[{"ref":"x"},1]}}]}""");
        MvcResult preview = call(post("/api/assessment-frameworks/" + cyclic + "/preview"), owner, "{\"entries\":[]}");
        assertThat(preview.getResponse().getStatus()).as("vòng tham chiếu là lỗi 400, không phải 500").isEqualTo(400);
        assertThat(call(post("/api/assessment-frameworks/" + cyclic + "/publish"), owner, null).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("H2: xuất rồi nhập lại ra khung giống hệt")
    void exportThenImportRoundTrips() throws Exception {
        Partner root = rootCenter("FwExport");
        User owner = ownerUserOf(root);
        int id = create(root, "Original", VALID);

        MvcResult exported = call(get("/api/assessment-frameworks/" + id + "/export"), owner, null);
        assertThat(exported.getResponse().getStatus()).isEqualTo(200);
        JsonNode export = json(exported);

        MvcResult imported = call(post("/api/assessment-frameworks"), owner,
                "{\"name\":\"Copy\",\"definition\":" + export.get("definition") + "}");
        assertThat(imported.getResponse().getStatus()).as(body(imported)).isEqualTo(201);
        assertThat(json(imported).get("definition")).isEqualTo(export.get("definition"));
        assertThat(json(imported).get("version").asInt()).isEqualTo(1);
        assertThat(json(imported).get("lineageId").asText()).as("nhập = khung mới").isNotEqualTo(json(exported).path("lineageId").asText());
    }

    @Test
    @DisplayName("H2: giáo viên và chi nhánh đọc được nhưng không soạn; lễ tân / phụ huynh bị chặn; chủ và học vụ soạn được")
    void rolesAndScopes() throws Exception {
        Partner root = rootCenter("FwRoles");
        Partner branch = branchOf(root, "b");
        int id = create(root, "Shared", VALID);
        User teacher = teacherOf(root);

        assertThat(call(get("/api/assessment-frameworks"), teacher, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call(get("/api/assessment-frameworks/" + id), teacher, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call(post("/api/assessment-frameworks"), teacher, body("x", null)).getResponse().getStatus()).isEqualTo(403);
        assertThat(call(put("/api/assessment-frameworks/" + id), teacher, body("x", VALID)).getResponse().getStatus()).isEqualTo(403);
        assertThat(call(post("/api/assessment-frameworks/" + id + "/publish"), teacher, null).getResponse().getStatus()).isEqualTo(403);

        User branchOwner = ownerUserOf(branch);
        assertThat(call(get("/api/assessment-frameworks/" + id), branchOwner, null).getResponse().getStatus())
                .as("chi nhánh đọc khung của trung tâm mẹ").isEqualTo(200);
        assertThat(call(post("/api/assessment-frameworks"), branchOwner, body("x", null)).getResponse().getStatus())
                .as("chi nhánh không tự dựng khung").isEqualTo(403);

        assertThat(call(get("/api/assessment-frameworks"), staffOf(root, StaffRole.RECEPTION), null).getResponse().getStatus()).isEqualTo(403);
        assertThat(call(get("/api/assessment-frameworks"), staffOf(root, StaffRole.SALES), null).getResponse().getStatus()).isEqualTo(403);
        assertThat(call(get("/api/assessment-frameworks"), parentOf(root), null).getResponse().getStatus()).isEqualTo(403);

        User academic = staffOf(root, StaffRole.ACADEMIC);
        assertThat(call(put("/api/assessment-frameworks/" + id), academic, body("By academic", VALID)).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("H2: trung tâm khác không thấy, không sửa, không công bố, không xem trước; khoá của trung tâm khác không gắn được")
    void tenantIsolation() throws Exception {
        Partner a = rootCenter("FwA");
        Partner b = rootCenter("FwB");
        int id = create(a, "A only", VALID);
        User strangerOwner = ownerUserOf(b);

        assertThat(call(get("/api/assessment-frameworks/" + id), strangerOwner, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(get("/api/assessment-frameworks/" + id + "/export"), strangerOwner, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(put("/api/assessment-frameworks/" + id), strangerOwner, body("hijack", VALID)).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(post("/api/assessment-frameworks/" + id + "/publish"), strangerOwner, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(post("/api/assessment-frameworks/" + id + "/preview"), strangerOwner, "{\"entries\":[]}").getResponse().getStatus()).isEqualTo(404);
        assertThat(call(post("/api/assessment-frameworks/" + id + "/new-version"), strangerOwner, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(call(delete("/api/assessment-frameworks/" + id), strangerOwner, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(json(call(get("/api/assessment-frameworks"), strangerOwner, null))).isEmpty();

        AcademicProgram program = programRepository.save(AcademicProgram.builder().partnerId(a.getId()).name("P" + uid()).build());
        Course foreignCourse = courseRepository.save(Course.builder().partnerId(a.getId()).programId(program.getId())
                .title("C" + uid()).level("L1").build());
        MvcResult cross = call(post("/api/assessment-frameworks"), strangerOwner,
                "{\"name\":\"x\",\"courseId\":" + foreignCourse.getId() + "}");
        assertThat(cross.getResponse().getStatus()).as("khoá của trung tâm A").isEqualTo(404);
        MvcResult own = call(post("/api/assessment-frameworks"), ownerUserOf(a),
                "{\"name\":\"for course\",\"courseId\":" + foreignCourse.getId() + "}");
        assertThat(own.getResponse().getStatus()).as(body(own)).isEqualTo(201);
        assertThat(json(own).get("courseId").asInt()).isEqualTo(foreignCourse.getId());
    }
}
