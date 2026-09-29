package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * P4.9 (docs/ROLE_FUNCTION_MAP.md §11.11) — thông báo "cả chi nhánh": chuỗi có chi nhánh
 * TP.HCM và Hà Nội, tin của Hà Nội không được lọt sang phụ huynh TP.HCM.
 */
class P49BranchNotificationIT extends RoleAuditTestSupport {

    @Test
    @DisplayName("P4.9: phụ huynh chỉ thấy thông báo cả-chi-nhánh của chi nhánh con mình học (và broadcast của root)")
    void parentSeesOnlyOwnBranchWideNotifications() throws Exception {
        Partner root = rootCenter("P49A");
        Partner hcm = branchOf(root, "P49A-hcm");
        Partner hn = branchOf(root, "P49A-hn");
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        Student child = studentOf(root, parent.getId());
        ClassEntity hcmClass = classOf(hcm);
        enrollStudent(child, hcmClass);

        Notification hcmWide = notif(root, "parent", "HCM-WIDE-" + uid(), null, hcm.getId());
        Notification hnWide = notif(root, "parent", "HN-WIDE-" + uid(), null, hn.getId());
        Notification rootBroadcast = notif(root, "parent", "ROOT-ALL-" + uid(), null, null);

        MvcResult r = mockMvc.perform(get("/api/app/notifications/for-parent")
                        .header("Authorization", bearer(parentUser)))
                .andReturn();
        String body = body(r);

        assertTrue(body.contains(hcmWide.getTitle()), "Phải thấy tin cả chi nhánh TP.HCM. body=" + body);
        assertTrue(body.contains(rootBroadcast.getTitle()), "Phải thấy broadcast của root");
        assertFalse(body.contains(hnWide.getTitle()), "Không được thấy tin cả chi nhánh Hà Nội");
        assertEquals(403, markReadStatus(hnWide.getId(), parentUser));
    }

    @Test
    @DisplayName("P4.9: phụ huynh có con thuộc chi nhánh NHÀ (chưa vào lớp) vẫn thấy tin cả chi nhánh đó")
    void parentSeesHomeBranchNotificationBeforeFirstClass() throws Exception {
        Partner root = rootCenter("P49B");
        Partner hn = branchOf(root, "P49B-hn");
        User parentUser = parentOf(root);
        Parent parent = parentRepository.findByUserId(parentUser.getId()).orElseThrow();
        Student child = studentOf(root, parent.getId());
        child.setBranchId(hn.getId());
        studentRepository.save(child);

        Notification hnWide = notif(root, "parent", "HN-HOME-" + uid(), null, hn.getId());

        MvcResult r = mockMvc.perform(get("/api/app/notifications/for-parent")
                        .header("Authorization", bearer(parentUser)))
                .andReturn();

        assertTrue(body(r).contains(hnWide.getTitle()), "body=" + body(r));
    }

    @Test
    @DisplayName("P4.9: chi nhánh gửi KHÔNG chọn lớp → gửi được, lưu đích là chính chi nhánh")
    void branchSendsWithoutClass() throws Exception {
        Partner root = rootCenter("P49C");
        Partner hn = withCaps(branchOf(root, "P49C-hn"), DelegatedCapability.MANAGE_NOTIFICATIONS);
        String title = "HN-SEND-" + uid();

        MvcResult r = mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","message":"Nghi le","type":"parent"}""".formatted(title))
                        .header("Authorization", bearer(ownerUserOf(hn))))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "body=" + body(r));
        Notification saved = notificationRepository.findAll().stream()
                .filter(n -> title.equals(n.getTitle())).findFirst().orElseThrow();
        assertEquals(hn.getId(), saved.getBranchId());
        assertNull(saved.getClassId());
    }

    @Test
    @DisplayName("P4.9: root gửi riêng một chi nhánh KHÔNG thuộc chuỗi mình → 403")
    void rootCannotTargetForeignBranch() throws Exception {
        Partner root = rootCenter("P49D");
        Partner otherRoot = rootCenter("P49D-other");
        Partner foreign = branchOf(otherRoot, "P49D-foreign");

        MvcResult r = mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"x","message":"y","type":"parent","branchId":%d}""".formatted(foreign.getId()))
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(403, r.getResponse().getStatus(), "body=" + body(r));
    }

    @Test
    @DisplayName("P4.9: root gửi riêng chi nhánh của mình → lưu đích là chi nhánh đó")
    void rootTargetsOwnBranch() throws Exception {
        Partner root = rootCenter("P49E");
        Partner hcm = branchOf(root, "P49E-hcm");
        String title = "ROOT-TO-HCM-" + uid();

        MvcResult r = mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","message":"y","type":"parent","branchId":%d}""".formatted(title, hcm.getId()))
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andReturn();

        assertEquals(200, r.getResponse().getStatus(), "body=" + body(r));
        Notification saved = notificationRepository.findAll().stream()
                .filter(n -> title.equals(n.getTitle())).findFirst().orElseThrow();
        assertEquals(hcm.getId(), saved.getBranchId());
    }

    private Partner withCaps(Partner branch, DelegatedCapability... caps) {
        branch.setDelegatedCapabilities(new ArrayList<>(List.of(caps)));
        return partnerRepository.save(branch);
    }
}
