package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TrialBooking;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PlacementTestRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import com.moovpark.moovparkbackend.services.LeadFunnelService;
import com.moovpark.moovparkbackend.services.MoovPassService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md L3 (migration V58): kiểm tra đầu vào và học thử gắn vào lead; lead tự đổi bước; lượt học
 * thử chiếm chỗ của buổi; phụ huynh đặt học thử công khai.
 */
class AdmissionIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired LeadRepository leadRepository;
    @Autowired LeadStageEventRepository stageEventRepository;
    @Autowired LeadActivityRepository activityRepository;
    @Autowired PlacementTestRepository placementTestRepository;
    @Autowired TrialBookingRepository trialBookingRepository;
    @Autowired MoovPassKeyRepository moovPassKeyRepository;
    @Autowired LeadFunnelService funnel;
    @Autowired MoovPassService moovPassService;

    private static final String FRAMEWORK = """
            {"scales":[{"code":"ten","kind":"NUMERIC","direction":"HIGHER_IS_BETTER","min":0,"max":10}],
             "rounding":{"mode":"HALF_UP","decimals":1,"stage":"FINAL_ONLY"},
             "items":[{"code":"overall","type":"GROUP","scale":"ten","aggregation":"AVERAGE","children":[
                 {"code":"listening","scale":"ten"},{"code":"speaking","scale":"ten"}]}],
             "classifications":[{"code":"level","rules":[
               {"level":"upper","when":{"op":"gte","args":[{"ref":"overall"},7]}},
               {"level":"lower","when":{"op":"gte","args":[{"ref":"overall"},0]}}]}]}""";

    private final class Setup {
        final Partner root = rootCenter("AD" + uid());
        final User owner = ownerUserOf(root);
        final User sales = staffOf(root, StaffRole.SALES);
        final User reception = staffOf(root, StaffRole.RECEPTION);
        final User teacher = teacherOf(root);
        final Integer teacherId = teacherIdOf(teacher);
        final Course course;
        final Lead lead;

        Setup() {
            course = courseOf(root);
            lead = leadFor(root, sales);
        }

        ClassEntity trialClass(int capacity, boolean allowTrial) {
            ClassEntity c = classOf(root);
            c.setCourseId(course.getId());
            c.setCapacity(capacity);
            c.setTeacherId(teacherId);
            c.setAllowTrial(allowTrial);
            return classRepository.save(c);
        }

        ClassSchedule session(ClassEntity clazz, LocalDateTime start) {
            ClassSchedule cs = scheduleOf(clazz, teacherId, root.getId());
            cs.setDate(start.toLocalDate());
            cs.setStartTime(start.toLocalTime().withNano(0));
            cs.setEndTime(start.toLocalTime().withNano(0).plusHours(1));
            return classScheduleRepository.save(cs);
        }
    }

    private Course courseOf(Partner root) {
        AcademicProgram program = programRepository.save(AcademicProgram.builder()
                .partnerId(root.getId()).name("Program " + uid()).build());
        return courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                .title("Course " + uid()).level("L1").build());
    }

    private Lead leadFor(Partner root, User salesUser) {
        Integer staffId = staffRepository.findByUserId(salesUser.getId()).orElseThrow().getId();
        return leadRepository.save(Lead.builder()
                .partnerId(root.getId()).sourcePartnerId(root.getId()).assignedPartnerId(root.getId())
                .assignedStaffId(staffId).parentName("Parent " + uid()).parentPhone("09" + uid().replaceAll("\\D", "0"))
                .childName("Child " + uid()).build());
    }

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        if (caller != null) request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    private JsonNode json(MvcResult r) throws Exception {
        return JSON.readTree(body(r));
    }

    private LeadStage stageOf(Lead lead) {
        return leadRepository.findById(lead.getId()).orElseThrow().getStage();
    }

    // ───────────────────────── kiểm tra đầu vào ─────────────────────────

    @Test
    @DisplayName("L3: đặt lịch test → lead sang ĐÃ TƯ VẤN (có sự kiện + ghi chú); chấm điểm; không có dữ liệu → 400; có hạn dùng")
    void placementTestLifecycle() throws Exception {
        Setup s = new Setup();
        String at = LocalDateTime.now().plusDays(2).withNano(0).toString();

        MvcResult scheduled = send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + at + "\",\"courseId\":" + s.course.getId() + "}");
        assertThat(status(scheduled)).as(body(scheduled)).isEqualTo(200);
        int testId = json(scheduled).get("id").asInt();
        assertThat(stageOf(s.lead)).isEqualTo(LeadStage.CONSULTED);
        assertThat(stageEventRepository.findByLeadIdOrderByCreatedAtAsc(s.lead.getId()))
                .anyMatch(e -> e.getToStage() == LeadStage.CONSULTED);
        assertThat(activityRepository.findByLeadIdOrderByOccurredAtDesc(s.lead.getId()))
                .anyMatch(a -> a.getContent() != null && a.getContent().contains("placement test"));

        MvcResult empty = send(put("/api/admissions/placement-tests/" + testId + "/result"), s.sales, "{\"notes\":\"x\"}");
        assertThat(status(empty)).as(body(empty)).isEqualTo(400);

        MvcResult done = send(put("/api/admissions/placement-tests/" + testId + "/result"), s.sales,
                "{\"score\":6.5,\"level\":\"A2\",\"notes\":\"Good listening\",\"recommendedCourseId\":" + s.course.getId() + "}");
        assertThat(status(done)).as(body(done)).isEqualTo(200);
        JsonNode result = json(done);
        assertThat(result.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(result.get("resultLevel").asText()).isEqualTo("A2");
        assertThat(LocalDate.parse(result.get("validUntil").asText())).isEqualTo(LocalDate.now().plusDays(180));
        assertThat(result.get("expired").asBoolean()).isFalse();

        // Chấm lại được; chứng chỉ ngoài thay bài test.
        MvcResult cert = send(put("/api/admissions/placement-tests/" + testId + "/result"), s.sales,
                "{\"certificate\":{\"name\":\"IELTS\",\"score\":\"5.5\"},\"validUntil\":\"" + LocalDate.now().minusDays(1) + "\"}");
        assertThat(status(cert)).as(body(cert)).isEqualTo(200);
        assertThat(json(cert).get("certificate").get("name").asText()).isEqualTo("IELTS");
        assertThat(json(cert).get("expired").asBoolean()).as("đã quá hạn dùng").isTrue();

        MvcResult list = send(get("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales, null);
        assertThat(json(list)).hasSize(1);
    }

    @Test
    @DisplayName("L3: chấm test theo khung → BE tính điểm tổng + xếp loại, điểm sai khung bị từ chối cả lô, test không khung gửi điểm theo mục → 400")
    void placementTestWithFramework() throws Exception {
        Setup s = new Setup();
        s.course.setLevel("upper");
        s.course.setLevelOrder(2);
        courseRepository.save(s.course);
        int frameworkId = json(send(post("/api/assessment-frameworks"), s.owner,
                "{\"name\":\"Placement " + uid() + "\",\"courseId\":" + s.course.getId() + ",\"definition\":" + FRAMEWORK + "}")).get("id").asInt();
        assertThat(status(send(post("/api/assessment-frameworks/" + frameworkId + "/publish"), s.owner, null))).isEqualTo(200);
        String at = LocalDateTime.now().plusDays(1).withNano(0).toString();

        int withFw = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + at + "\",\"frameworkId\":" + frameworkId + "}")).get("id").asInt();
        int withoutFw = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + at + "\"}")).get("id").asInt();

        MvcResult bad = send(put("/api/admissions/placement-tests/" + withFw + "/result"), s.sales,
                "{\"entries\":[{\"item\":\"listening\",\"score\":11},{\"item\":\"speaking\",\"score\":5}]}");
        assertThat(status(bad)).as(body(bad)).isEqualTo(400);
        assertThat(placementTestRepository.findById(withFw).orElseThrow().getResultCalc()).as("không lưu một phần").isNull();

        MvcResult ok = send(put("/api/admissions/placement-tests/" + withFw + "/result"), s.sales,
                "{\"entries\":[{\"item\":\"listening\",\"score\":8},{\"item\":\"speaking\",\"score\":6}]}");
        assertThat(status(ok)).as(body(ok)).isEqualTo(200);
        var calc = placementTestRepository.findById(withFw).orElseThrow().getResultCalc();
        assertThat(calc.items().get("overall").score()).isEqualByComparingTo("7");
        assertThat(calc.classifications().get("level").level()).isEqualTo("upper");
        assertThat(json(ok).get("suggestedCourses")).anyMatch(n -> n.get("courseId").asInt() == s.course.getId());

        MvcResult noFw = send(put("/api/admissions/placement-tests/" + withoutFw + "/result"), s.sales,
                "{\"entries\":[{\"item\":\"listening\",\"score\":8}]}");
        assertThat(status(noFw)).as(body(noFw)).isEqualTo(400);
    }

    @Test
    @DisplayName("L3: test không đến → nhắc SALES gọi lại; huỷ test; khoá của trung tâm khác bị từ chối; người ngoài bị chặn")
    void placementTestAccessAndNoShow() throws Exception {
        Setup s = new Setup();
        Setup other = new Setup();
        String at = LocalDateTime.now().plusDays(1).withNano(0).toString();

        MvcResult foreign = send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + at + "\",\"courseId\":" + other.course.getId() + "}");
        assertThat(status(foreign)).as(body(foreign)).isEqualTo(400);

        int testId = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + at + "\"}")).get("id").asInt();

        // Nhân viên kinh doanh khác (không được giao lead) và trung tâm khác không đụng được.
        User otherSales = staffOf(s.root, StaffRole.SALES);
        assertThat(status(send(post("/api/admissions/placement-tests/" + testId + "/no-show"), otherSales, null))).isEqualTo(403);
        assertThat(status(send(post("/api/admissions/placement-tests/" + testId + "/no-show"), other.owner, null))).isEqualTo(403);
        assertThat(status(send(get("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), other.owner, null)))
                .isBetween(403, 404);
        // Lễ tân (không phải chủ lead) vẫn ghi được kết quả.
        assertThat(status(send(post("/api/admissions/placement-tests/" + testId + "/no-show"), s.reception, null))).isEqualTo(200);
        Lead reloaded = leadRepository.findById(s.lead.getId()).orElseThrow();
        assertThat(reloaded.getNextFollowUpAt()).as("đến hạn gọi lại").isNotNull();

        int second = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/placement-tests"), s.sales,
                "{\"scheduledAt\":\"" + at + "\"}")).get("id").asInt();
        assertThat(status(send(delete("/api/admissions/placement-tests/" + second), s.sales, null))).isEqualTo(200);
        assertThat(placementTestRepository.findById(second).orElseThrow().getStatus().name()).isEqualTo("CANCELLED");
        assertThat(status(send(put("/api/admissions/placement-tests/" + second + "/result"), s.sales, "{\"score\":5}"))).isEqualTo(400);
    }

    // ───────────────────────── học thử ─────────────────────────

    @Test
    @DisplayName("L3: học thử chỉ vào lớp bật allow_trial, buổi tương lai, còn chỗ; đặt xong lead sang HỌC THỬ; mỗi lead một lượt")
    void trialBookingRules() throws Exception {
        Setup s = new Setup();
        ClassEntity open = s.trialClass(10, true);
        ClassEntity closed = s.trialClass(10, false);
        ClassSchedule slot = s.session(open, LocalDateTime.now().plusDays(3));
        ClassSchedule noTrial = s.session(closed, LocalDateTime.now().plusDays(3));
        ClassSchedule past = s.session(open, LocalDateTime.now().minusHours(1));
        ClassSchedule second = s.session(open, LocalDateTime.now().plusDays(4));

        MvcResult slots = send(get("/api/admissions/trial-slots"), s.sales, null);
        assertThat(status(slots)).as(body(slots)).isEqualTo(200);
        java.util.Set<Integer> offered = new java.util.HashSet<>();
        json(slots).forEach(n -> offered.add(n.get("scheduleId").asInt()));
        assertThat(offered).contains(slot.getId(), second.getId()).doesNotContain(noTrial.getId(), past.getId());

        for (ClassSchedule bad : new ClassSchedule[]{noTrial, past}) {
            MvcResult r = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                    "{\"scheduleId\":" + bad.getId() + "}");
            assertThat(status(r)).as(body(r)).isEqualTo(400);
        }
        assertThat(stageOf(s.lead)).isEqualTo(LeadStage.NEW);

        MvcResult booked = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}");
        assertThat(status(booked)).as(body(booked)).isEqualTo(200);
        assertThat(json(booked).get("status").asText()).isEqualTo("BOOKED");
        assertThat(json(booked).get("entryPassCode").asText()).hasSize(10);
        assertThat(json(booked).get("entryPassQr").asText()).isNotBlank();
        assertThat(stageOf(s.lead)).isEqualTo(LeadStage.TRIAL);

        // Cùng buổi lần hai và buổi thứ hai đều bị chặn: mỗi lead một lượt học thử miễn phí.
        for (ClassSchedule again : new ClassSchedule[]{slot, second}) {
            MvcResult r = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                    "{\"scheduleId\":" + again.getId() + "}");
            assertThat(status(r)).as(body(r)).isEqualTo(400);
        }

        // Huỷ thì được đặt lại buổi khác.
        int bookingId = json(booked).get("id").asInt();
        assertThat(status(send(delete("/api/admissions/trial-bookings/" + bookingId), s.sales, null))).isEqualTo(200);
        assertThat(moovPassKeyRepository.findByTrialBookingId(bookingId).orElseThrow().isRevoked()).isTrue();
        MvcResult rebook = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + second.getId() + "}");
        assertThat(status(rebook)).as(body(rebook)).isEqualTo(200);
    }

    @Test
    @DisplayName("B5: màn học thử trên web admin liệt kê theo trung tâm; chuyển lead thành học viên gắn lịch sử học thử vào học viên")
    void trialListAndStudentHistory() throws Exception {
        Setup s = new Setup();
        ClassEntity open = s.trialClass(10, true);
        ClassSchedule slot = s.session(open, LocalDateTime.now().plusDays(3));
        MvcResult booked = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}");
        assertThat(status(booked)).as(body(booked)).isEqualTo(200);
        int bookingId = json(booked).get("id").asInt();

        // Chủ và lễ tân thấy; SALES làm việc ở phễu nên không có màn này; trung tâm khác không thấy lượt này.
        for (User viewer : new User[]{s.owner, s.reception}) {
            MvcResult list = send(get("/api/admissions/trial-bookings"), viewer, null);
            assertThat(status(list)).as(body(list)).isEqualTo(200);
            java.util.Set<Integer> ids = new java.util.HashSet<>();
            json(list).forEach(n -> ids.add(n.get("id").asInt()));
            assertThat(ids).contains(bookingId);
        }
        assertThat(status(send(get("/api/admissions/trial-bookings"), s.sales, null))).isEqualTo(403);
        MvcResult foreign = send(get("/api/admissions/trial-bookings"), new Setup().owner, null);
        json(foreign).forEach(n -> assertThat(n.get("id").asInt()).isNotEqualTo(bookingId));

        // Bộ lọc trạng thái.
        MvcResult cancelledOnly = send(get("/api/admissions/trial-bookings?status=CANCELLED"), s.owner, null);
        assertThat(json(cancelledOnly)).isEmpty();

        // Lead chuyển thành học viên: lượt học thử được gắn học viên (đã đến → CONVERTED).
        TrialBooking booking = trialBookingRepository.findById(bookingId).orElseThrow();
        booking.setStatus(TrialBookingStatus.ATTENDED);
        trialBookingRepository.save(booking);
        User parentUser = parentOf(s.root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student student = studentOf(s.root, parentId);
        MvcResult converted = send(post("/api/partner/leads/" + s.lead.getId() + "/convert"), s.owner,
                "{\"studentId\":" + student.getId() + ",\"classId\":" + open.getId() + "}");
        assertThat(status(converted)).as(body(converted)).isEqualTo(200);

        TrialBooking after = trialBookingRepository.findById(bookingId).orElseThrow();
        assertThat(after.getStudentId()).isEqualTo(student.getId());
        assertThat(after.getStatus()).isEqualTo(TrialBookingStatus.CONVERTED);

        MvcResult history = send(get("/api/admissions/students/" + student.getId() + "/trial-bookings"), s.reception, null);
        assertThat(status(history)).as(body(history)).isEqualTo(200);
        assertThat(json(history)).hasSize(1);
        assertThat(json(history).get(0).get("studentId").asInt()).isEqualTo(student.getId());
        // Học viên của trung tâm khác → 404.
        assertThat(status(send(get("/api/admissions/students/" + student.getId() + "/trial-bookings"), new Setup().owner, null)))
                .isEqualTo(404);
    }

    @Test
    @DisplayName("UAT 11.3: lead ở trụ sở của chuỗi nhiều chi nhánh chỉ chốt được khi chọn chi nhánh nhà cho học viên mới")
    void convertAtRootNeedsHomeBranchWhenChainHasManyBranches() throws Exception {
        Setup s = new Setup();
        Partner branchA = branchOf(s.root, "A");
        branchOf(s.root, "B");
        ClassEntity open = s.trialClass(5, false);
        String body = "{\"createStudent\":true,\"classId\":" + open.getId() + ",\"studentFullName\":\"Be Moi\",\"parentEmail\":\"p"
                + uid() + "@example.test\"%s}";

        // Chốt WON đòi ít nhất một lần liên hệ đã ghi.
        assertThat(status(send(post("/api/partner/leads/" + s.lead.getId() + "/activities"), s.sales,
                "{\"type\":\"NOTE\",\"content\":\"da goi\"}"))).isEqualTo(200);
        MvcResult noBranch = send(post("/api/partner/leads/" + s.lead.getId() + "/convert"), s.sales, body.formatted(""));
        assertThat(status(noBranch)).isEqualTo(400);
        assertThat(body(noBranch)).contains("home branch");

        MvcResult chosen = send(post("/api/partner/leads/" + s.lead.getId() + "/convert"), s.sales,
                body.formatted(",\"branchId\":" + branchA.getId()));
        assertThat(status(chosen)).as(body(chosen)).isEqualTo(200);
        Integer studentId = leadRepository.findById(s.lead.getId()).orElseThrow().getConvertedStudentId();
        assertThat(studentRepository.findById(studentId).orElseThrow().getBranchId()).isEqualTo(branchA.getId());
    }

    @Test
    @DisplayName("L3: học thử chiếm chỗ của buổi; lớp đầy (kể cả vì học thử) thì hết chỗ; bật→tắt học thử khi còn lượt đặt bị chặn")
    void trialBookingsHoldASeat() throws Exception {
        Setup s = new Setup();
        ClassEntity tiny = s.trialClass(1, true);
        ClassSchedule slot = s.session(tiny, LocalDateTime.now().plusDays(2));
        Lead other = leadFor(s.root, s.sales);

        assertThat(status(send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}"))).isEqualTo(200);
        MvcResult full = send(post("/api/admissions/leads/" + other.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}");
        assertThat(status(full)).as(body(full)).isEqualTo(400);
        java.util.Set<Integer> offered = new java.util.HashSet<>();
        json(send(get("/api/admissions/trial-slots"), s.sales, null)).forEach(n -> offered.add(n.get("scheduleId").asInt()));
        assertThat(offered).doesNotContain(slot.getId());

        MvcResult off = send(put("/api/admissions/classes/" + tiny.getId() + "/trial"), s.owner, "{\"allowTrial\":false}");
        assertThat(status(off)).as(body(off)).isEqualTo(400);
        // Lễ tân không đổi cấu hình lớp; trung tâm khác thấy 404.
        assertThat(status(send(put("/api/admissions/classes/" + tiny.getId() + "/trial"), s.reception, "{\"allowTrial\":true}"))).isEqualTo(403);
        assertThat(status(send(put("/api/admissions/classes/" + tiny.getId() + "/trial"), new Setup().owner, "{\"allowTrial\":true}"))).isEqualTo(404);
    }

    @Test
    @DisplayName("L3: sau buổi học thử giáo viên điểm danh + ghi nhận xét; vắng thì nhắc SALES; giáo viên khác không ghi được; chỉ ghi nhận xét khi đã có mặt")
    void trialAttendanceAndFeedback() throws Exception {
        Setup s = new Setup();
        ClassEntity clazz = s.trialClass(5, true);
        ClassSchedule slot = s.session(clazz, LocalDateTime.now().plusDays(1));
        Lead absent = leadFor(s.root, s.sales);
        int attended = json(send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}")).get("id").asInt();
        // lead thứ hai cần hạn mức riêng: lead khác nên đặt được.
        int noShow = json(send(post("/api/admissions/leads/" + absent.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}")).get("id").asInt();

        // Chưa bắt đầu thì chưa điểm danh được.
        assertThat(status(send(put("/api/admissions/trial-bookings/" + attended + "/attendance"), s.teacher,
                "{\"status\":\"ATTENDED\"}"))).isEqualTo(400);

        // Dời buổi về quá khứ để mô phỏng đã diễn ra.
        slot.setDate(LocalDate.now().minusDays(1));
        slot.setStartTime(LocalTime.of(9, 0));
        slot.setEndTime(LocalTime.of(10, 0));
        classScheduleRepository.save(slot);

        User otherTeacher = teacherOf(s.root);
        assertThat(status(send(put("/api/admissions/trial-bookings/" + attended + "/attendance"), otherTeacher,
                "{\"status\":\"ATTENDED\"}"))).as("giáo viên khác không được giao").isEqualTo(403);
        assertThat(status(send(put("/api/admissions/trial-bookings/" + attended + "/feedback"), s.teacher,
                "{\"feedback\":\"Great\"}"))).as("chưa điểm danh có mặt").isEqualTo(400);

        assertThat(status(send(put("/api/admissions/trial-bookings/" + attended + "/attendance"), s.teacher,
                "{\"status\":\"ATTENDED\"}"))).isEqualTo(200);
        MvcResult fb = send(put("/api/admissions/trial-bookings/" + attended + "/feedback"), s.teacher,
                "{\"feedback\":\"Active and curious, ready for level 2.\",\"recommendedCourseId\":" + s.course.getId() + "}");
        assertThat(status(fb)).as(body(fb)).isEqualTo(200);
        assertThat(json(fb).get("recommendedCourseId").asInt()).isEqualTo(s.course.getId());
        assertThat(activityRepository.findByLeadIdOrderByOccurredAtDesc(s.lead.getId()))
                .anyMatch(a -> a.getContent() != null && a.getContent().contains("Active and curious"));

        assertThat(status(send(put("/api/admissions/trial-bookings/" + noShow + "/attendance"), s.reception,
                "{\"status\":\"NO_SHOW\"}"))).isEqualTo(200);
        assertThat(leadRepository.findById(absent.getId()).orElseThrow().getNextFollowUpAt()).isNotNull();
        assertThat(trialBookingRepository.findById(noShow).orElseThrow().getStatus()).isEqualTo(TrialBookingStatus.NO_SHOW);

        // Giáo viên của buổi thấy danh sách học thử; giáo viên khác không.
        MvcResult mine = send(get("/api/admissions/schedules/" + slot.getId() + "/trial-bookings"), s.teacher, null);
        assertThat(status(mine)).as(body(mine)).isEqualTo(200);
        assertThat(json(mine)).hasSize(2);
        assertThat(status(send(get("/api/admissions/schedules/" + slot.getId() + "/trial-bookings"), otherTeacher, null))).isEqualTo(403);
    }

    @Test
    @DisplayName("L3: thẻ học thử chỉ quét đúng ngày, dùng một lần và tự ghi nhận có mặt")
    void trialEntryPassChecksInOnce() throws Exception {
        Setup s = new Setup();
        ClassEntity clazz = s.trialClass(5, true);
        ClassSchedule slot = s.session(clazz, LocalDateTime.of(supportClock.today(s.root.getId()), LocalTime.of(23, 59)));
        MvcResult response = send(post("/api/admissions/leads/" + s.lead.getId() + "/trial-bookings"), s.sales,
                "{\"scheduleId\":" + slot.getId() + "}");
        assertThat(status(response)).as(body(response)).isEqualTo(200);
        JsonNode booked = json(response);
        int bookingId = booked.get("id").asInt();
        String code = booked.get("entryPassCode").asText();
        Integer staffId = staffRepository.findByUserId(s.reception.getId()).orElseThrow().getId();

        assertThat(moovPassService.checkIn(code, staffId, clazz.getId()).success()).isTrue();
        assertThat(trialBookingRepository.findById(bookingId).orElseThrow().getStatus())
                .isEqualTo(TrialBookingStatus.ATTENDED);
        assertThat(moovPassService.checkIn(code, staffId, clazz.getId()).success()).isFalse();
    }

    // ───────────────────────── công khai ─────────────────────────

    @Test
    @DisplayName("L3: phụ huynh đặt học thử công khai → tạo lead mới ở HỌC THỬ + lượt đặt; thiếu liên hệ → 400; honeypot không tạo gì; trung tâm khác 404")
    void publicTrialBooking() throws Exception {
        Setup s = new Setup();
        s.root.setPlanName("Hyper License"); // website có sẵn trong gói
        s.root.setSlug("ad" + uid().toLowerCase());
        partnerRepository.save(s.root);
        ClassEntity clazz = s.trialClass(5, true);
        ClassSchedule slot = s.session(clazz, LocalDateTime.now().plusDays(2));
        Setup other = new Setup();
        ClassSchedule foreign = other.session(other.trialClass(5, true), LocalDateTime.now().plusDays(2));

        MvcResult slots = send(get("/api/public/tenants/" + s.root.getSlug() + "/trial-slots"), null, null);
        assertThat(status(slots)).as(body(slots)).isEqualTo(200);
        java.util.Set<Integer> offered = new java.util.HashSet<>();
        json(slots).forEach(n -> offered.add(n.get("scheduleId").asInt()));
        assertThat(offered).contains(slot.getId()).doesNotContain(foreign.getId());

        String path = "/api/public/tenants/" + s.root.getSlug() + "/trial-bookings";
        long leadsBefore = leadRepository.count();
        assertThat(status(send(post(path), null, "{\"parentName\":\"Mai\",\"scheduleId\":" + slot.getId() + "}")))
                .as("cần số điện thoại hoặc email").isEqualTo(400);
        assertThat(status(send(post(path), null, "{\"parentName\":\"Mai\",\"parentPhone\":\"0900000001\",\"scheduleId\":"
                + foreign.getId() + "}"))).as("buổi của trung tâm khác").isEqualTo(404);
        assertThat(leadRepository.count()).as("lỗi thì không để lại lead mồ côi").isEqualTo(leadsBefore);

        assertThat(status(send(post(path), null, "{\"parentName\":\"Bot\",\"parentPhone\":\"0900000002\",\"scheduleId\":"
                + slot.getId() + ",\"website\":\"http://spam\"}"))).isEqualTo(200);
        assertThat(leadRepository.count()).as("honeypot không tạo lead").isEqualTo(leadsBefore);

        MvcResult ok = send(post(path), null, "{\"parentName\":\"Mai\",\"parentPhone\":\"0900000003\",\"childName\":\"Bi\","
                + "\"scheduleId\":" + slot.getId() + "}");
        assertThat(status(ok)).as(body(ok)).isEqualTo(200);
        assertThat(json(ok).get("entryPassCode").asText()).hasSize(10);
        assertThat(json(ok).get("entryPassQr").asText()).isNotBlank();
        assertThat(leadRepository.count()).isEqualTo(leadsBefore + 1);
        var booking = trialBookingRepository.findById(json(ok).get("bookingId").asInt()).orElseThrow();
        Lead created = leadRepository.findById(booking.getLeadId()).orElseThrow();
        assertThat(created.getStage()).isEqualTo(LeadStage.TRIAL);
        assertThat(created.getParentName()).isEqualTo("Mai");
        assertThat(created.getAssignedPartnerId()).isEqualTo(s.root.getId());
    }

    @Test
    @DisplayName("L3: KPI phễu tuyển sinh đếm theo số LEAD của cohort: có lịch test, đặt học thử, đã đến học thử, đã nhập học; huỷ không tính")
    void kpiFunnelCountsLeadsPerStep() throws Exception {
        Setup s = new Setup();
        ClassEntity clazz = s.trialClass(20, true);
        ClassSchedule slot = s.session(clazz, LocalDateTime.now().plusDays(2));
        Lead a = s.lead;                       // test + học thử + đến + nhập học
        Lead b = leadFor(s.root, s.sales);     // chỉ test (rồi huỷ test): không tính
        Lead c = leadFor(s.root, s.sales);     // học thử nhưng huỷ: không tính
        leadFor(s.root, s.sales);              // lead trơn

        String at = LocalDateTime.now().plusDays(1).withNano(0).toString();
        send(post("/api/admissions/leads/" + a.getId() + "/placement-tests"), s.sales, "{\"scheduledAt\":\"" + at + "\"}");
        send(post("/api/admissions/leads/" + a.getId() + "/placement-tests"), s.sales, "{\"scheduledAt\":\"" + at + "\"}");
        int bTest = json(send(post("/api/admissions/leads/" + b.getId() + "/placement-tests"), s.sales, "{\"scheduledAt\":\"" + at + "\"}")).get("id").asInt();
        send(delete("/api/admissions/placement-tests/" + bTest), s.sales, null);

        int aTrial = json(send(post("/api/admissions/leads/" + a.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + slot.getId() + "}")).get("id").asInt();
        int cTrial = json(send(post("/api/admissions/leads/" + c.getId() + "/trial-bookings"), s.sales, "{\"scheduleId\":" + slot.getId() + "}")).get("id").asInt();
        send(delete("/api/admissions/trial-bookings/" + cTrial), s.sales, null);
        // Dời buổi về quá khứ để điểm danh được, rồi đánh dấu đã đến + nhập học.
        slot.setDate(LocalDate.now().minusDays(1));
        slot.setStartTime(LocalTime.of(9, 0));
        slot.setEndTime(LocalTime.of(10, 0));
        classScheduleRepository.save(slot);
        assertThat(status(send(put("/api/admissions/trial-bookings/" + aTrial + "/attendance"), s.teacher, "{\"status\":\"ATTENDED\"}"))).isEqualTo(200);
        funnel.markEnrolled(a.getId());

        MvcResult kpi = send(get("/api/partner/kpi/me"), s.owner, null);
        assertThat(status(kpi)).as(body(kpi)).isEqualTo(200);
        JsonNode k = json(kpi);
        assertThat(k.get("totalLeads").asInt()).isEqualTo(4);
        assertThat(k.get("placementCount").asInt()).as("lead a (hai lịch test chỉ tính một lần); b đã huỷ").isEqualTo(1);
        assertThat(k.get("trialCount").asInt()).as("lead a; c đã huỷ").isEqualTo(1);
        assertThat(k.get("trialAttendedCount").asInt()).isEqualTo(1);
        assertThat(k.get("enrolledCount").asInt()).isEqualTo(1);
        assertThat(k.get("enrollRate").asInt()).isEqualTo(25);
    }

    // ───────────────────────── phễu ─────────────────────────

    @Test
    @DisplayName("L3: lead đã chốt mà đơn không đi tới nhập học → quay về ĐÃ TƯ VẤN + đến hạn gọi lại; đã nhập học thì giữ nguyên; nhập học đặt mốc enrolled_at")
    void funnelFollowsTheOrder() {
        Setup s = new Setup();
        Lead won = leadRepository.findById(s.lead.getId()).orElseThrow();
        won.setStage(LeadStage.WON);
        leadRepository.save(won);

        funnel.returnToConsulted(won.getId(), "the seat hold expired without payment.");
        Lead back = leadRepository.findById(won.getId()).orElseThrow();
        assertThat(back.getStage()).isEqualTo(LeadStage.CONSULTED);
        assertThat(back.getNextFollowUpAt()).isNotNull();
        assertThat(stageEventRepository.findByLeadIdOrderByCreatedAtAsc(won.getId()))
                .anyMatch(e -> e.getFromStage() == LeadStage.WON && e.getToStage() == LeadStage.CONSULTED);

        funnel.markEnrolled(won.getId());
        Lead enrolled = leadRepository.findById(won.getId()).orElseThrow();
        assertThat(enrolled.getEnrolledAt()).isNotNull();
        enrolled.setStage(LeadStage.WON);
        leadRepository.save(enrolled);
        funnel.returnToConsulted(won.getId(), "late cancel");
        assertThat(stageOf(won)).as("đã nhập học thì không lùi").isEqualTo(LeadStage.WON);

        // Lead đã MẤT không bị kéo tiến.
        Lead lost = leadFor(s.root, s.sales);
        lost.setStage(LeadStage.LOST);
        leadRepository.save(lost);
        funnel.advance(lost, LeadStage.TRIAL, null, "x");
        assertThat(stageOf(lost)).isEqualTo(LeadStage.LOST);
    }
}
