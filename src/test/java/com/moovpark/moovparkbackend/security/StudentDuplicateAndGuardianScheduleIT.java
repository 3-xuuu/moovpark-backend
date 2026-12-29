package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** TC-C-01 / TC-C-07: duplicate and birth-date checks on new students; a secondary guardian sees the linked child's sessions. */
class StudentDuplicateAndGuardianScheduleIT extends RoleAuditTestSupport {
    private static final ObjectMapper JSON = new ObjectMapper();

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private static int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    private String student(String name, String dob, String phone, String extra) {
        return """
                {"fullName":"%s","dateOfBirth":"%s","parentFullName":"Dup Parent","parentPhone":"%s",
                 "parentEmail":"dup-%s@test.local","userName":"dup-%s","password":"QaPass#12345"%s}"""
                .formatted(name, dob, phone, uid(), uid(), extra);
    }

    @Test
    void sameNameBirthDateAndParentPhoneWarnsButCanBeConfirmed() throws Exception {
        Partner root = rootCenter("C01dup");
        branchOf(root, "b");
        User owner = ownerUserOf(root);
        String phone = "09" + (10_000_000 + System.nanoTime() % 89_999_999);

        MvcResult first = send(post("/api/partner/students"), owner, student("Dup Kid", "2017-05-05", phone, ""));
        assertThat(status(first)).as(body(first)).isEqualTo(201);

        // Same phone written the international way, new parent account.
        String intl = "+84" + phone.substring(1);
        MvcResult again = send(post("/api/partner/students"), owner, student("dup  kid", "2017-05-05", intl, ""));
        assertThat(status(again)).as(body(again)).isEqualTo(409);
        assertThat(body(again)).contains("DUPLICATE_STUDENT");

        MvcResult sibling = send(post("/api/partner/students"), owner, student("Other Kid", "2017-05-05", phone, ""));
        assertThat(status(sibling)).as(body(sibling)).isEqualTo(201);
        MvcResult confirmed = send(post("/api/partner/students"), owner,
                student("Dup Kid", "2017-05-05", phone, ",\"confirmDuplicate\":true"));
        assertThat(status(confirmed)).as(body(confirmed)).isEqualTo(201);
    }

    @Test
    void birthDateInTheFutureIsRejected() throws Exception {
        Partner root = rootCenter("C01dob");
        branchOf(root, "b");

        MvcResult r = send(post("/api/partner/students"), ownerUserOf(root),
                student("Future Kid", LocalDate.now().plusYears(1).toString(), "0912345678", ""));
        assertThat(status(r)).as(body(r)).isEqualTo(400);
        assertThat(body(r)).contains("dateOfBirth");
    }

    @Test
    void secondaryGuardianScheduleListsTheLinkedChild() throws Exception {
        Partner root = rootCenter("C07guardian");
        User primaryUser = parentOf(root);
        Parent primary = parentRepository.findByUserId(primaryUser.getId()).orElseThrow();
        User guardianUser = parentOf(root);
        Parent guardian = parentRepository.findByUserId(guardianUser.getId()).orElseThrow();
        String phone = "09" + (10_000_000 + System.nanoTime() % 89_999_999);
        guardian.setPhone(phone);
        parentRepository.save(guardian);
        Student linked = studentOf(root, primary.getId());
        Student own = studentOf(root, guardian.getId());
        Student stranger = studentOf(root, null);
        ClassEntity clazz = classOf(root);
        enrollStudent(linked, clazz);
        enrollStudent(own, clazz);
        enrollStudent(stranger, clazz);
        ClassSchedule cs = scheduleOf(clazz, teacherIdOf(teacherOf(root)), root.getId());

        MvcResult added = send(post("/api/app/students/" + linked.getId() + "/guardians"), primaryUser,
                "{\"phone\":\"" + phone + "\",\"relationship\":\"GRANDMOTHER\"}");
        assertThat(status(added)).as(body(added)).isEqualTo(201);

        MvcResult r = send(get("/api/app/schedules/for-parent").param("parentId", String.valueOf(guardian.getId()))
                .param("partnerId", String.valueOf(root.getId()))
                .param("fromDate", cs.getDate().toString()).param("toDate", cs.getDate().toString()), guardianUser, null);
        assertThat(status(r)).as(body(r)).isEqualTo(200);
        List<Integer> ids = new ArrayList<>();
        for (JsonNode s : JSON.readTree(body(r)).get(0).get("studentList")) ids.add(s.get("id").asInt());
        assertThat(ids).containsExactlyInAnyOrder(linked.getId(), own.getId());
    }
}
