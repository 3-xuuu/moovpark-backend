package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md N1a (migration V44): lớp gắn khoá + ngày + kiểu lớp. Chạy trên Postgres thật nên
 * CHECK constraint và FK của V44 được kiểm bằng migration thật.
 */
class ClassCourseLinkIT extends RoleAuditTestSupport {

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.ClassScheduleRepository scheduleRepository;

    private Course courseOf(Partner root, String title) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title(title).level("L1").build());
    }

    /** Chủ trung tâm gốc phải chọn chi nhánh (zoneId) mới ghi được lớp — lớp luôn thuộc một chi nhánh. */
    private MvcResult createClass(Partner root, Partner branch, String json) throws Exception {
        return mockMvc.perform(post("/api/partner/classes").param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON).content(json)
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn();
    }

    private String json(String name, Integer courseId, String start, String end, String mode) {
        return "{\"className\":\"" + name + "\",\"capacity\":12" + (courseId == null ? "" : ",\"courseId\":" + courseId)
                + (start == null ? "" : ",\"startDate\":\"" + start + "\"")
                + (end == null ? "" : ",\"endDate\":\"" + end + "\"")
                + (mode == null ? "" : ",\"classMode\":\"" + mode + "\"") + "}";
    }

    @Test
    @DisplayName("TC-B-02: generateSessions + weeklySlots tạo sẵn các buổi học khi lưu lớp")
    void createClassGeneratesSessionsFromWeeklySlots() throws Exception {
        Partner root = rootCenter("B02sessions");
        Partner branch = branchOf(root, "b");
        Course course = courseOf(root, "Robotics 2");
        User teacher = teacherOf(root);
        Integer teacherId = teacherRepository.findAll().stream()
                .filter(t -> teacher.getId().equals(t.getUserId())).findFirst().orElseThrow().getId();
        String slots = ",\"generateSessions\":true,\"weeklySlots\":["
                + "{\"dayOfWeek\":\"TUESDAY\",\"startTime\":\"18:00\",\"endTime\":\"19:30\"},"
                + "{\"dayOfWeek\":\"THURSDAY\",\"startTime\":\"18:00\",\"endTime\":\"19:30\"}],\"teacherId\":" + teacherId + "}";
        String json = json("Sessions " + uid(), course.getId(), "2027-01-12", "2027-01-22", null);
        MvcResult result = createClass(root, branch, json.substring(0, json.length() - 1) + slots);

        assertThat(result.getResponse().getStatus()).as(body(result)).isBetween(200, 201);
        ClassEntity saved = classRepository.findAll().stream()
                .filter(c -> branch.getId().equals(c.getPartnerId())).findFirst().orElseThrow();
        // 2027-01-12 Tue, 14 Thu, 19 Tue, 21 Thu
        assertThat(scheduleRepository.findByClassId(saved.getId())).hasSize(4);
    }

    @Test
    @DisplayName("TC-B-02: generateSessions without a schedule is rejected and the class is not created")
    void generateSessionsNeedsSlotsAndDates() throws Exception {
        Partner root = rootCenter("B02noslots");
        Partner branch = branchOf(root, "b");
        Course course = courseOf(root, "Robotics 3");
        String json = json("NoSlots " + uid(), course.getId(), "2027-01-12", "2027-01-22", null);
        MvcResult result = createClass(root, branch, json.substring(0, json.length() - 1) + ",\"generateSessions\":true}");

        assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(400);
        assertThat(body(result)).contains("SCHEDULE_INPUT_REQUIRED");
        assertThat(classRepository.findAll().stream().filter(c -> branch.getId().equals(c.getPartnerId())).count()).isZero();
    }

    @Test
    @DisplayName("N1a: tạo lớp có khoá + ngày; phản hồi mang tên khoá, ngày và kiểu lớp mặc định COHORT")
    void createClassWithCourseAndDates() throws Exception {
        Partner root = rootCenter("N1acreate");
        Partner branch = branchOf(root, "b");
        Course course = courseOf(root, "Robotics 1");

        MvcResult result = createClass(root, branch, json("Little Stars " + uid(), course.getId(), "2027-01-10", "2027-03-28", null));

        assertThat(result.getResponse().getStatus()).isBetween(200, 201);
        String body = body(result);
        assertThat(body).contains("\"courseId\":" + course.getId())
                .contains("\"courseTitle\":\"Robotics 1\"")
                .contains("\"startDate\":\"2027-01-10\"")
                .contains("\"endDate\":\"2027-03-28\"")
                .contains("\"classMode\":\"COHORT\"");
        ClassEntity saved = classRepository.findAll().stream()
                .filter(c -> branch.getId().equals(c.getPartnerId())).findFirst().orElseThrow();
        assertThat(saved.getCourseId()).isEqualTo(course.getId());
        assertThat(saved.getStartDate()).isEqualTo(LocalDate.of(2027, 1, 10));
    }

    @Test
    @DisplayName("N1a: khoá của trung tâm khác → 404 (không lộ khoá có thật hay không)")
    void courseOfAnotherTenantIsRejected() throws Exception {
        Partner root = rootCenter("N1amine");
        Partner branch = branchOf(root, "b");
        Partner other = rootCenter("N1aother");
        Course foreign = courseOf(other, "Not mine");

        MvcResult result = createClass(root, branch, json("X " + uid(), foreign.getId(), null, null, null));

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        assertThat(classRepository.findAll().stream().filter(c -> branch.getId().equals(c.getPartnerId()))).isEmpty();
    }

    @Test
    @DisplayName("N1a: chi nhánh dùng khoá của trung tâm mẹ / chi nhánh khác trong cùng chuỗi → được")
    void courseOfTheSameChainIsAccepted() throws Exception {
        Partner root = rootCenter("N1achain");
        Partner branchA = branchOf(root, "a");
        Partner branchB = branchOf(root, "b");
        // Khoá thuộc chi nhánh B, lớp thuộc chi nhánh A — cùng chuỗi nên hợp lệ.
        Course courseOfB = courseOf(branchB, "Chain course");

        MvcResult result = createClass(root, branchA, json("Branch class " + uid(), courseOfB.getId(), null, null, null));

        assertThat(result.getResponse().getStatus()).isBetween(200, 201);
    }

    @Test
    @DisplayName("N1a: ngày bế giảng trước ngày khai giảng → 400")
    void endBeforeStartIsRejected() throws Exception {
        Partner root = rootCenter("N1adates");
        Partner branch = branchOf(root, "b");

        MvcResult result = createClass(root, branch, json("D " + uid(), null, "2027-03-28", "2027-01-10", null));

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    @DisplayName("N1a: sửa lớp — form cũ không gửi classMode không được đổi lớp liên tục về lớp theo khoá")
    void updateWithoutClassModeKeepsTheExistingMode() throws Exception {
        Partner root = rootCenter("N1amode");
        Partner branch = branchOf(root, "b");
        Course course = courseOf(root, "Rolling course");
        MvcResult created = createClass(root, branch, json("Rolling " + uid(), course.getId(), null, null, "ROLLING"));
        assertThat(body(created)).contains("\"classMode\":\"ROLLING\"");
        ClassEntity clazz = classRepository.findAll().stream()
                .filter(c -> branch.getId().equals(c.getPartnerId())).findFirst().orElseThrow();

        MvcResult updated = mockMvc.perform(put("/api/partner/classes/" + clazz.getId())
                .param("zoneId", String.valueOf(branch.getId()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"className\":\"" + clazz.getClassName() + " v2\"}")
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn();

        assertThat(updated.getResponse().getStatus()).isEqualTo(200);
        assertThat(classRepository.findById(clazz.getId()).orElseThrow().getClassMode()).isEqualTo(ClassMode.ROLLING);
    }

    @Test
    @DisplayName("N1a: danh sách/chi tiết mang tên khoá và phòng; thiếu khoá khi tạo bị 400")
    void listAndDetailExposeTheCourse() throws Exception {
        Partner root = rootCenter("N1alist");
        Partner branch = branchOf(root, "b");
        Course course = courseOf(root, "Listed course");
        MvcResult withCourse = createClass(root, branch, json("With " + uid(), course.getId(), null, null, null));
        assertThat(withCourse.getResponse().getStatus()).isBetween(200, 201);
        Integer classId = com.jayway.jsonpath.JsonPath.read(body(withCourse), "$.id");
        MvcResult withoutCourse = createClass(root, branch, json("Without " + uid(), null, null, null, null));
        assertThat(withoutCourse.getResponse().getStatus()).isEqualTo(400);

        String list = body(mockMvc.perform(get("/api/partner/classes")
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn());
        assertThat(list).contains("\"courseTitle\":\"Listed course\"");

        MvcResult detail = mockMvc.perform(get("/api/partner/classes/" + classId)
                .header("Authorization", bearer(ownerUserOf(root)))).andReturn();
        assertThat(detail.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(detail)).contains("\"courseId\":" + course.getId());
    }
}
