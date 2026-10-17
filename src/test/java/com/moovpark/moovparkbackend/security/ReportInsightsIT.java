package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.PlacementTest;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * docs/HOC_BA_DIEN_TU_PLAN.md luật 11: radar theo khung, trung bình lớp và xếp hạng chỉ hiện khi policy cho phép VÀ lớp có đủ
 * {@code minClassSize} phiếu đã phát hành; PDF theo layout có các khối RADAR / ATTENDANCE / PROGRESS_CHART và cột trung bình lớp.
 */
class ReportInsightsIT extends RoleAuditTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired CourseRepository courseRepository;
    @Autowired AcademicProgramRepository programRepository;
    @Autowired com.moovpark.moovparkbackend.services.AcademicPolicyService policies;
    @Autowired com.moovpark.moovparkbackend.services.ReportAcknowledgementReminderService reminderService;

    private static final String FRAMEWORK = """
            {"scales":[{"code":"ten","kind":"NUMERIC","direction":"HIGHER_IS_BETTER","min":0,"max":10}],
             "rounding":{"mode":"HALF_UP","decimals":1,"stage":"FINAL_ONLY"},
             "items":[{"code":"speaking","scale":"ten","showInRadar":true},
                      {"code":"writing","scale":"ten","showInRadar":true},
                      {"code":"listening","scale":"ten","showInRadar":true}]}""";

    private record Kid(User parentUser, Student student) {}

    private final class Fixture {
        final Partner root = rootCenter("Ins" + uid());
        final User owner = ownerUserOf(root);
        final User teacher = teacherOf(root);
        final Course course;
        final ClassEntity clazz;
        final List<Kid> kids = new ArrayList<>();
        int periodId;
        int frameworkId;

        Fixture() throws Exception {
            AcademicProgram program = programRepository.save(AcademicProgram.builder()
                    .partnerId(root.getId()).name("Program " + uid()).build());
            course = courseRepository.save(Course.builder().partnerId(root.getId()).programId(program.getId())
                    .title("Course " + uid()).level("L1").build());
            clazz = classOf(root);
            clazz.setCourseId(course.getId());
            classRepository.save(clazz);
            frameworkId = idOf(send(post("/api/assessment-frameworks"), owner,
                    "{\"name\":\"FW " + uid() + "\",\"courseId\":" + course.getId() + ",\"definition\":" + FRAMEWORK + "}"));
            assertThat(status(send(post("/api/assessment-frameworks/" + frameworkId + "/publish"), owner, null))).isEqualTo(200);
            int typeId = idOf(send(post("/api/period-types"), owner, "{\"code\":\"T" + uid() + "\",\"label\":{\"en\":\"Term\"}}"));
            periodId = idOf(send(post("/api/academic-periods"), owner, "{\"periodTypeId\":" + typeId
                    + ",\"name\":{\"en\":\"Term " + uid() + "\"},\"startDate\":\"2026-09-01\",\"endDate\":\"2026-12-20\","
                    + "\"approvalSteps\":1,\"releaseMode\":\"ON_APPROVE\"}"));
            send(post("/api/academic-periods/" + periodId + "/classes"), owner, "{\"classIds\":[" + clazz.getId() + "]}");
            send(patch("/api/academic-periods/" + periodId + "/status"), owner, "{\"status\":\"GRADING\"}");
        }

        /** Thêm một học viên vào lớp (chưa có phiếu). */
        Kid newKid() {
            User parentUser = parentOf(root);
            Parent parent = parentRepository.findAll().stream()
                    .filter(p -> parentUser.getId().equals(p.getUserId())).findFirst().orElseThrow();
            Student student = studentOf(root, parent.getId());
            enrollStudent(student, clazz);
            Kid kid = new Kid(parentUser, student);
            kids.add(kid);
            return kid;
        }

        /** Thêm một học viên, chấm ba kỹ năng cùng điểm {@code score}, nộp và duyệt → phát hành ngay. */
        Kid releaseWith(int score) throws Exception {
            Kid kid = newKid();
            releaseFor(kid, score);
            return kid;
        }

        void releaseFor(Kid kid, int score) throws Exception {
            Student student = kid.student();
            String entries = "[{\"item\":\"speaking\",\"score\":" + score + "},{\"item\":\"writing\",\"score\":" + score
                    + "},{\"item\":\"listening\",\"score\":" + score + "}]";
            int id = idOf(send(post("/api/period-reports"), teacher, "{\"periodId\":" + periodId + ",\"classId\":" + clazz.getId()
                    + ",\"studentId\":" + student.getId() + ",\"entries\":" + entries + "}"));
            assertThat(status(send(post("/api/period-reports/" + id + "/submit"), teacher, null))).isEqualTo(200);
            assertThat(status(send(post("/api/period-reports/" + id + "/approve"), owner, null))).isEqualTo(200);
        }

        JsonNode releasedFor(Kid kid) throws Exception {
            MvcResult res = send(post("/api/app/period-reports/by-parent"), kid.parentUser(), "{\"studentIds\":[" + kid.student().getId() + "]}");
            assertThat(status(res)).as(body(res)).isEqualTo(200);
            return JSON.readTree(body(res)).get(0);
        }

        void showClassFigures(int minClassSize) throws Exception {
            var draft = policies.create(root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, root.getId(), null,
                    JSON.readTree("{\"reportSettings\":{\"privacy\":{\"showClassAverage\":true,\"showRank\":true,\"minClassSize\":"
                            + minClassSize + "}}}")));
            policies.publish(root.getId(), null, draft.id());
        }
    }

    private MvcResult send(MockHttpServletRequestBuilder request, User caller, String json) throws Exception {
        request.header("Authorization", bearer(caller));
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request).andReturn();
    }

    private int idOf(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(body(result)).isBetween(200, 201);
        JsonNode node = JSON.readTree(body(result));
        return node.has("id") ? node.get("id").asInt() : node.get("summary").get("id").asInt();
    }

    private int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    @Test
    @DisplayName("Luật 11: mặc định không có trung bình lớp / hạng; radar có đủ 3 trục 0–1")
    void classFiguresAreHiddenByDefault() throws Exception {
        Fixture f = new Fixture();
        Kid first = f.releaseWith(10);
        f.releaseWith(6);
        f.releaseWith(6);

        JsonNode released = f.releasedFor(first);

        assertThat(released.get("radar")).hasSize(3);
        assertThat(released.at("/radar/0/code").asText()).isEqualTo("speaking");
        assertThat(released.at("/radar/0/value").asDouble()).isEqualTo(1.0);
        assertThat(released.at("/radar/0/classAverage").isNull()).isTrue();
        assertThat(released.get("classAverage").isNull()).isTrue();
        assertThat(released.get("rank").isNull()).isTrue();
        assertThat(released.get("classSize").isNull()).isTrue();
    }

    @Test
    @DisplayName("Luật 11: policy bật nhưng lớp chưa đủ minClassSize thì vẫn ẩn; đủ rồi thì hiện trung bình lớp và hạng (đồng điểm đồng hạng)")
    void classFiguresAppearOnlyWithEnoughReleasedReports() throws Exception {
        Fixture f = new Fixture();
        f.showClassFigures(3);
        Kid top = f.releaseWith(10);
        Kid middle = f.releaseWith(6);

        JsonNode early = f.releasedFor(top);
        assertThat(early.get("classAverage").isNull()).as("2 released < minClassSize 3").isTrue();
        assertThat(early.get("rank").isNull()).isTrue();

        Kid tied = f.releaseWith(6);

        JsonNode now = f.releasedFor(top);
        assertThat(now.get("classSize").asInt()).isEqualTo(3);
        assertThat(now.get("rank").asInt()).isEqualTo(1);
        assertThat(now.at("/classAverage/speaking").decimalValue()).isEqualByComparingTo("7.33");
        assertThat(now.at("/radar/0/classAverage").asDouble()).isEqualTo(0.73);
        assertThat(f.releasedFor(middle).get("rank").asInt()).isEqualTo(2);
        assertThat(f.releasedFor(tied).get("rank").asInt()).as("tie shares the rank").isEqualTo(2);
    }

    @Test
    @DisplayName("H3: PDF theo layout có radar, chuyên cần, cột trung bình lớp và hạng khi quyền riêng tư cho phép")
    void layoutPdfShowsTheChartBlocks() throws Exception {
        Fixture f = new Fixture();
        f.showClassFigures(3);

        String layout = "{\"locale\":{\"primary\":\"en\"},\"blocks\":[{\"type\":\"HEADER\"},{\"type\":\"STUDENT_INFO\"},"
                + "{\"type\":\"GRADE_TABLE\",\"columns\":[\"score\",\"classAverage\"]},{\"type\":\"RADAR\"},{\"type\":\"ATTENDANCE\"},"
                + "{\"type\":\"PROGRESS_CHART\"}]}";
        int layoutId = idOf(send(post("/api/report-layouts"), f.owner, "{\"name\":\"Charts\",\"layout\":" + layout + "}"));
        assertThat(status(send(post("/api/report-layouts/" + layoutId + "/publish"), f.owner, null))).isEqualTo(200);

        Kid top = f.releaseWith(10);
        f.releaseWith(6);
        f.releaseWith(6);

        int reportId = f.releasedFor(top).get("id").asInt();
        MvcResult pdf = mockMvc.perform(get("/api/app/period-reports/" + reportId + "/report.pdf")
                .header("Authorization", bearer(top.parentUser()))).andReturn();

        assertThat(status(pdf)).isEqualTo(200);
        try (PDDocument document = PDDocument.load(pdf.getResponse().getContentAsByteArray())) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text).contains("Skills radar").contains("Class average").contains("speaking");
            assertThat(text).as("rank row").contains("1 / 3");
            assertThat(text).as("radar legend percentages").contains("100%");
        }
    }

    @Test
    @DisplayName("§3.7g: trung tâm đặt REQUIRED → phụ huynh chưa bấm 'Đã xem' được nhắc đúng một lần mỗi bản phát hành, sau thời gian chờ")
    void requiredAcknowledgementIsRemindedOncePerRelease() throws Exception {
        Fixture f = new Fixture();
        var draft = policies.create(f.root.getId(), null, new PolicyRequest(AcademicPolicyScope.ROOT, f.root.getId(), null,
                JSON.readTree("{\"reportSettings\":{\"workflow\":{\"parentAcknowledgement\":\"REQUIRED\"}}}")));
        policies.publish(f.root.getId(), null, draft.id());
        Kid kid = f.releaseWith(8);
        assertThat(f.releasedFor(kid).get("acknowledgementMode").asText()).isEqualTo("REQUIRED");

        reminderService.remindDue(java.time.LocalDateTime.now());
        assertThat(reminders(kid)).as("still inside the grace period").isZero();

        reminderService.remindDue(java.time.LocalDateTime.now().plusDays(4));
        assertThat(reminders(kid)).isEqualTo(1);
        reminderService.remindDue(java.time.LocalDateTime.now().plusDays(5));
        assertThat(reminders(kid)).as("one reminder per release").isEqualTo(1);
    }

    @Test
    @DisplayName("§3.7g: chế độ mặc định OPTIONAL không bị nhắc; đã bấm 'Đã xem' cũng không bị nhắc")
    void optionalOrAcknowledgedReportsAreNotReminded() throws Exception {
        Fixture f = new Fixture();
        Kid kid = f.releaseWith(8);
        assertThat(f.releasedFor(kid).get("acknowledgementMode").asText()).isEqualTo("OPTIONAL");

        reminderService.remindDue(java.time.LocalDateTime.now().plusDays(10));

        assertThat(reminders(kid)).isZero();
    }

    private long reminders(Kid kid) {
        return notificationRepository.findAll().stream()
                .filter(n -> kid.parentUser().getId().equals(n.getRecipientUserId()))
                .filter(n -> "Report card to confirm".equals(n.getTitle()) || "Học bạ cần xác nhận".equals(n.getTitle()))
                .count();
    }

    @Test
    @DisplayName("H5: so sánh theo lớp / giáo viên / chi nhánh trong kỳ — chỉ nhân sự học vụ, đúng trung tâm")
    void comparisonAcrossClassesTeachersAndBranches() throws Exception {
        Fixture f = new Fixture();
        f.releaseWith(10);
        f.releaseWith(6);
        f.releaseWith(6);

        MvcResult byClass = send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/report-compare?groupBy=class"), f.owner, null);
        assertThat(status(byClass)).as(body(byClass)).isEqualTo(200);
        JsonNode rows = JSON.readTree(body(byClass));
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("label").asText()).isEqualTo(f.clazz.getClassName());
        assertThat(rows.get(0).get("students").asInt()).isEqualTo(3);
        assertThat(rows.get(0).get("released").asInt()).isEqualTo(3);
        assertThat(rows.get(0).get("averageOverall").asDouble()).isEqualTo(0.73);
        assertThat(rows.get(0).get("promotedPct").isNull()).as("this framework has no promote flag").isTrue();

        MvcResult byBranch = send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/report-compare?groupBy=branch"), f.owner, null);
        assertThat(JSON.readTree(body(byBranch)).get(0).get("label").asText()).isEqualTo(f.root.getName());

        assertThat(status(send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/report-compare"), f.teacher, null))).isEqualTo(403);
        User stranger = ownerUserOf(rootCenter("Other" + uid()));
        assertThat(status(send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/academic-periods/" + f.periodId + "/report-compare"), stranger, null))).isEqualTo(404);
    }

    @Autowired com.moovpark.moovparkbackend.repositories.LeadRepository leadRepository;
    @Autowired com.moovpark.moovparkbackend.repositories.PlacementTestRepository placementTestRepository;

    @Test
    @DisplayName("§4.4: chưa có kỳ trước thì kiểm tra đầu vào chấm theo khung cùng dòng là mốc 'kỳ trước' của radar; có kỳ trước thì dùng kỳ trước")
    void thePlacementResultIsTheBaselineForTheFirstReportCard() throws Exception {
        Fixture f = new Fixture();
        Kid kid = f.newKid();
        Lead lead = leadRepository.save(Lead.builder().partnerId(f.root.getId()).sourcePartnerId(f.root.getId())
                .assignedPartnerId(f.root.getId()).parentName("Parent " + uid()).parentPhone("09" + uid().replaceAll("[^0-9]", "0"))
                .childName("Child " + uid()).build());
        registrationRequestRepository.save(RegistrationRequest.builder().studentId(kid.student().getId()).classId(f.clazz.getId())
                .partnerId(f.root.getId()).leadId(lead.getId()).status(com.moovpark.moovparkbackend.models.enums.RegistrationStatus.CONFIRMED)
                .requestedAt(java.time.LocalDateTime.now()).build());
        var definition = JSON.readValue(FRAMEWORK, com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition.class);
        var calc = new com.moovpark.moovparkbackend.assessment.AssessmentEngine().compute(definition,
                com.moovpark.moovparkbackend.assessment.AssessmentEngine.Input.of(List.of(
                        com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry.score("speaking", new java.math.BigDecimal("5")),
                        com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry.score("writing", new java.math.BigDecimal("4")),
                        com.moovpark.moovparkbackend.assessment.AssessmentEngine.Entry.score("listening", new java.math.BigDecimal("6")))));
        placementTestRepository.save(PlacementTest.builder().rootTenantId(f.root.getId()).partnerId(f.root.getId()).leadId(lead.getId())
                .courseId(f.course.getId()).frameworkId(f.frameworkId).scheduledAt(java.time.LocalDateTime.now().minusDays(30))
                .status(com.moovpark.moovparkbackend.models.enums.PlacementTestStatus.COMPLETED).resultCalc(calc)
                .completedAt(java.time.LocalDateTime.now().minusDays(30)).build());

        f.releaseFor(kid, 9);

        JsonNode released = f.releasedFor(kid);
        assertThat(released.get("previousKind").asText()).isEqualTo("PLACEMENT");
        assertThat(released.at("/radar/0/code").asText()).isEqualTo("speaking");
        assertThat(released.at("/radar/0/previous").asDouble()).isEqualTo(0.5);
        assertThat(released.at("/radar/1/previous").asDouble()).isEqualTo(0.4);
        assertThat(released.at("/radar/0/value").asDouble()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("Layout: khối biểu đồ hợp lệ, ảnh chữ ký không được trỏ vào tệp máy chủ (file:) hay thư mục cha")
    void layoutValidationAcceptsChartBlocksAndRejectsRemoteSignatureImages() throws Exception {
        Fixture f = new Fixture();
        String ok = "{\"blocks\":[{\"type\":\"RADAR\"},{\"type\":\"ATTENDANCE\"},{\"type\":\"PROGRESS_CHART\"},"
                + "{\"type\":\"SIGNATURES\",\"signers\":[{\"title\":{\"en\":\"Director\"},\"imageUrl\":\"/uploads/sig.png\"}]}]}";
        assertThat(status(send(post("/api/report-layouts"), f.owner, "{\"name\":\"ok\",\"layout\":" + ok + "}"))).isEqualTo(201);

        String remote = ok.replace("/uploads/sig.png", "file:///etc/passwd");
        MvcResult bad = send(post("/api/report-layouts"), f.owner, "{\"name\":\"bad\",\"layout\":" + remote + "}");
        assertThat(status(bad)).isEqualTo(400);
        assertThat(body(bad)).contains("LAYOUT_INVALID");
    }
}
