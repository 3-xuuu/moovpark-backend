package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.talent.TalentClassExpiryJob;
import com.moovpark.moovparkbackend.services.talent.TalentClassTakeService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Talent Phase 2c: phụ huynh đăng lớp công khai, bộ lọc rủi ro + hàng duyệt, "Nhận lớp" (tổ chức Lite và gia sư), phụ huynh chọn
 * qua token, lộ liên hệ đúng người, hết hạn 30 ngày, phân quyền. Add-on Talent mock như TalentLiteIT: Lite phải tự qua cổng.
 */
class TalentParentClassIT extends RoleAuditTestSupport {

    private static final String PARENT_NAME = "Phu Huynh Bi Mat";
    private static final String PARENT_PHONE = "0987654321";
    private static final Pattern LINK = Pattern.compile("/classes/respond/([A-Za-z0-9_-]+)");

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean BotVerificationService bots;
    @SpyBean LeadIntakeRateLimiter limiter;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Autowired TalentClassRepository classes;
    @Autowired TalentClassTakeRepository takes;
    @Autowired TalentClassTokenRepository tokenRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired TalentClassExpiryJob expiryJob;
    @Autowired TalentClassTakeService takeService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @BeforeEach
    void openLimiter() {
        // Một context dùng chung nên hạn mức theo IP của cả lớp test cộng dồn; test hạn mức tự đóng lại bằng doReturn(false).
        doReturn(true).when(limiter).tryAcquirePublicIntake(anyString(), anyString());
        doReturn(true).when(limiter).tryAcquireVerification(anyString(), anyString());
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private Partner liteOrg(boolean verified) {
        String email = "lite-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Trung tam " + uid()).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE)
                .orgType(TalentOrgType.TUTOR_CENTER).status(PartnerStatus.ACTIVATE).email(email).slug("lite-" + uid())
                .verifiedAt(verified ? LocalDateTime.now() : null).build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private String employerBearer(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private TalentProfile tutor(String fullName, boolean verified) {
        return profileRepository.save(TalentProfile.builder().email("tutor-" + uid() + "@test.local").fullName(fullName)
                .phone("0911111111").identityVerifiedAt(verified ? LocalDateTime.now() : null).build());
    }

    private String tutorBearer(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "profileId", p.getId(), "email", p.getEmail()));
    }

    private String adminBearer() {
        return bearer(user("sysadmin", UserRole.SYSTEM_ADMIN));
    }

    private Map<String, Object> body(String email, String province) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("parentName", PARENT_NAME);
        m.put("parentPhone", PARENT_PHONE);
        m.put("parentEmail", email);
        m.put("subject", "MATH");
        m.put("gradeLevels", List.of("LOWER_SECONDARY"));
        m.put("scheduleSlots", List.of("MON_EVENING", "WED_EVENING"));
        m.put("online", false);
        m.put("province", province);
        m.put("district", "Quan 1");
        m.put("feeAmount", 200_000);
        m.put("feeUnit", "SESSION");
        m.put("feeCurrency", "VND");
        m.put("note", "Be hoc lop 9, can gia su kien nhan.");
        m.put("consent", true);
        return m;
    }

    private ResultActions submit(Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/public/talent/classes").contentType("application/json")
                .content(objectMapper.writeValueAsString(body)));
    }

    private JsonNode submitOk(Map<String, Object> body) throws Exception {
        String res = submit(body).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res);
    }

    private static String parentEmail() {
        return "parent-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    private static String province() {
        return "Prov-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Lớp sạch, lên bảng tin ngay. */
    private JsonNode publishedClass(String email, String province) throws Exception {
        JsonNode r = submitOk(body(email, province));
        assertThat(r.get("status").asText()).isEqualTo("PUBLISHED");
        return r;
    }

    /** Token thô trong link của các thư tới {@code email}; đợi tới khi có ít nhất {@code count} thư. Mọi token cùng quyền. */
    private List<String> tokensFor(String email, int count) {
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000).atLeast(count)).sendEmail(eq(email), anyString(), html.capture());
        List<String> out = new ArrayList<>();
        for (String h : html.getAllValues()) {
            Matcher m = LINK.matcher(h);
            if (m.find()) out.add(m.group(1));
        }
        return out;
    }

    private String tokenFromEmail(String email, int count) {
        List<String> all = tokensFor(email, count);
        assertThat(all).as("emails to %s must carry manage links", email).isNotEmpty();
        return all.get(all.size() - 1);
    }

    private ResultActions respond(String token) throws Exception {
        return mockMvc.perform(get("/api/public/talent/classes/respond/" + token));
    }

    private ResultActions act(String token, String path) throws Exception {
        return mockMvc.perform(post("/api/public/talent/classes/respond/" + token + path));
    }

    private int takeAsTutor(TalentProfile t, int classId) throws Exception {
        String res = mockMvc.perform(post("/api/talent/classes/" + classId + "/take").header("Authorization", tutorBearer(t)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("takeId").asInt();
    }

    private JsonNode takeAsEmployer(Partner org, int classId) throws Exception {
        String res = mockMvc.perform(post("/api/talent/employer/classes/" + classId + "/take").header("Authorization", employerBearer(org)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res);
    }

    // ───────────────────────────── đăng lớp ─────────────────────────────

    @Test
    @DisplayName("Lớp sạch lên bảng tin ngay; DTO công khai không lộ tên, SĐT, email phụ huynh hay địa chỉ")
    void cleanClassAutoPublishesAndPublicDtoNeverLeaksParentContact() throws Exception {
        String prov = province();
        String email = parentEmail();
        JsonNode r = publishedClass(email, prov);

        String list = mockMvc.perform(get("/api/public/talent/classes").param("province", prov))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].subject").value("MATH"))
                .andExpect(jsonPath("$.content[0].gradeLevels[0]").value("LOWER_SECONDARY"))
                .andExpect(jsonPath("$.content[0].scheduleSlots.length()").value(2))
                .andExpect(jsonPath("$.content[0].district").value("Quan 1"))
                .andExpect(jsonPath("$.content[0].feeAmount").value(200000))
                .andExpect(jsonPath("$.content[0].parentName").doesNotExist())
                .andExpect(jsonPath("$.content[0].parentPhone").doesNotExist())
                .andExpect(jsonPath("$.content[0].parentEmail").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String detailBySlug = mockMvc.perform(get("/api/public/talent/classes/" + r.get("slug").asText()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.note").value("Be hoc lop 9, can gia su kien nhan."))
                .andReturn().getResponse().getContentAsString();
        String detailById = mockMvc.perform(get("/api/public/talent/classes/" + r.get("id").asInt()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        for (String json : List.of(list, detailBySlug, detailById, r.toString())) {
            assertThat(json).doesNotContain(PARENT_NAME).doesNotContain(PARENT_PHONE).doesNotContain(email)
                    .doesNotContain("parentName").doesNotContain("parentPhone").doesNotContain("parentEmail").doesNotContain("token");
        }
        TalentClass stored = classes.findById(r.get("id").asInt()).orElseThrow();
        assertThat(stored.getExpiresAt()).isBetween(LocalDateTime.now().plusDays(29), LocalDateTime.now().plusDays(31));
        assertThat(stored.isPublic()).isTrue();
        // Liên hệ mã hoá at rest: cột thô không chứa SĐT.
        String rawPhone = jdbc.queryForObject("select parent_phone from talent_classes where id = ?", String.class, stored.getId());
        assertThat(rawPhone).doesNotContain(PARENT_PHONE);
    }

    @Test
    @DisplayName("Validate có cấu trúc: môn, khối, lịch, khu vực/online, học phí, SĐT, email, đồng ý")
    void structuredValidation() throws Exception {
        String prov = province();
        Map<String, Object> ok = body(parentEmail(), prov);
        submit(ok).andExpect(status().isOk());

        java.util.function.Function<Consumer, Map<String, Object>> with = change -> {
            Map<String, Object> m = body(parentEmail(), prov);
            change.accept(m);
            return m;
        };
        submit(with.apply(m -> m.put("subject", "BASKET_WEAVING"))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("subject", "MATH,ENGLISH"))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("gradeLevels", List.of()))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("gradeLevels", List.of("GRADE_99")))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("scheduleSlots", List.of("FUNDAY_MORNING")))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("scheduleSlots", List.of()))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.remove("province"))).andExpect(status().isBadRequest()); // không online thì cần tỉnh
        submit(with.apply(m -> m.put("feeAmount", 0))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("feeUnit", "YEAR"))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("feeCurrency", "BTC"))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("parentPhone", "abc"))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("parentEmail", "not-an-email"))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("note", "x".repeat(601)))).andExpect(status().isBadRequest());
        submit(with.apply(m -> m.put("consent", false))).andExpect(status().isBadRequest());
        // Online không cần tỉnh; môn "Khác" tự gõ được nhận.
        submit(with.apply(m -> { m.put("online", true); m.remove("province"); m.remove("district"); m.put("subject", "OTHER:Co vua"); }))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Bộ lọc rủi ro: gắn cờ thì vào hàng duyệt, không lên bảng tin; admin duyệt thì lên; từ chối thì có lý do")
    void flaggedClassGoesToModerationQueue() throws Exception {
        String prov = province();
        String email = parentEmail();
        Map<String, Object> flagged = body(email, prov);
        flagged.put("note", "Goi toi 0901234567 de trao doi, hoac them zalo");
        JsonNode r = submitOk(flagged);
        assertThat(r.get("status").asText()).isEqualTo("PENDING_REVIEW");
        int id = r.get("id").asInt();

        mockMvc.perform(get("/api/public/talent/classes").param("province", prov)).andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(get("/api/public/talent/classes/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/public/talent/classes/" + r.get("slug").asText())).andExpect(status().isNotFound());

        String admin = adminBearer();
        String queue = mockMvc.perform(get("/api/admin/talent/moderation/classes?size=200").header("Authorization", admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode item = null;
        for (JsonNode n : objectMapper.readTree(queue).get("content")) if (n.get("id").asInt() == id) item = n;
        assertThat(item).isNotNull();
        assertThat(item.get("riskFlags").toString()).contains("CONTACT_IN_TEXT");
        assertThat(item.get("parent").get("phone").asText()).isEqualTo(PARENT_PHONE); // người duyệt thấy liên hệ để kiểm tra

        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + id + "/approve").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"));
        mockMvc.perform(get("/api/public/talent/classes/" + id)).andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + id + "/approve").header("Authorization", admin))
                .andExpect(status().isBadRequest());

        // Từ chối: cần lý do, gỡ khỏi bảng tin, báo phụ huynh.
        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + id + "/reject").header("Authorization", admin)
                .contentType("application/json").content("{\"reason\":\"\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + id + "/reject").header("Authorization", admin)
                .contentType("application/json").content("{\"reason\":\"Noi dung khong phu hop\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        mockMvc.perform(get("/api/public/talent/classes/" + id)).andExpect(status().isNotFound());
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000)).sendEmail(eq(email), eq("Lớp của bạn chưa được đăng"), html.capture());
        assertThat(html.getValue()).contains("Noi dung khong phu hop");
    }

    @Test
    @DisplayName("Cờ: từ cấm, học phí bất thường, đăng lặp ghi chú dài; tên chứa SĐT")
    void otherRiskFlags() throws Exception {
        String prov = province();
        Map<String, Object> banned = body(parentEmail(), prov);
        banned.put("note", "Day kem la viec nhe luong cao cho gia su");
        assertFlag(banned, "BANNED_WORDS");

        Map<String, Object> absurd = body(parentEmail(), prov);
        absurd.put("feeAmount", 9_000_000);
        assertFlag(absurd, "ABSURD_FEE");

        Map<String, Object> cheap = body(parentEmail(), prov);
        cheap.put("feeAmount", 1000);
        assertFlag(cheap, "ABSURD_FEE");

        Map<String, Object> nameContact = body(parentEmail(), prov);
        nameContact.put("parentName", "Chi Lan 0901234567");
        assertFlag(nameContact, "CONTACT_IN_TEXT");

        String longNote = "Can tim gia su day Toan lop 9 co kinh nghiem on thi vao 10, ma yeu cau " + uid() + uid() + " rat chi tiet";
        Map<String, Object> first = body(parentEmail(), prov);
        first.put("note", longNote);
        assertThat(submitOk(first).get("status").asText()).isEqualTo("PUBLISHED");
        Map<String, Object> copy = body(parentEmail(), prov);
        copy.put("note", longNote);
        assertFlag(copy, "DUPLICATE_CONTENT");
    }

    private void assertFlag(Map<String, Object> body, String code) throws Exception {
        JsonNode r = submitOk(body);
        assertThat(r.get("status").asText()).isEqualTo("PENDING_REVIEW");
        String flags = jdbc.queryForObject("select risk_flags from talent_classes where id = ?", String.class, r.get("id").asInt());
        assertThat(flags).contains(code);
    }

    @Test
    @DisplayName("Lọc bảng tin theo môn, khối, khu vực, online, học phí")
    void boardFilters() throws Exception {
        String prov = province();
        Map<String, Object> math = body(parentEmail(), prov);
        Map<String, Object> eng = body(parentEmail(), prov);
        eng.put("subject", "ENGLISH"); eng.put("gradeLevels", List.of("PRIMARY")); eng.put("feeAmount", 400_000);
        Map<String, Object> onl = body(parentEmail(), prov);
        onl.put("subject", "IELTS"); onl.put("online", true); onl.put("feeAmount", 600_000); onl.put("feeUnit", "HOUR");
        for (var m : List.of(math, eng, onl)) submitOk(m);
        String base = "/api/public/talent/classes?province=" + prov;
        mockMvc.perform(get(base)).andExpect(jsonPath("$.content.length()").value(3));
        mockMvc.perform(get(base + "&subject=MATH")).andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get(base + "&grade=PRIMARY")).andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].subject").value("ENGLISH"));
        mockMvc.perform(get(base + "&online=true")).andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].subject").value("IELTS"));
        mockMvc.perform(get(base + "&online=false")).andExpect(jsonPath("$.content.length()").value(2));
        mockMvc.perform(get(base + "&feeMin=300000&feeMax=500000")).andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get(base + "&feeUnit=HOUR")).andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(get(base + "&district=quan 1")).andExpect(jsonPath("$.content.length()").value(3)); // không phân biệt hoa thường
        mockMvc.perform(get(base + "&grade=NOPE")).andExpect(status().isBadRequest());
        mockMvc.perform(get(base + "&subject=NOPE")).andExpect(status().isBadRequest());
        mockMvc.perform(get(base + "&page=-1")).andExpect(status().isBadRequest());
    }

    // ───────────────────────────── chống lạm dụng ─────────────────────────────

    @Test
    @DisplayName("Honeypot, hạn mức IP, Turnstile và trần số lớp mở của một email: không lưu gì khi bị chặn")
    void abuseGuards() throws Exception {
        String prov = province();
        long before = classes.count();
        Map<String, Object> bot = body(parentEmail(), prov);
        bot.put("website", "http://spam.example");
        submit(bot).andExpect(status().isOk()); // giả vờ thành công, không lưu
        assertThat(classes.count()).isEqualTo(before);

        doReturn(false).when(limiter).tryAcquirePublicIntake(anyString(), eq("talent-class-submit"));
        clearInvocations(bots);
        submit(body(parentEmail(), prov)).andExpect(status().isTooManyRequests());
        verifyNoInteractions(bots);
        assertThat(classes.count()).isEqualTo(before);
        doReturn(true).when(limiter).tryAcquirePublicIntake(anyString(), anyString());

        doThrow(new com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException())
                .when(bots).verify(any(), eq("talent_class_submit"), any(), any());
        submit(body(parentEmail(), prov)).andExpect(status().isBadRequest());
        assertThat(classes.count()).isEqualTo(before);
        doNothing().when(bots).verify(any(), eq("talent_class_submit"), any(), any());

        String email = parentEmail();
        for (int i = 0; i < 3; i++) submit(body(email, prov)).andExpect(status().isOk());
        submit(body(email, prov)).andExpect(status().isTooManyRequests());
        assertThat(classes.count()).isEqualTo(before + 3);
    }

    // ───────────────────────────── nhận lớp ─────────────────────────────

    @Test
    @DisplayName("Tổ chức Lite nhận lớp: tạo tin nháp điền sẵn môn và khối; phụ huynh được báo kèm link, không lộ liên hệ bên nhận")
    void liteEmployerTakeCreatesPrefilledDraft() throws Exception {
        String email = parentEmail();
        JsonNode cls = publishedClass(email, province());
        int classId = cls.get("id").asInt();
        Partner org = liteOrg(true);

        JsonNode res = takeAsEmployer(org, classId);
        assertThat(res.get("status").asText()).isEqualTo("PENDING");
        var draft = jobPostRepository.findById(res.get("jobPostId").asInt()).orElseThrow();
        assertThat(draft.getStatus()).isEqualTo(JobPostStatus.DRAFT);
        assertThat(draft.getPartnerId()).isEqualTo(org.getId());
        assertThat(draft.getSubjects()).isEqualTo("MATH");
        assertThat(draft.getGradeLevels()).isEqualTo("LOWER_SECONDARY");
        assertThat(draft.getScheduleSlots()).isEqualTo("MON_EVENING,WED_EVENING");
        assertThat(draft.getTitle()).contains("Toán");
        assertThat(draft.getContactName()).isNull();
        assertThat(draft.getContactPhone()).isNull();
        assertThat(draft.getDescription() + draft.getTitle()).doesNotContain(PARENT_NAME).doesNotContain(PARENT_PHONE).doesNotContain(email);
        var take = takes.findById(res.get("takeId").asInt()).orElseThrow();
        assertThat(take.getTakerType()).isEqualTo(TalentClassTakerType.EMPLOYER);
        assertThat(take.getTakerRef()).isEqualTo(org.getId());
        assertThat(take.getJobPostId()).isEqualTo(draft.getId());

        // Một lượt mỗi (lớp, bên nhận): bấm lại không tạo tin nháp thứ hai.
        long drafts = jobPostRepository.count();
        mockMvc.perform(post("/api/talent/employer/classes/" + classId + "/take").header("Authorization", employerBearer(org)))
                .andExpect(status().isBadRequest());
        assertThat(jobPostRepository.count()).isEqualTo(drafts);

        // Thư báo phụ huynh: tên tổ chức + huy hiệu + link; không SĐT/email tổ chức.
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000).times(2)).sendEmail(eq(email), anyString(), html.capture());
        String taken = html.getAllValues().stream().filter(h -> h.contains(org.getName())).findFirst().orElseThrow();
        assertThat(taken).contains("Đã xác minh").contains("/classes/respond/").doesNotContain(org.getEmail());

        // Danh sách của tổ chức: chưa được chọn thì chưa có liên hệ.
        mockMvc.perform(get("/api/talent/employer/classes/takes").header("Authorization", employerBearer(org)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].takeId").value(take.getId()))
                .andExpect(jsonPath("$[0].jobPostId").value(draft.getId()))
                .andExpect(jsonPath("$[0].parentContact").doesNotExist())
                .andExpect(jsonPath("$[0].clazz.slug").value(cls.get("slug").asText()));
    }

    @Test
    @DisplayName("Gia sư nhận lớp: chỉ có lượt nhận, không tin nháp; phụ huynh thấy tên rút gọn + huy hiệu danh tính")
    void tutorTakeHasNoJobPost() throws Exception {
        String email = parentEmail();
        JsonNode cls = publishedClass(email, province());
        int classId = cls.get("id").asInt();
        TalentProfile t = tutor("Nguyễn Văn An", true);
        long jobs = jobPostRepository.count();

        int takeId = takeAsTutor(t, classId);
        assertThat(jobPostRepository.count()).isEqualTo(jobs);
        assertThat(takes.findById(takeId).orElseThrow().getJobPostId()).isNull();
        mockMvc.perform(post("/api/talent/classes/" + classId + "/take").header("Authorization", tutorBearer(t)))
                .andExpect(status().isBadRequest());

        String token = tokenFromEmail(email, 2);
        String view = respond(token).andExpect(status().isOk())
                .andExpect(jsonPath("$.takers.length()").value(1))
                .andExpect(jsonPath("$.takers[0].takerType").value("TUTOR"))
                .andExpect(jsonPath("$.takers[0].displayName").value("Nguyễn A."))
                .andExpect(jsonPath("$.takers[0].verified").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(view).doesNotContain("Văn An").doesNotContain(t.getEmail()).doesNotContain("0911111111");
        mockMvc.perform(get("/api/talent/class-takes").header("Authorization", tutorBearer(t)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].parentContact").doesNotExist())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    @DisplayName("Trần số người nhận một lớp (mặc định 5, cấu hình theo lớp); lượt bị loại nhường chỗ")
    void takeCap() throws Exception {
        String email = parentEmail();
        JsonNode cls = publishedClass(email, province());
        int classId = cls.get("id").asInt();
        assertThat(classes.findById(classId).orElseThrow().getMaxTakes()).isEqualTo(5);
        jdbc.update("update talent_classes set max_takes = 2 where id = ?", classId);

        TalentProfile a = tutor("An Binh", false), b = tutor("Bao Chau", false), c = tutor("Cuong Dung", false);
        int takeA = takeAsTutor(a, classId);
        takeAsTutor(b, classId);
        mockMvc.perform(post("/api/talent/classes/" + classId + "/take").header("Authorization", tutorBearer(c)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_CLASS_FULL"));

        // Phụ huynh bấm "Không phù hợp" thì chỗ trống lại.
        String token = tokenFromEmail(email, 3);
        act(token, "/takes/" + takeA + "/decline").andExpect(status().isOk());
        takeAsTutor(c, classId);
    }

    @Test
    @DisplayName("Hạn mức nhận lớp mỗi bên mỗi ngày: vượt thì 429, không tạo lượt")
    void dailyTakeLimit() throws Exception {
        Object target = AopProxyUtils.getSingletonTarget(takeService);
        ReflectionTestUtils.setField(target, "dailyLimit", 2);
        try {
            TalentProfile t = tutor("Dai Han", false);
            int c1 = publishedClass(parentEmail(), province()).get("id").asInt();
            int c2 = publishedClass(parentEmail(), province()).get("id").asInt();
            int c3 = publishedClass(parentEmail(), province()).get("id").asInt();
            takeAsTutor(t, c1);
            takeAsTutor(t, c2);
            mockMvc.perform(post("/api/talent/classes/" + c3 + "/take").header("Authorization", tutorBearer(t)))
                    .andExpect(status().isTooManyRequests());
            assertThat(takes.findByTakerTypeAndTakerRefOrderByCreatedAtDesc(TalentClassTakerType.TUTOR, t.getId())).hasSize(2);
        } finally {
            ReflectionTestUtils.setField(target, "dailyLimit", 30);
        }
    }

    @Test
    @DisplayName("Không nhận được lớp chờ duyệt, đã đóng, đã đầy hay không tồn tại")
    void cannotTakeClosedClasses() throws Exception {
        TalentProfile t = tutor("Khong Nhan", false);
        Map<String, Object> flagged = body(parentEmail(), province());
        flagged.put("note", "zalo 0901234567");
        int pending = submitOk(flagged).get("id").asInt();
        mockMvc.perform(post("/api/talent/classes/" + pending + "/take").header("Authorization", tutorBearer(t)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_CLASS_NOT_OPEN"));
        mockMvc.perform(post("/api/talent/classes/999999999/take").header("Authorization", tutorBearer(t)))
                .andExpect(status().isNotFound());
    }

    // ───────────────────────────── phụ huynh chọn ─────────────────────────────

    @Test
    @DisplayName("Chọn người: lớp FILLED, liên hệ phụ huynh chỉ tới người được chọn (màn + thư), người khác NOT_SELECTED, ngừng nhận")
    void chooseRevealsContactOnlyToChosenTaker() throws Exception {
        String email = parentEmail();
        JsonNode cls = publishedClass(email, province());
        int classId = cls.get("id").asInt();
        Partner org = liteOrg(false);
        TalentProfile tutorProfile = tutor("Tran Thi Mai", false);
        JsonNode orgTake = takeAsEmployer(org, classId);
        int tutorTake = takeAsTutor(tutorProfile, classId);

        // Trước khi chọn: không ai thấy liên hệ.
        mockMvc.perform(get("/api/talent/class-takes").header("Authorization", tutorBearer(tutorProfile)))
                .andExpect(jsonPath("$[0].parentContact").doesNotExist());
        mockMvc.perform(get("/api/talent/employer/classes/takes").header("Authorization", employerBearer(org)))
                .andExpect(jsonPath("$[0].parentContact").doesNotExist());

        String token = tokenFromEmail(email, 3);
        respond(token).andExpect(status().isOk()).andExpect(jsonPath("$.takers.length()").value(2));
        // Chọn lượt không thuộc lớp này: 404.
        JsonNode other = publishedClass(parentEmail(), province());
        int foreignTake = takeAsTutor(tutor("Nguoi Khac", false), other.get("id").asInt());
        act(token, "/takes/" + foreignTake + "/choose").andExpect(status().isNotFound());

        act(token, "/takes/" + tutorTake + "/choose").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FILLED"));
        assertThat(classes.findById(classId).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.FILLED);
        assertThat(takes.findById(tutorTake).orElseThrow().getStatus()).isEqualTo(TalentClassTakeStatus.CHOSEN);
        assertThat(takes.findById(orgTake.get("takeId").asInt()).orElseThrow().getStatus()).isEqualTo(TalentClassTakeStatus.NOT_SELECTED);
        // Hết hiện trên bảng tin, ngừng nhận lớp.
        mockMvc.perform(get("/api/public/talent/classes/" + classId)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/talent/classes/" + classId + "/take").header("Authorization", tutorBearer(tutor("Tre Qua", false))))
                .andExpect(status().isBadRequest());
        act(token, "/takes/" + tutorTake + "/choose").andExpect(status().isBadRequest());

        // Liên hệ chỉ ở màn của người được chọn.
        mockMvc.perform(get("/api/talent/class-takes").header("Authorization", tutorBearer(tutorProfile)))
                .andExpect(jsonPath("$[0].status").value("CHOSEN"))
                .andExpect(jsonPath("$[0].parentContact.name").value(PARENT_NAME))
                .andExpect(jsonPath("$[0].parentContact.phone").value(PARENT_PHONE))
                .andExpect(jsonPath("$[0].parentContact.email").value(email));
        String orgView = mockMvc.perform(get("/api/talent/employer/classes/takes").header("Authorization", employerBearer(org)))
                .andExpect(jsonPath("$[0].status").value("NOT_SELECTED")).andExpect(jsonPath("$[0].parentContact").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(orgView).doesNotContain(PARENT_PHONE).doesNotContain(PARENT_NAME);

        // Thư: chỉ người được chọn nhận SĐT.
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000)).sendEmail(eq(tutorProfile.getEmail()), anyString(), html.capture());
        assertThat(html.getValue()).contains(PARENT_PHONE).contains(PARENT_NAME);
        verify(emailService, never()).sendEmail(eq(org.getEmail()), anyString(), contains(PARENT_PHONE));
    }

    @Test
    @DisplayName("Không phù hợp, đóng lớp, xoá lớp và dữ liệu")
    void declineCloseAndErase() throws Exception {
        String email = parentEmail();
        int classId = publishedClass(email, province()).get("id").asInt();
        TalentProfile a = tutor("Anh Em", false), b = tutor("Bao Bi", false);
        int takeA = takeAsTutor(a, classId);
        int takeB = takeAsTutor(b, classId);
        String token = tokenFromEmail(email, 3);

        act(token, "/takes/" + takeA + "/decline").andExpect(status().isOk());
        assertThat(takes.findById(takeA).orElseThrow().getStatus()).isEqualTo(TalentClassTakeStatus.DECLINED);
        act(token, "/takes/" + takeA + "/choose").andExpect(status().isBadRequest()); // đã loại thì không chọn lại

        act(token, "/close").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
        assertThat(takes.findById(takeB).orElseThrow().getStatus()).isEqualTo(TalentClassTakeStatus.NOT_SELECTED);
        mockMvc.perform(get("/api/public/talent/classes/" + classId)).andExpect(status().isNotFound());
        act(token, "/close").andExpect(status().isOk()); // bấm lại không lỗi
        act(token, "/takes/" + takeB + "/choose").andExpect(status().isBadRequest());

        act(token, "/erase").andExpect(status().isOk());
        assertThat(classes.findById(classId)).isEmpty();
        assertThat(takes.findById(takeA)).isEmpty();
        respond(token).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from talent_class_tokens where class_id = ?", Integer.class, classId)).isZero();
    }

    // ───────────────────────────── token ─────────────────────────────

    @Test
    @DisplayName("Token: ngẫu nhiên, chỉ lưu hash, hết hạn thì bị từ chối, rác thì 404, không chéo giữa các lớp")
    void tokensAreHashedAndExpire() throws Exception {
        String email = parentEmail();
        int classId = publishedClass(email, province()).get("id").asInt();
        String token = tokenFromEmail(email, 1);
        assertThat(token.length()).isGreaterThanOrEqualTo(40);

        List<String> hashes = jdbc.queryForList("select token_hash from talent_class_tokens where class_id = ?", String.class, classId);
        assertThat(hashes).hasSize(1);
        assertThat(hashes.get(0)).hasSize(64).isNotEqualTo(token).doesNotContain(token);
        assertThat(jdbc.queryForObject("select count(*) from talent_class_tokens where token_hash = ?", Integer.class, token)).isZero();

        respond(token).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(classId))
                .andExpect(jsonPath("$.token").doesNotExist());
        respond("a".repeat(43)).andExpect(status().isNotFound());
        respond("short").andExpect(status().isNotFound());
        act(token.substring(0, token.length() - 1) + (token.endsWith("A") ? "B" : "A"), "/close").andExpect(status().isNotFound());
        assertThat(classes.findById(classId).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.PUBLISHED);

        jdbc.update("update talent_class_tokens set expires_at = ? where class_id = ?", LocalDateTime.now().minusMinutes(1), classId);
        respond(token).andExpect(status().isNotFound());
        act(token, "/close").andExpect(status().isNotFound());
        act(token, "/erase").andExpect(status().isNotFound());
        assertThat(classes.findById(classId)).isPresent();
    }

    @Test
    @DisplayName("Mỗi email phụ huynh có token mới; token cũ vẫn dùng được tới hạn; hạn token dài hơn đời lớp")
    void eachEmailCarriesItsOwnToken() throws Exception {
        String email = parentEmail();
        int classId = publishedClass(email, province()).get("id").asInt();
        takeAsTutor(tutor("Hai Token", false), classId);
        List<String> both = tokensFor(email, 2);
        assertThat(both).hasSize(2);
        String t1 = both.get(0), t2 = both.get(1);
        assertThat(t1).isNotEqualTo(t2);
        respond(t1).andExpect(status().isOk());
        respond(t2).andExpect(status().isOk());
        var expiry = tokenRepository.findAll().stream().filter(t -> t.getClassId() == classId).map(t -> t.getExpiresAt()).toList();
        assertThat(expiry).allSatisfy(e -> assertThat(e).isAfter(classes.findById(classId).orElseThrow().getExpiresAt()));
    }

    // ───────────────────────────── hết hạn 30 ngày ─────────────────────────────

    @Test
    @DisplayName("Job hết hạn: lớp quá 30 ngày thành EXPIRED, ẩn khỏi bảng tin, lượt chờ NOT_SELECTED, token quá hạn bị dọn; chạy lại an toàn")
    void expiryJob() throws Exception {
        String email = parentEmail();
        String prov = province();
        int old = publishedClass(email, prov).get("id").asInt();
        int fresh = publishedClass(parentEmail(), prov).get("id").asInt();
        int takeId = takeAsTutor(tutor("Cho Het Han", false), old);
        Map<String, Object> flagged = body(parentEmail(), prov);
        flagged.put("note", "zalo 0901234567");
        int pending = submitOk(flagged).get("id").asInt();

        jdbc.update("update talent_classes set expires_at = ? where id in (?, ?)", LocalDateTime.now().minusMinutes(1), old, pending);
        jdbc.update("update talent_class_tokens set expires_at = ? where class_id = ?", LocalDateTime.now().minusMinutes(1), pending);
        // Quá hạn thì ẩn ngay cả khi job chưa chạy.
        mockMvc.perform(get("/api/public/talent/classes").param("province", prov)).andExpect(jsonPath("$.content.length()").value(1));

        int expired = expiryJob.expire(LocalDateTime.now());
        assertThat(expired).isGreaterThanOrEqualTo(2);
        assertThat(classes.findById(old).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.EXPIRED);
        assertThat(classes.findById(pending).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.EXPIRED);
        assertThat(classes.findById(fresh).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.PUBLISHED);
        assertThat(takes.findById(takeId).orElseThrow().getStatus()).isEqualTo(TalentClassTakeStatus.NOT_SELECTED);
        mockMvc.perform(get("/api/public/talent/classes/" + old)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from talent_class_tokens where class_id = ?", Integer.class, pending)).isZero();
        assertThat(expiryJob.expire(LocalDateTime.now())).isZero();
        // Admin không duyệt được lớp đã hết hạn.
        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + pending + "/approve").header("Authorization", adminBearer()))
                .andExpect(status().isBadRequest());
    }

    // ───────────────────────────── phân quyền ─────────────────────────────

    @Test
    @DisplayName("Chain: công khai ẩn danh; take cần đúng loại token; token lạ bị từ chối; admin route chỉ SYSTEM_ADMIN; token ứng viên trên /public coi như ẩn danh")
    void securityChain() throws Exception {
        String prov = province();
        int classId = publishedClass(parentEmail(), prov).get("id").asInt();
        Partner org = liteOrg(false);
        TalentProfile t = tutor("Phan Quyen", false);

        mockMvc.perform(get("/api/public/talent/classes")).andExpect(status().isOk());
        mockMvc.perform(get("/api/public/talent/classes/" + classId)).andExpect(status().isOk());
        // Token ứng viên trên API công khai: coi như ẩn danh (hành vi đã chốt), không 401.
        mockMvc.perform(get("/api/public/talent/classes").param("province", prov).header("Authorization", tutorBearer(t)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1));
        mockMvc.perform(post("/api/public/talent/classes").header("Authorization", tutorBearer(t)).contentType("application/json")
                .content(objectMapper.writeValueAsString(body(parentEmail(), prov)))).andExpect(status().isOk());

        // Không token.
        mockMvc.perform(post("/api/talent/classes/" + classId + "/take")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/talent/employer/classes/" + classId + "/take")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/talent/class-takes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/talent/employer/classes/takes")).andExpect(status().isUnauthorized());
        // Token loại kia: bị từ chối ở cả hai chiều.
        mockMvc.perform(post("/api/talent/classes/" + classId + "/take").header("Authorization", employerBearer(org)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/talent/employer/classes/" + classId + "/take").header("Authorization", tutorBearer(t)))
                .andExpect(status().isUnauthorized());
        // Admin route.
        mockMvc.perform(get("/api/admin/talent/moderation/classes")).andExpect(status().isUnauthorized());
        assertThat(mockMvc.perform(get("/api/admin/talent/moderation/classes").header("Authorization", employerBearer(org)))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
        assertThat(mockMvc.perform(get("/api/admin/talent/moderation/classes").header("Authorization", tutorBearer(t)))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
        assertThat(mockMvc.perform(get("/api/admin/talent/moderation/classes")
                .header("Authorization", bearer(ownerUserOf(rootCenter("not-admin"))))).andReturn().getResponse().getStatus()).isIn(401, 403);
        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + classId + "/reject").header("Authorization", tutorBearer(t))
                .contentType("application/json").content("{\"reason\":\"x\"}")).andExpect(status().is4xxClientError());
        assertThat(classes.findById(classId).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.PUBLISHED);
        // Cả hai loại token nhận lớp được khi đúng chain.
        takeAsEmployer(org, classId);
        takeAsTutor(t, classId);
    }

    @Test
    @DisplayName("Tổ chức Lite bị khoá không nhận được lớp")
    void suspendedEmployerCannotTake() throws Exception {
        int classId = publishedClass(parentEmail(), province()).get("id").asInt();
        Partner org = liteOrg(false);
        org.setStatus(PartnerStatus.SUSPENDED);
        partnerRepository.save(org);
        mockMvc.perform(post("/api/talent/employer/classes/" + classId + "/take").header("Authorization", employerBearer(org)))
                .andExpect(status().isUnauthorized());
        assertThat(takes.findByTakerTypeAndTakerRefOrderByCreatedAtDesc(TalentClassTakerType.EMPLOYER, org.getId())).isEmpty();
    }

    // ───────────────────────────── riêng tư ─────────────────────────────

    @Test
    @DisplayName("Xoá hồ sơ gia sư dọn các lượt nhận lớp của họ; lớp và lượt của người khác giữ nguyên")
    void erasingTutorRemovesTheirTakes() throws Exception {
        int classId = publishedClass(parentEmail(), province()).get("id").asInt();
        TalentProfile gone = tutor("Se Bi Xoa", false), stays = tutor("O Lai", false);
        takeAsTutor(gone, classId);
        int stayTake = takeAsTutor(stays, classId);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/talent/me")
                .header("Authorization", tutorBearer(gone)).contentType("application/json").content("{\"confirmation\":\"DELETE\"}"))
                .andExpect(status().isNoContent());
        assertThat(takes.findByTakerTypeAndTakerRefOrderByCreatedAtDesc(TalentClassTakerType.TUTOR, gone.getId())).isEmpty();
        assertThat(takes.findById(stayTake)).isPresent();
        assertThat(classes.findById(classId)).isPresent();
    }

    private interface Consumer extends java.util.function.Consumer<Map<String, Object>> {}

    // ───────────────────────────── thư báo người chưa được chọn ─────────────────────────────

    /** Thư (chủ đề + nội dung) gửi tới {@code to}, đợi đủ {@code expected} thư. */
    private List<String> mailsTo(String to, int expected) {
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000).times(expected)).sendEmail(eq(to), subject.capture(), html.capture());
        List<String> out = new ArrayList<>();
        for (int i = 0; i < expected; i++) out.add(subject.getAllValues().get(i) + "\n" + html.getAllValues().get(i));
        return out;
    }

    private void assertNoMoreMails(String to, int expected) {
        verify(emailService, org.mockito.Mockito.after(600).times(expected)).sendEmail(eq(to), anyString(), anyString());
    }

    @Test
    @DisplayName("Phụ huynh chọn một người: người chờ còn lại nhận thư lịch sự vi+en không có dữ liệu phụ huynh; người được chọn và người đã bị loại không nhận")
    void notChosenTakersAreToldWhenFilled() throws Exception {
        String email = parentEmail();
        int classId = publishedClass(email, province()).get("id").asInt();
        Partner org = liteOrg(false);
        TalentProfile chosen = tutor("Duoc Chon", false), waiting = tutor("Cho Tiep", false), declined = tutor("Bi Loai", false);
        takeAsEmployer(org, classId);
        int chosenTake = takeAsTutor(chosen, classId);
        takeAsTutor(waiting, classId);
        int declinedTake = takeAsTutor(declined, classId);
        String token = tokenFromEmail(email, 4);
        act(token, "/takes/" + declinedTake + "/decline").andExpect(status().isOk());

        act(token, "/takes/" + chosenTake + "/choose").andExpect(status().isOk());

        for (String to : List.of(org.getEmail(), waiting.getEmail())) {
            String mail = mailsTo(to, 1).get(0);
            assertThat(mail).contains("Lớp đã có người nhận").contains("Class filled").contains("/classes")
                    .doesNotContain(PARENT_NAME).doesNotContain(PARENT_PHONE).doesNotContain(email)
                    .doesNotContain("Duoc Chon").doesNotContain("respond");
        }
        // Người được chọn chỉ có thư "được chọn"; người đã bị phụ huynh loại không nhận thêm thư nào.
        assertThat(mailsTo(chosen.getEmail(), 1).get(0)).contains("được phụ huynh chọn").doesNotContain("Class filled");
        assertNoMoreMails(declined.getEmail(), 0);
        assertNoMoreMails(chosen.getEmail(), 1);
        assertNoMoreMails(waiting.getEmail(), 1);
    }

    @Test
    @DisplayName("Phụ huynh đóng lớp: người chờ nhận thư 'lớp đã đóng'; bấm đóng lại không gửi thêm")
    void notChosenTakersAreToldWhenClosed() throws Exception {
        String email = parentEmail();
        int classId = publishedClass(email, province()).get("id").asInt();
        TalentProfile a = tutor("Nguoi A", false), b = tutor("Nguoi B", false);
        takeAsTutor(a, classId);
        takeAsTutor(b, classId);
        String token = tokenFromEmail(email, 3);

        act(token, "/close").andExpect(status().isOk());
        act(token, "/close").andExpect(status().isOk());

        for (TalentProfile t : List.of(a, b)) {
            assertThat(mailsTo(t.getEmail(), 1).get(0)).contains("Lớp đã đóng").contains("Class closed")
                    .doesNotContain(PARENT_NAME).doesNotContain(PARENT_PHONE).doesNotContain(email);
            assertNoMoreMails(t.getEmail(), 1);
        }
    }

    @Test
    @DisplayName("Lớp hết hạn 30 ngày: người chờ nhận thư 'lớp đã đóng'; chạy job lần nữa không gửi thêm; lớp không có người chờ thì không có thư")
    void notChosenTakersAreToldWhenExpired() throws Exception {
        String prov = province();
        int old = publishedClass(parentEmail(), prov).get("id").asInt();
        TalentProfile waiting = tutor("Cho Het Han", false);
        takeAsTutor(waiting, old);
        jdbc.update("update talent_classes set expires_at = ? where id = ?", LocalDateTime.now().minusMinutes(1), old);

        expiryJob.expire(LocalDateTime.now());
        expiryJob.expire(LocalDateTime.now());

        assertThat(mailsTo(waiting.getEmail(), 1).get(0)).contains("Lớp đã đóng").contains("Class closed").doesNotContain(PARENT_PHONE);
        assertNoMoreMails(waiting.getEmail(), 1);
    }

    @Test
    @DisplayName("Feed slug cho sitemap chỉ có lớp PUBLISHED chưa hết hạn: chờ duyệt, từ chối, đã đầy, đã đóng, hết hạn đều không xuất hiện; không lộ liên hệ phụ huynh")
    void sitemapSlugsListOnlyPublishedClasses() throws Exception {
        String prov = province();
        JsonNode live = publishedClass(parentEmail(), prov);
        JsonNode filled = publishedClass(parentEmail(), prov);
        JsonNode closed = publishedClass(parentEmail(), prov);
        JsonNode expired = publishedClass(parentEmail(), prov);
        Map<String, Object> flagged = body(parentEmail(), prov);
        flagged.put("note", "zalo 0901234567");
        JsonNode pending = submitOk(flagged);
        Map<String, Object> flagged2 = body(parentEmail(), prov);
        flagged2.put("note", "zalo 0907654321");
        JsonNode rejected = submitOk(flagged2);
        mockMvc.perform(post("/api/admin/talent/moderation/classes/" + rejected.get("id").asInt() + "/reject")
                .header("Authorization", adminBearer()).contentType("application/json").content("{\"reason\":\"Vi pham\"}"))
                .andExpect(status().isOk());

        String filledEmail = parentEmail();
        JsonNode filledOwned = publishedClass(filledEmail, prov);
        int take = takeAsTutor(tutor("Duoc Chon", false), filledOwned.get("id").asInt());
        act(tokenFromEmail(filledEmail, 2), "/takes/" + take + "/choose").andExpect(status().isOk());
        jdbc.update("update talent_classes set status = 'FILLED' where id = ?", filled.get("id").asInt());
        jdbc.update("update talent_classes set status = 'CLOSED' where id = ?", closed.get("id").asInt());
        jdbc.update("update talent_classes set expires_at = ? where id = ?", LocalDateTime.now().minusMinutes(1), expired.get("id").asInt());

        String json = mockMvc.perform(get("/api/public/talent/classes/slugs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(json).contains(live.get("slug").asText());
        for (JsonNode hidden : List.of(filled, closed, expired, pending, rejected, filledOwned)) {
            assertThat(json).doesNotContain(hidden.get("slug").asText());
        }
        assertThat(json).doesNotContain(PARENT_NAME).doesNotContain(PARENT_PHONE).doesNotContain("parentEmail").doesNotContain("@test.local");
        assertThat(objectMapper.readTree(json).get(0).fieldNames().next()).isIn("slug", "lastModified");
        // Lớp có slug "slugs" không tồn tại: đường tĩnh /slugs không bị /{ref} nuốt
        mockMvc.perform(get("/api/public/talent/classes/slugs").header("Authorization", employerBearer(liteOrg(false))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Phụ huynh sửa lớp: nội dung sạch giữ PUBLISHED; chèn SĐT vào ghi chú thì về PENDING_REVIEW; lớp đã đóng không sửa được; môn không đổi")
    void parentEditsOpenClass() throws Exception {
        String email = parentEmail();
        JsonNode cls = publishedClass(email, province());
        int classId = cls.get("id").asInt();
        String token = tokenFromEmail(email, 1);
        Map<String, Object> edit = new LinkedHashMap<>();
        edit.put("gradeLevels", List.of("UPPER_SECONDARY"));
        edit.put("scheduleSlots", List.of("SAT_MORNING"));
        edit.put("online", true);
        edit.put("feeAmount", 250_000);
        edit.put("feeUnit", "SESSION");
        edit.put("feeCurrency", "VND");
        edit.put("note", "Doi sang hoc online sang thu bay.");
        String path = "/api/public/talent/classes/respond/" + token + "/update";

        mockMvc.perform(post(path).contentType("application/json").content(objectMapper.writeValueAsString(edit)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.online").value(true)).andExpect(jsonPath("$.feeAmount").value(250_000))
                .andExpect(jsonPath("$.subject").value("MATH"));
        var saved = classes.findById(classId).orElseThrow();
        assertThat(saved.getGradeLevels()).contains("UPPER_SECONDARY");
        assertThat(saved.getNote()).contains("online");

        edit.put("note", "Goi toi 0912345678 de duoc gia re hon");
        mockMvc.perform(post(path).contentType("application/json").content(objectMapper.writeValueAsString(edit)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING_REVIEW"));
        assertThat(classes.findById(classId).orElseThrow().getStatus()).isEqualTo(TalentClassStatus.PENDING_REVIEW);

        edit.put("gradeLevels", List.of());
        mockMvc.perform(post(path).contentType("application/json").content(objectMapper.writeValueAsString(edit))).andExpect(status().isBadRequest());

        act(token, "/close").andExpect(status().isOk());
        edit.put("gradeLevels", List.of("UPPER_SECONDARY"));
        edit.put("note", "Sau khi dong");
        mockMvc.perform(post(path).contentType("application/json").content(objectMapper.writeValueAsString(edit))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/public/talent/classes/respond/khong-co-token/update").contentType("application/json")
                .content(objectMapper.writeValueAsString(edit))).andExpect(status().is4xxClientError());
    }
}
