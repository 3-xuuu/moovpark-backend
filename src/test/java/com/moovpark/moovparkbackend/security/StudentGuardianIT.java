package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.GuardianAccessService;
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
 * A9-02 / C5 (migration V91): người giám hộ phụ có tài khoản riêng — mặc định xem + nhận tin, đón và đóng tiền do người chính cấp,
 * nhân viên đặt hạn chế pháp lý, người giám hộ phụ không xuất được dữ liệu của con.
 */
class StudentGuardianIT extends RoleAuditTestSupport {

    @Autowired GuardianAccessService guardians;

    private final class Setup {
        final Partner root = rootCenter("GD" + uid());
        final User primaryUser = parentOf(root);
        final Parent primary = parentOf(primaryUser);
        final User guardianUser = parentOf(root);
        final Parent guardian = parentOf(guardianUser);
        final Student child;
        final String guardianPhone = "09" + System.nanoTime() % 100000000;

        Setup() {
            child = studentOf(root, primary.getId());
            guardian.setPhone(guardianPhone);
            parentRepository.save(guardian);
        }

        String phoneJson(String extra) {
            return "{\"phone\":\"" + guardianPhone + "\",\"relationship\":\"GRANDMOTHER\"" + extra + "}";
        }
    }

    private Parent parentOf(User user) {
        return parentRepository.findAll().stream().filter(p -> user.getId().equals(p.getUserId())).findFirst().orElseThrow();
    }

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    @Test
    @DisplayName("A9-02: người chưa là giám hộ không thấy con người khác; người chính thêm giám hộ → xem được nhưng chưa đón/đóng tiền")
    void secondaryGuardianGetsViewAndNoticesByDefault() throws Exception {
        Setup s = new Setup();
        String pickup = "/api/app/students/" + s.child.getId() + "/pickup";
        String person = "/api/app/students/" + s.child.getId() + "/pickup-persons";
        String body = "{\"fullName\":\"Uncle Bao\",\"relationship\":\"UNCLE\"}";

        assertThat(status(send(get(pickup), s.guardianUser, null))).isBetween(400, 404);

        MvcResult added = send(post("/api/app/students/" + s.child.getId() + "/guardians"), s.primaryUser, s.phoneJson(""));
        assertThat(status(added)).as(added.getResponse().getContentAsString()).isEqualTo(201);

        assertThat(status(send(get(pickup), s.guardianUser, null))).isEqualTo(200);
        assertThat(status(send(post(person), s.guardianUser, body))).isBetween(400, 403);
        assertThat(guardians.has(s.guardian.getId(), s.child, GuardianAccessService.Right.NOTICES)).isTrue();
        assertThat(guardians.has(s.guardian.getId(), s.child, GuardianAccessService.Right.PAY)).isFalse();
        assertThat(guardians.noticeRecipientParentIds(s.child)).containsExactly(s.primary.getId(), s.guardian.getId());
    }

    @Test
    @DisplayName("A9-02: người chính cấp quyền đón thì giám hộ phụ sửa được danh sách người đón; gỡ giám hộ thì mất quyền xem")
    void primaryGrantsPickupAndCanRemove() throws Exception {
        Setup s = new Setup();
        String base = "/api/app/students/" + s.child.getId() + "/guardians";
        send(post(base), s.primaryUser, s.phoneJson(""));

        assertThat(status(send(put(base + "/" + s.guardian.getId()), s.primaryUser, "{\"canPickup\":true,\"canPay\":true}")))
                .isEqualTo(200);
        assertThat(status(send(post("/api/app/students/" + s.child.getId() + "/pickup-persons"), s.guardianUser,
                "{\"fullName\":\"Uncle Bao\",\"relationship\":\"UNCLE\"}"))).isEqualTo(201);
        assertThat(guardians.has(s.guardian.getId(), s.child, GuardianAccessService.Right.PAY)).isTrue();

        assertThat(status(send(delete(base + "/" + s.guardian.getId()), s.primaryUser, null))).isEqualTo(204);
        assertThat(status(send(get("/api/app/students/" + s.child.getId() + "/pickup"), s.guardianUser, null))).isBetween(400, 404);
    }

    @Test
    @DisplayName("A9-02: nhân viên đặt hạn chế pháp lý → giám hộ phụ mất xem, nhận tin, đón; người chính không gỡ được hạn chế")
    void staffLegalRestrictionBlocksEverything() throws Exception {
        Setup s = new Setup();
        User reception = staffOf(s.root, StaffRole.RECEPTION);
        send(post("/api/app/students/" + s.child.getId() + "/guardians"), s.primaryUser,
                s.phoneJson(",\"canPickup\":true"));

        MvcResult restricted = send(put("/api/partner/enrollments/students/" + s.child.getId() + "/guardians/" + s.guardian.getId()),
                reception, "{\"restricted\":true,\"restrictionNote\":\"Court order 12/2026\"}");
        assertThat(status(restricted)).as(restricted.getResponse().getContentAsString()).isEqualTo(200);

        assertThat(status(send(get("/api/app/students/" + s.child.getId() + "/pickup"), s.guardianUser, null))).isBetween(400, 404);
        assertThat(guardians.has(s.guardian.getId(), s.child, GuardianAccessService.Right.PICKUP)).isFalse();
        assertThat(guardians.noticeRecipientParentIds(s.child)).containsExactly(s.primary.getId());
        assertThat(status(send(delete("/api/app/students/" + s.child.getId() + "/guardians/" + s.guardian.getId()),
                s.primaryUser, null))).isEqualTo(403);
        // Người giám hộ phụ không tự quản lý người khác.
        assertThat(status(send(get("/api/app/students/" + s.child.getId() + "/guardians"), s.guardianUser, null))).isBetween(400, 404);
    }

    @Test
    @DisplayName("A9-02: giám hộ phụ không xuất được dữ liệu của con; trung tâm khác không thêm được tài khoản của trung tâm này")
    void exportIsPrimaryOnlyAndTenancyHolds() throws Exception {
        Setup s = new Setup();
        send(post("/api/app/students/" + s.child.getId() + "/guardians"), s.primaryUser, s.phoneJson(""));

        assertThat(status(send(get("/api/app/students/" + s.child.getId() + "/data-export"), s.guardianUser, null))).isEqualTo(403);
        assertThat(status(send(get("/api/app/students/" + s.child.getId() + "/data-export"), s.primaryUser, null))).isEqualTo(200);

        Setup other = new Setup();
        // Số điện thoại của tài khoản trung tâm này không dùng được để thêm giám hộ cho học viên trung tâm khác.
        MvcResult cross = send(post("/api/app/students/" + other.child.getId() + "/guardians"), other.primaryUser,
                s.phoneJson(""));
        assertThat(status(cross)).isBetween(403, 404);
    }
}
