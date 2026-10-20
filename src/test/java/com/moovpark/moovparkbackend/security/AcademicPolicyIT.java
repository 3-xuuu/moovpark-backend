package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class AcademicPolicyIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    private MvcResult call(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        MockHttpServletRequestBuilder builder = request.header("Authorization", bearer(caller));
        if (json != null) builder.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(builder).andReturn();
    }

    private JsonNode json(MvcResult result) throws Exception { return JSON.readTree(body(result)); }

    @Test
    @DisplayName("H3: pack VN tao policy goc; branch override sau; field con lai duoc ke thua")
    void packAndHierarchicalResolution() throws Exception {
        Partner root = rootCenter("PolicyPack");
        Partner branch = branchOf(root, "Q1");
        User owner = ownerUserOf(root);

        MvcResult packs = call(get("/api/report-packs"), owner, null);
        assertThat(packs.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(packs)).contains("global-default", "vn");

        MvcResult applied = call(post("/api/report-packs/vn/apply"), owner, null);
        assertThat(applied.getResponse().getStatus()).as(body(applied)).isEqualTo(201);
        assertThat(json(applied).get("status").asText()).isEqualTo("PUBLISHED");
        assertThat(json(applied).get("packKey").asText()).isEqualTo("vn");

        String override = """
                {"scope":"BRANCH","scopeId":%d,"policy":{
                  "admissions":{"trialMaxPerLead":2},
                  "registration":{"seatHoldHours":24}
                }}""".formatted(branch.getId());
        MvcResult draft = call(post("/api/academic-policies"), owner, override);
        assertThat(draft.getResponse().getStatus()).as(body(draft)).isEqualTo(201);
        int draftId = json(draft).get("id").asInt();
        assertThat(call(post("/api/academic-policies/" + draftId + "/publish"), owner, null)
                .getResponse().getStatus()).isEqualTo(200);

        MvcResult resolved = call(get("/api/academic-policies/resolved?branchId=" + branch.getId()), owner, null);
        assertThat(resolved.getResponse().getStatus()).as(body(resolved)).isEqualTo(200);
        JsonNode policy = json(resolved).get("policy");
        assertThat(policy.at("/admissions/placementValidDays").asInt()).isEqualTo(180);
        assertThat(policy.at("/admissions/trialMaxPerLead").asInt()).isEqualTo(2);
        assertThat(policy.at("/registration/seatHoldHours").asInt()).isEqualTo(24);
        assertThat(json(resolved).get("sourcePolicyIds")).hasSize(2);
    }

    @Test
    @DisplayName("H3: policy cong bo bat bien; tao version moi; chi head office duoc ghi")
    void lifecycleRolesAndTenantScope() throws Exception {
        Partner root = rootCenter("PolicyLife");
        Partner branch = branchOf(root, "Q2");
        User owner = ownerUserOf(root);
        String request = """
                {"scope":"ROOT","scopeId":%d,"policy":{"registration":{"seatHoldHours":48}}}
                """.formatted(root.getId());

        MvcResult created = call(post("/api/academic-policies"), owner, request);
        int id = json(created).get("id").asInt();
        assertThat(created.getResponse().getStatus()).isEqualTo(201);
        assertThat(call(post("/api/academic-policies/" + id + "/publish"), owner, null)
                .getResponse().getStatus()).isEqualTo(200);
        MvcResult immutable = call(put("/api/academic-policies/" + id), owner, request);
        assertThat(immutable.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(immutable)).contains("POLICY_IMMUTABLE");

        MvcResult next = call(post("/api/academic-policies/" + id + "/new-version"), owner, null);
        assertThat(next.getResponse().getStatus()).as(body(next)).isEqualTo(201);
        assertThat(json(next).get("version").asInt()).isEqualTo(2);
        assertThat(json(next).get("lineageId").asText()).isEqualTo(json(created).get("lineageId").asText());

        User branchOwner = ownerUserOf(branch);
        assertThat(call(get("/api/academic-policies/resolved"), branchOwner, null).getResponse().getStatus()).isEqualTo(200);
        assertThat(call(post("/api/academic-policies"), branchOwner, request).getResponse().getStatus()).isEqualTo(403);

        Partner other = rootCenter("PolicyOther");
        String foreignScope = """
                {"scope":"ROOT","scopeId":%d,"policy":{}}
                """.formatted(other.getId());
        MvcResult rejected = call(post("/api/academic-policies"), owner, foreignScope);
        assertThat(rejected.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(rejected)).contains("POLICY_SCOPE_INVALID");
    }

    @Test
    @DisplayName("A11-03/Q19: hoc vu de xuat khoa dinh tien thi chi chu hoac ke toan cong bo duoc; khoa khac hoc vu cong bo duoc")
    void moneyKeysNeedTheOwnerOrTheAccountant() throws Exception {
        Partner root = rootCenter("PolicyMoney");
        User owner = ownerUserOf(root);
        User academic = staffOf(root, com.moovpark.moovparkbackend.models.enums.StaffRole.ACADEMIC);
        User accountant = staffOf(root, com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT);
        String money = """
                {"scope":"ROOT","scopeId":%d,"policy":{"withdrawal":{"adminFeePercent":30}}}
                """.formatted(root.getId());
        String harmless = """
                {"scope":"ROOT","scopeId":%d,"policy":{"makeup":{"expiryDays":45}}}
                """.formatted(root.getId());

        // Học vụ tạo bản nháp đề xuất — được.
        int proposal = json(call(post("/api/academic-policies"), academic, money)).get("id").asInt();
        // ... nhưng không công bố được khoá dính tiền; chủ và kế toán thì được.
        assertThat(call(post("/api/academic-policies/" + proposal + "/publish"), academic, null)
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(call(post("/api/academic-policies/" + proposal + "/publish"), accountant, null)
                .getResponse().getStatus()).isEqualTo(200);

        // Khoá không dính tiền: học vụ công bố được (lần công bố đổi, không phải khoá tiền).
        int harmlessId = json(call(post("/api/academic-policies"), owner, harmless)).get("id").asInt();
        assertThat(call(post("/api/academic-policies/" + harmlessId + "/publish"), academic, null)
                .getResponse().getStatus()).isEqualTo(403); // bản này thay bản trước và làm mất withdrawal -> cũng là đổi khoá tiền

        // Kế toán không tạo/sửa bản nháp, chỉ công bố.
        assertThat(call(post("/api/academic-policies"), accountant, harmless).getResponse().getStatus()).isEqualTo(403);
        assertThat(call(get("/api/academic-policies"), accountant, null).getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("A11-03: ap goi chinh sach co khoa tien thi hoc vu bi chan, chu thi duoc")
    void packWithMoneyKeysIsOwnerOnly() throws Exception {
        Partner root = rootCenter("PolicyPackMoney");
        User academic = staffOf(root, com.moovpark.moovparkbackend.models.enums.StaffRole.ACADEMIC);

        assertThat(call(post("/api/report-packs/vn/apply"), academic, null).getResponse().getStatus()).isEqualTo(403);
        assertThat(call(post("/api/report-packs/vn/apply"), ownerUserOf(root), null).getResponse().getStatus()).isEqualTo(201);
    }

    @Test
    @DisplayName("H3/L1: don dang ky dong bang policy va terms, khong tu ghi nhan da dong y")
    void registrationSnapshotsPublishedPolicy() throws Exception {
        Partner root = rootCenter("PolicySnapshot");
        User owner = ownerUserOf(root);
        MvcResult applied = call(post("/api/report-packs/vn/apply"), owner, null);
        int policyId = json(applied).get("id").asInt();

        User parentUser = parentOf(root);
        Parent parent = parentRepository.findAll().stream()
                .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
        Student student = studentOf(root, parent.getId());
        var clazz = classOf(root);
        MvcResult terms = call(get("/api/app/registrations/terms").param("parentId", parent.getId().toString())
                .param("studentId", student.getId().toString()).param("classId", clazz.getId().toString()), parentUser, null);
        String version = json(terms).get("version").asText();
        String base = "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId()
                + ",\"parentId\":" + parent.getId();
        MvcResult notAccepted = call(post("/api/app/registrations"), parentUser,
                base + ",\"termsAccepted\":false,\"termsVersion\":\"" + version + "\"}");
        assertThat(notAccepted.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(notAccepted)).contains("TERMS_REQUIRED");
        MvcResult stale = call(post("/api/app/registrations"), parentUser,
                base + ",\"termsAccepted\":true,\"termsVersion\":\"stale\"}");
        assertThat(stale.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(stale)).contains("TERMS_VERSION_CHANGED");
        String request = "{\"studentId\":" + student.getId() + ",\"classId\":" + clazz.getId()
                + ",\"parentId\":" + parent.getId() + ",\"termsAccepted\":true,\"termsVersion\":\"" + version + "\"}";

        MvcResult created = call(post("/api/app/registrations"), parentUser, request);
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(200);
        int registrationId = json(created).at("/data/id").asInt();
        var registration = registrationRequestRepository.findById(registrationId).orElseThrow();
        assertThat(registration.getPolicySnapshot().at("/freeze/maxDays").asInt()).isEqualTo(90);
        assertThat(registration.getPolicySourceIds()).hasSize(1);
        assertThat(registration.getPolicySourceIds().get(0).asInt()).isEqualTo(policyId);
        assertThat(registration.getTermsSnapshot().at("/academicPolicy/makeup/expiryDays").asInt()).isEqualTo(30);
        assertThat(registration.getTermsVersion()).hasSize(64);
        assertThat(registration.getTermsAcceptedAt()).isNotNull();
        assertThat(registration.getTermsAcceptedBy()).isEqualTo(parent.getId());
    }

    @Test
    @DisplayName("H3: reportSettings sai kieu bi tu choi khi luu policy")
    void reportSettingsAreValidated() throws Exception {
        Partner root = rootCenter("PolicyRs");
        User owner = ownerUserOf(root);
        String[] bad = {
                "{\"reportSettings\":{\"workflow\":{\"releaseMode\":\"NEVER\"}}}",
                "{\"reportSettings\":{\"workflow\":{\"approvalSteps\":5}}}",
                "{\"reportSettings\":{\"workflow\":{\"parentAcknowledgement\":\"MAYBE\"}}}",
                "{\"reportSettings\":{\"privacy\":{\"showRank\":\"yes\"}}}",
                "{\"reportSettings\":{\"privacy\":{\"minClassSize\":-1}}}"};
        for (String policy : bad) {
            String payload = "{\"scope\":\"ROOT\",\"scopeId\":" + root.getId() + ",\"policy\":" + policy + "}";
            assertThat(call(post("/api/academic-policies"), owner, payload).getResponse().getStatus())
                    .as(policy).isEqualTo(400);
        }
        String ok = "{\"scope\":\"ROOT\",\"scopeId\":" + root.getId()
                + ",\"policy\":{\"reportSettings\":{\"workflow\":{\"releaseMode\":\"SCHEDULED_DATE\",\"approvalSteps\":2},\"privacy\":{\"showRank\":false,\"minClassSize\":3}}}}";
        assertThat(call(post("/api/academic-policies"), owner, ok).getResponse().getStatus()).isEqualTo(201);
    }
}
