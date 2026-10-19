package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** Audit A9-01 (migration V86): danh sách người được đón và ghi nhận đón về. */
class StudentPickupIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    private record Family(Partner root, User parentUser, Student child, ClassEntity clazz, User teacher,
                          com.moovpark.moovparkbackend.models.ClassSchedule schedule) {}

    private Family family() {
        Partner root = rootCenter("PU" + uid());
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student child = studentOf(root, parentId);
        child.setDateOfBirth(LocalDate.now().minusYears(6));
        child = studentRepository.save(child);
        ClassEntity clazz = classOf(root);
        enrollStudent(child, clazz);
        User teacher = teacherOf(root);
        var schedule = scheduleOf(clazz, teacherIdOf(teacher), root.getId());
        return new Family(root, parentUser, child, clazz, teacher, schedule);
    }

    private MvcResult call(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private JsonNode ok(MvcResult result, int status) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(status);
        String text = body(result);
        return text.isBlank() ? null : JSON.readTree(text);
    }

    private int addPerson(Family f, String name, String relationship) throws Exception {
        MvcResult r = call(post("/api/app/students/" + f.child().getId() + "/pickup-persons"), f.parentUser(),
                "{\"fullName\":\"" + name + "\",\"relationship\":\"" + relationship + "\",\"phone\":\"0901234567\"}");
        return ok(r, 201).get("id").asInt();
    }

    @Test
    @DisplayName("A9-01: phụ huynh quản lý danh sách; bé dưới 10 tuổi chưa có ai trong danh sách thì bị báo thiếu")
    void parentManagesThePickupList() throws Exception {
        Family f = family();
        String path = "/api/app/students/" + f.child().getId() + "/pickup";

        JsonNode empty = ok(call(get(path), f.parentUser(), null), 200);
        assertThat(empty.get("listRequired").asBoolean()).isTrue();
        assertThat(empty.get("listMissing").asBoolean()).isTrue();

        int personId = addPerson(f, "Nguyen Van Ong", "Ông");
        JsonNode filled = ok(call(get(path), f.parentUser(), null), 200);
        assertThat(filled.get("listMissing").asBoolean()).isFalse();
        assertThat(filled.get("persons")).hasSize(1);
        assertThat(filled.get("persons").get(0).get("phone").asText()).isEqualTo("0901234567");

        ok(call(put(path + "-restriction"), f.parentUser(), "{\"note\":\"Không giao bé cho người khác ngoài danh sách\"}"), 200);
        ok(call(delete("/api/app/students/" + f.child().getId() + "/pickup-persons/" + personId), f.parentUser(), null), 204);
        JsonNode afterRemove = ok(call(get(path), f.parentUser(), null), 200);
        assertThat(afterRemove.get("persons")).isEmpty();
        assertThat(afterRemove.get("restrictionNote").asText()).contains("danh sách");
    }

    @Test
    @DisplayName("A9-01: phụ huynh khác không đọc / sửa được danh sách của bé")
    void otherParentsCannotTouchTheList() throws Exception {
        Family f = family();
        User stranger = parentOf(f.root());
        String path = "/api/app/students/" + f.child().getId();

        assertThat(call(get(path + "/pickup"), stranger, null).getResponse().getStatus()).isIn(403, 404);
        assertThat(call(post(path + "/pickup-persons"), stranger,
                "{\"fullName\":\"X\",\"relationship\":\"Chú\"}").getResponse().getStatus()).isIn(403, 404);
    }

    @Test
    @DisplayName("A9-01: giáo viên của buổi ghi người đón trong danh sách → phụ huynh được báo; người ngoài danh sách cần lý do và bị cảnh báo")
    void teacherRecordsListedAndUnlistedPickups() throws Exception {
        Family f = family();
        int personId = addPerson(f, "Tran Thi Co", "Cô");

        JsonNode listed = ok(call(post("/api/app/pickups"), f.teacher(), "{\"studentId\":" + f.child().getId()
                + ",\"scheduleId\":" + f.schedule().getId() + ",\"personId\":" + personId + "}"), 200);
        assertThat(listed.get("pickup").get("listed").asBoolean()).isTrue();
        assertThat(listed.get("pickup").get("pickedUpByName").asText()).isEqualTo("Tran Thi Co");

        MvcResult noReason = call(post("/api/app/pickups"), f.teacher(), "{\"studentId\":" + f.child().getId()
                + ",\"scheduleId\":" + f.schedule().getId() + ",\"pickedUpByName\":\"Người lạ\"}");
        assertThat(noReason.getResponse().getStatus()).as(body(noReason)).isEqualTo(400);
        assertThat(body(noReason)).contains("PICKUP_UNLISTED_REASON_REQUIRED");

        JsonNode unlisted = ok(call(post("/api/app/pickups"), f.teacher(), "{\"studentId\":" + f.child().getId()
                + ",\"scheduleId\":" + f.schedule().getId() + ",\"pickedUpByName\":\"Le Van Chu\","
                + "\"relationship\":\"Chú\",\"note\":\"Đã gọi xác nhận với mẹ\"}"), 200);
        assertThat(unlisted.get("pickup").get("listed").asBoolean()).isFalse();

        var parentNotes = notificationRepository.findAll().stream()
                .filter(n -> f.parentUser().getId().equals(n.getRecipientUserId())).map(Notification::getMessage).toList();
        assertThat(parentNotes).anyMatch(m -> m.contains("Tran Thi Co"))
                .anyMatch(m -> m.contains("Le Van Chu") && (m.contains("KHÔNG") || m.contains("NOT")));

        JsonNode history = ok(call(get("/api/app/students/" + f.child().getId() + "/pickups"), f.parentUser(), null), 200);
        assertThat(history).hasSize(2);
    }

    @Test
    @DisplayName("A9-01: giáo viên không dạy buổi đó, hoặc bé không học lớp đó, không ghi được")
    void teacherMustTeachTheSession() throws Exception {
        Family f = family();
        User otherTeacher = teacherOf(f.root());
        String payload = "{\"studentId\":" + f.child().getId() + ",\"scheduleId\":" + f.schedule().getId()
                + ",\"pickedUpByName\":\"X\",\"note\":\"n\"}";
        assertThat(call(post("/api/app/pickups"), otherTeacher, payload).getResponse().getStatus()).isEqualTo(403);

        Student outsider = studentOf(f.root(), null);
        assertThat(call(post("/api/app/pickups"), f.teacher(), "{\"studentId\":" + outsider.getId()
                + ",\"scheduleId\":" + f.schedule().getId() + ",\"pickedUpByName\":\"X\",\"note\":\"n\"}")
                .getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("A9-01: lễ tân xem danh sách, ghi đón về; nhân viên trung tâm khác bị chặn")
    void receptionRecordsAndOtherCentersAreBlocked() throws Exception {
        Family f = family();
        int personId = addPerson(f, "Pham Van Bac", "Bác");
        User reception = staffOf(f.root(), StaffRole.RECEPTION);
        String base = "/api/partner/enrollments/students/" + f.child().getId();

        JsonNode status = ok(call(get(base + "/pickup"), reception, null), 200);
        assertThat(status.get("persons")).hasSize(1);

        ok(call(put(base + "/pickup-restriction"), reception, "{\"note\":\"Bố không được đón\"}"), 200);
        JsonNode result = ok(call(post("/api/partner/enrollments/pickups"), reception,
                "{\"studentId\":" + f.child().getId() + ",\"personId\":" + personId + "}"), 200);
        assertThat(result.get("pickup").get("listed").asBoolean()).isTrue();
        assertThat(result.get("restrictionNote").asText()).isEqualTo("Bố không được đón");

        Partner otherRoot = rootCenter("PUO" + uid());
        User outsiderStaff = staffOf(otherRoot, StaffRole.RECEPTION);
        assertThat(call(get(base + "/pickup"), outsiderStaff, null).getResponse().getStatus()).isIn(400, 403, 404);
        assertThat(call(post("/api/partner/enrollments/pickups"), outsiderStaff,
                "{\"studentId\":" + f.child().getId() + ",\"personId\":" + personId + "}").getResponse().getStatus())
                .isIn(400, 403, 404);
    }
}
