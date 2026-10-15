package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L5 (migration V74): chiến dịch mời quay lại. Chỉ cựu học viên mà phụ huynh đã đồng ý nhận tin,
 * có tài khoản app và chưa nhận chiến dịch nào trong 30 ngày mới nhận được tin.
 */
class WinbackIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "/api/partner/enrollments/winback";

    @Autowired com.moovpark.moovparkbackend.services.WinbackService winbackService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private record Family(User parentUser, Parent parent, Student child) {}

    private final class Setup {
        final Partner root = rootCenter("WB" + uid());
        final User owner = ownerUserOf(root);
        final ClassEntity clazz = classOf(root);
        /** Rút lớp 3 tháng trước, phụ huynh đã đồng ý. */
        final Family withdrawnConsented = family(true, true);
        /** Hoàn thành lớp 2 tháng trước, phụ huynh đã đồng ý. */
        final Family completedConsented = family(true, true);
        /** Rút lớp 3 tháng trước, phụ huynh CHƯA đồng ý. */
        final Family withdrawnNoConsent = family(false, true);
        /** Phụ huynh đồng ý nhưng chưa có tài khoản app. */
        final Family withdrawnNoApp = family(true, false);
        /** Còn đang học, không phải cựu học viên. */
        final Family studying = family(true, true);
        /** Rút lớp 10 tháng trước — ngoài khoảng 1–6 tháng. */
        final Family tooOld = family(true, true);

        Setup() {
            withdrawn(withdrawnConsented.child(), 3);
            withdrawn(withdrawnNoConsent.child(), 3);
            withdrawn(withdrawnNoApp.child(), 3);
            withdrawn(tooOld.child(), 10);
            enrollStudent(studying.child(), clazz);
            enrollStudent(completedConsented.child(), clazz);
            jdbc.update("UPDATE student_classes SET completion_result = 'COMPLETED', completed_at = ? WHERE student_id = ? AND class_id = ?",
                    java.sql.Timestamp.valueOf(LocalDateTime.now().minusMonths(2)), completedConsented.child().getId(), clazz.getId());
        }

        private Family family(boolean consent, boolean hasApp) {
            User parentUser = parentOf(root);
            Parent parent = parentRepository.findAll().stream()
                    .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
            if (!hasApp) {
                jdbc.update("UPDATE parents SET user_id = NULL WHERE id = ?", parent.getId());
            }
            if (consent) winbackService.setConsent(parent.getId(), true, "APP");
            return new Family(parentUser, parent, studentOf(root, parent.getId()));
        }

        private void withdrawn(Student student, int monthsAgo) {
            enrollStudent(student, clazz);
            jdbc.update("UPDATE student_classes SET status = 'WITHDRAWN', end_date = ? WHERE student_id = ? AND class_id = ?",
                    java.sql.Date.valueOf(LocalDate.now().minusMonths(monthsAgo)), student.getId(), clazz.getId());
        }
    }

    private MvcResult call(MockHttpServletRequestBuilder req, User caller, String json) throws Exception {
        req.header("Authorization", bearer(caller));
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(req).andReturn();
    }

    private static final String AUDIENCE = "{\"endedFromMonthsAgo\":1,\"endedToMonthsAgo\":6}";
    private static final String CAMPAIGN = "{\"name\":\"Spring comeback\",\"audience\":" + AUDIENCE + ",\"messages\":{"
            + "\"en\":{\"title\":\"We miss {studentName}\",\"body\":\"Come back, {parentName}: new classes open soon.\"}}}";

    @Test
    @DisplayName("L5: xem trước chỉ đếm phụ huynh gửi được và nói rõ vì sao những người còn lại không gửi được")
    void previewSeparatesReachableFromUnreachable() throws Exception {
        Setup s = new Setup();

        MvcResult res = call(post(BASE + "/audience-preview"), s.owner, AUDIENCE);
        assertThat(res.getResponse().getStatus()).as(body(res)).isEqualTo(200);
        JsonNode preview = JSON.readTree(body(res));

        assertThat(preview.get("reachable").asInt()).isEqualTo(2);
        assertThat(preview.get("withoutConsent").asInt()).isEqualTo(1);
        assertThat(preview.get("withoutApp").asInt()).isEqualTo(1);
        assertThat(preview.get("recentlyContacted").asInt()).isZero();
        java.util.Set<Integer> sample = new java.util.HashSet<>();
        preview.get("sample").forEach(c -> sample.add(c.get("studentId").asInt()));
        assertThat(sample).containsExactlyInAnyOrder(s.withdrawnConsented.child().getId(), s.completedConsented.child().getId());
    }

    @Test
    @DisplayName("L5: gửi một lần; người nhận nhận đúng tin theo ngôn ngữ; gửi lại bị chặn; 30 ngày chưa nhận chiến dịch khác")
    void sendReachesOnlyReachableParentsOnceAndStartsTheCooldown() throws Exception {
        Setup s = new Setup();
        MvcResult created = call(post(BASE + "/campaigns"), s.owner, CAMPAIGN);
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(201);
        int id = JSON.readTree(body(created)).get("id").asInt();

        MvcResult sent = call(post(BASE + "/campaigns/" + id + "/send"), s.owner, null);
        assertThat(sent.getResponse().getStatus()).as(body(sent)).isEqualTo(200);
        JsonNode result = JSON.readTree(body(sent));
        assertThat(result.get("sent").asInt()).isEqualTo(2);
        assertThat(result.at("/campaign/status").asText()).isEqualTo("SENT");
        assertThat(result.at("/campaign/recipientCount").asInt()).isEqualTo(2);

        java.util.Set<Integer> families = new java.util.HashSet<>();
        for (Family f : java.util.List.of(s.withdrawnConsented, s.completedConsented, s.withdrawnNoConsent, s.withdrawnNoApp,
                s.studying, s.tooOld)) {
            families.add(f.parentUser().getId());
        }
        var received = notificationRepository.findAll().stream()
                .filter(n -> n.getRecipientUserId() != null && families.contains(n.getRecipientUserId()))
                .filter(n -> n.getTitle() != null && n.getTitle().startsWith("We miss"))
                .toList();
        assertThat(received).extracting(n -> n.getRecipientUserId())
                .containsExactlyInAnyOrder(s.withdrawnConsented.parentUser().getId(), s.completedConsented.parentUser().getId());
        assertThat(received).extracting(n -> n.getTitle())
                .contains("We miss " + s.withdrawnConsented.child().getFullName());

        assertThat(call(post(BASE + "/campaigns/" + id + "/send"), s.owner, null).getResponse().getStatus())
                .as("a campaign is sent once").isEqualTo(400);
        assertThat(call(put(BASE + "/campaigns/" + id), s.owner, CAMPAIGN).getResponse().getStatus())
                .as("a sent campaign is frozen").isEqualTo(400);

        JsonNode again = JSON.readTree(body(call(post(BASE + "/audience-preview"), s.owner, AUDIENCE)));
        assertThat(again.get("reachable").asInt()).isZero();
        assertThat(again.get("recentlyContacted").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("L5: đơn của cựu học viên được xác nhận sau chiến dịch → chiến dịch ghi nhận quay lại")
    void aRecipientWhoEnrolsAgainIsCountedAsReturned() throws Exception {
        Setup s = new Setup();
        int id = JSON.readTree(body(call(post(BASE + "/campaigns"), s.owner, CAMPAIGN))).get("id").asInt();
        call(post(BASE + "/campaigns/" + id + "/send"), s.owner, null);

        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .studentId(s.withdrawnConsented.child().getId()).classId(s.clazz.getId())
                .parentId(s.withdrawnConsented.parent().getId()).partnerId(s.root.getId())
                .status(RegistrationStatus.CONFIRMED).requestedAt(LocalDateTime.now()).build());
        winbackService.markReturned(s.withdrawnConsented.child().getId(), registration.getId());
        // Học viên không thuộc chiến dịch nào thì không có gì để ghi.
        winbackService.markReturned(s.tooOld.child().getId(), registration.getId());

        JsonNode campaigns = JSON.readTree(body(call(get(BASE + "/campaigns"), s.owner, null)));
        assertThat(campaigns).hasSize(1);
        assertThat(campaigns.get(0).get("returnedCount").asInt()).isEqualTo(1);
        assertThat(campaigns.get(0).get("recipientCount").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("L5: bản nháp sửa và xoá được; khoảng thời gian sai và chi nhánh bị từ chối; trung tâm khác không thấy")
    void draftsAreEditableAndTheEndpointsAreOwnerOnlyAndTenantScoped() throws Exception {
        Setup s = new Setup();
        int id = JSON.readTree(body(call(post(BASE + "/campaigns"), s.owner, CAMPAIGN))).get("id").asInt();

        String edited = CAMPAIGN.replace("Spring comeback", "Autumn comeback");
        assertThat(JSON.readTree(body(call(put(BASE + "/campaigns/" + id), s.owner, edited))).get("name").asText())
                .isEqualTo("Autumn comeback");

        String reversed = CAMPAIGN.replace("\"endedFromMonthsAgo\":1,\"endedToMonthsAgo\":6", "\"endedFromMonthsAgo\":6,\"endedToMonthsAgo\":1");
        assertThat(call(post(BASE + "/campaigns"), s.owner, reversed).getResponse().getStatus()).isEqualTo(400);

        User stranger = ownerUserOf(rootCenter("Other" + uid()));
        assertThat(call(post(BASE + "/campaigns/" + id + "/send"), stranger, null).getResponse().getStatus()).isEqualTo(404);
        assertThat(JSON.readTree(body(call(get(BASE + "/campaigns"), stranger, null)))).isEmpty();

        Partner branch = branchOf(s.root, "Branch");
        User branchOwner = ownerUserOf(branch);
        assertThat(call(get(BASE + "/campaigns"), branchOwner, null).getResponse().getStatus()).isEqualTo(403);

        assertThat(call(delete(BASE + "/campaigns/" + id), s.owner, null).getResponse().getStatus()).isEqualTo(204);
        assertThat(JSON.readTree(body(call(get(BASE + "/campaigns"), s.owner, null)))).isEmpty();
    }

    @Test
    @DisplayName("L5: phụ huynh bật / tắt đồng ý nhận tin trên app; nhân viên ghi nhận hộ chỉ trong trung tâm của mình")
    void consentCanBeGivenByTheParentOrRecordedByStaff() throws Exception {
        Setup s = new Setup();
        Family family = s.withdrawnNoConsent;

        assertThat(JSON.readTree(body(call(get("/api/app/marketing-consent"), family.parentUser(), null))).get("consent").asBoolean()).isFalse();
        JsonNode on = JSON.readTree(body(call(put("/api/app/marketing-consent"), family.parentUser(), "{\"consent\":true}")));
        assertThat(on.get("consent").asBoolean()).isTrue();
        assertThat(on.get("source").asText()).isEqualTo("APP");
        assertThat(JSON.readTree(body(call(put("/api/app/marketing-consent"), family.parentUser(), "{\"consent\":false}")))
                .get("consent").asBoolean()).isFalse();

        JsonNode staff = JSON.readTree(body(call(put(BASE + "/parents/" + family.parent().getId() + "/consent"), s.owner, "{\"consent\":true}")));
        assertThat(staff.get("consent").asBoolean()).isTrue();
        assertThat(staff.get("source").asText()).isEqualTo("STAFF");

        User stranger = ownerUserOf(rootCenter("Other" + uid()));
        assertThat(call(put(BASE + "/parents/" + family.parent().getId() + "/consent"), stranger, "{\"consent\":true}")
                .getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("L5: nhân viên tạo học viên tại quầy có thể ghi nhận đồng ý nhận tin và đọc lại trên chi tiết học viên")
    void studentCreationRecordsMarketingConsent() throws Exception {
        Setup s = new Setup();
        Family family = s.withdrawnNoConsent;
        Partner branch = branchOf(s.root, "consent");
        String name = "Consent " + uid();
        String request = "{\"fullName\":\"" + name + "\",\"parentId\":" + family.parent().getId()
                + ",\"branchId\":" + branch.getId() + ",\"marketingConsent\":true}";

        MvcResult created = call(post("/api/partner/students"), s.owner, request);
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(201);

        Parent refreshed = parentRepository.findById(family.parent().getId()).orElseThrow();
        assertThat(refreshed.isMarketingConsent()).isTrue();
        assertThat(refreshed.getMarketingConsentSource()).isEqualTo("STAFF");

        Student student = studentRepository.findAll().stream()
                .filter(candidate -> name.equals(candidate.getFullName()))
                .findFirst().orElseThrow();
        JsonNode detail = JSON.readTree(body(call(get("/api/partner/students/" + student.getId()), s.owner, null)));
        assertThat(detail.get("parentMarketingConsent").asBoolean()).isTrue();

        JsonNode audience = JSON.readTree(body(call(post(BASE + "/audience-preview"), s.owner, AUDIENCE)));
        assertThat(audience.get("reachable").asInt()).isEqualTo(3);
        java.util.Set<Integer> sample = new java.util.HashSet<>();
        audience.get("sample").forEach(candidate -> sample.add(candidate.get("studentId").asInt()));
        assertThat(sample).contains(family.child().getId());
    }
}
