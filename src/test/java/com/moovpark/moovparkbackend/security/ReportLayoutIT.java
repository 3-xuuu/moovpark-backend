package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md §3.7f (migration V68): layout học bạ dạng khối — vòng đời phiên bản, kiểm cấu trúc, xem thử PDF song ngữ.
 */
class ReportLayoutIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    private String layoutBody(String name, JsonNode layout) throws Exception {
        return JSON.writeValueAsString(JSON.createObjectNode().put("name", name).set("layout", layout));
    }

    private static String text(byte[] pdf) throws Exception {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    @Test
    @DisplayName("H3: layout — tạo nháp từ mẫu mặc định, sửa, công bố bất biến; bản mới công bố thay bản cũ (chỉ một bản đang dùng)")
    void versionLifecycle() throws Exception {
        Partner root = rootCenter("Layout" + uid());
        User owner = ownerUserOf(root);
        JsonNode starter = JSON.readTree(body(call(get("/api/report-layouts/default"), owner, null)));
        assertThat(starter.get("blocks").size()).isGreaterThan(3);

        MvcResult created = call(post("/api/report-layouts"), owner, layoutBody("Default card", starter));
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(201);
        int id = JSON.readTree(body(created)).get("id").asInt();

        assertThat(body(call(put("/api/report-layouts/" + id), owner, layoutBody("Default card",
                JSON.readTree("{\"page\":{\"size\":\"A3\"},\"blocks\":[{\"type\":\"HEADER\"}]}"))))).contains("LAYOUT_INVALID");
        assertThat(body(call(put("/api/report-layouts/" + id), owner, layoutBody("Default card",
                JSON.readTree("{\"blocks\":[{\"type\":\"HEADER\",\"colour\":\"red\"}]}"))))).as("typo is rejected, not ignored").contains("LAYOUT_INVALID");
        assertThat(body(call(put("/api/report-layouts/" + id), owner, layoutBody("Default card",
                JSON.readTree("{\"blocks\":[{\"type\":\"MAGIC\"}]}"))))).contains("Unknown block type");

        assertThat(call(post("/api/report-layouts/" + id + "/publish"), owner, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call(put("/api/report-layouts/" + id), owner, layoutBody("Changed", starter)).getResponse().getStatus())
                .as("published is immutable").isEqualTo(400);

        MvcResult next = call(post("/api/report-layouts/" + id + "/new-version"), owner, null);
        assertThat(next.getResponse().getStatus()).isEqualTo(201);
        int nextId = JSON.readTree(body(next)).get("id").asInt();
        assertThat(JSON.readTree(body(next)).get("version").asInt()).isEqualTo(2);
        assertThat(call(post("/api/report-layouts/" + nextId + "/publish"), owner, null).getResponse().getStatus()).isEqualTo(200);

        JsonNode all = JSON.readTree(body(call(get("/api/report-layouts"), owner, null)));
        assertThat(all.findValuesAsText("status")).containsExactlyInAnyOrder("ARCHIVED", "PUBLISHED");
    }

    @Test
    @DisplayName("H3: chỉ trung tâm mẹ soạn layout; giáo viên không vào được; trung tâm khác không thấy")
    void permissionsAndIsolation() throws Exception {
        Partner root = rootCenter("LayoutPerm" + uid());
        User owner = ownerUserOf(root);
        User teacher = teacherOf(root);
        User academic = staffOf(root, StaffRole.ACADEMIC);
        User stranger = ownerUserOf(rootCenter("LayoutStranger" + uid()));
        JsonNode starter = JSON.readTree(body(call(get("/api/report-layouts/default"), owner, null)));

        assertThat(call(post("/api/report-layouts"), teacher, layoutBody("x", starter)).getResponse().getStatus()).isEqualTo(403);
        MvcResult byAcademic = call(post("/api/report-layouts"), academic, layoutBody("By academic", starter));
        assertThat(byAcademic.getResponse().getStatus()).as(body(byAcademic)).isEqualTo(201);
        int id = JSON.readTree(body(byAcademic)).get("id").asInt();

        assertThat(call(get("/api/report-layouts/" + id), stranger, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(JSON.readTree(body(call(get("/api/report-layouts"), stranger, null)))).isEmpty();
        assertThat(call(post("/api/report-layouts/" + id + "/publish"), stranger, null).getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("H3: xem thử PDF song ngữ (Việt + Anh), có chữ Hán / Thái / Ả Rập; layout sai thì từ chối")
    void previewRendersBilingualAndMultiScript() throws Exception {
        Partner root = rootCenter("LayoutPreview" + uid());
        User owner = ownerUserOf(root);
        JsonNode starter = JSON.readTree(body(call(get("/api/report-layouts/default"), owner, null)));
        ((com.fasterxml.jackson.databind.node.ObjectNode) starter).set("locale",
                JSON.readTree("{\"primary\":\"vi\",\"secondary\":\"en\",\"mode\":\"STACKED\"}"));

        MvcResult bilingual = call(post("/api/report-layouts/preview"), owner, "{\"layout\":" + JSON.writeValueAsString(starter) + "}");
        assertThat(bilingual.getResponse().getStatus()).isEqualTo(200);
        String vi = text(bilingual.getResponse().getContentAsByteArray());
        // Tên học viên là tiêu đề của khung định danh (không còn dòng nhãn "Học viên"); nhãn song ngữ kiểm qua dòng ngày sinh.
        assertThat(vi).contains("Ngày sinh").contains("Date of birth").contains("Nguyen Van A");

        for (String lang : new String[]{"zh", "th", "ar"}) {
            ((com.fasterxml.jackson.databind.node.ObjectNode) starter).set("locale",
                    JSON.readTree("{\"primary\":\"" + lang + "\",\"secondary\":\"en\",\"mode\":\"INLINE\"}"));
            MvcResult res = call(post("/api/report-layouts/preview?lang=" + lang), owner, "{\"layout\":" + JSON.writeValueAsString(starter) + "}");
            assertThat(res.getResponse().getStatus()).as(lang).isEqualTo(200);
            assertThat(res.getResponse().getContentAsByteArray()).startsWith('%', 'P', 'D', 'F');
        }
        assertThat(call(post("/api/report-layouts/preview"), owner, "{\"layout\":{\"blocks\":[]}}").getResponse().getStatus()).isEqualTo(400);
    }
}
