package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.JobCategory;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentSavedSearch;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.models.enums.JobCategoryTrack;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentSavedSearchRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.talent.TalentSavedSearchDigestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Talent: tìm kiếm việc đã lưu (CRUD, chủ sở hữu, hạn mức 10, từ chối tìm kiếm trống), thư báo tin mới hằng ngày (một thư mỗi ứng
 * viên mỗi lần chạy, chỉ tin mới, không gửi lại), huỷ bằng token (idempotent, không dò được) và xoá hồ sơ.
 */
class TalentSavedSearchIT extends RoleAuditTestSupport {

    private static final Pattern UNSUBSCRIBE_TOKEN = Pattern.compile("/api/public/talent/alerts/unsubscribe\\?token=([A-Za-z0-9_.-]+)");

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean FileService fileService;
    @SpyBean LeadIntakeRateLimiter limiter;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentSavedSearchRepository savedSearches;
    @Autowired JobPostRepository jobPostRepository;
    @Autowired TalentSavedSearchDigestService digest;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        // Tin công khai chỉ hiện khi trung tâm còn add-on Talent: ở đây coi mọi trung tâm đều còn (như TalentTutoringSearchIT).
        when(flexibleAddonService.entitledRootIds(FlexibleAddonCode.TALENT_NETWORK)).thenAnswer(inv ->
                partnerRepository.findAll().stream().map(Partner::getId).collect(Collectors.toSet()));
        when(flexibleAddonService.hasEntitlement(org.mockito.ArgumentMatchers.anyInt(), eq(FlexibleAddonCode.TALENT_NETWORK)))
                .thenReturn(true);
        doReturn(true).when(limiter).tryAcquireVerification(anyString(), anyString());
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private TalentProfile profile() {
        return profileRepository.save(TalentProfile.builder().email("alerts-" + uid() + "@test.local")
                .fullName("Alert Candidate").build());
    }

    private String bearer(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(), Map.of("role", "TALENT", "profileId", p.getId()));
    }

    private JobCategory category() {
        return jobCategoryRepository.save(JobCategory.builder()
                .groupCode("TEACHING").code("ALERT-" + uid()).slug("alert-" + uid()).name("Tutor " + uid())
                .track(JobCategoryTrack.TEACHER).needsSystemAccount(true).isActive(true).build());
    }

    private JobPost job(Partner root, JobCategory c, String title, JobPostStatus status, LocalDateTime publishedAt,
                        LocalDateTime expiresAt) {
        return jobPostRepository.save(JobPost.builder()
                .partnerId(root.getId()).jobCategoryId(c.getId()).title(title).slug("a-" + uid())
                .employmentType(EmploymentType.PART_TIME).country("VN").status(status)
                .publishedAt(publishedAt).expiresAt(expiresAt).subjects("MATH").gradeLevels("PRIMARY").online(true).build());
    }

    private JobPost freshJob(Partner root, JobCategory c, String title) {
        return job(root, c, title, JobPostStatus.PUBLISHED, LocalDateTime.now(), null);
    }

    private ResultActions create(TalentProfile p, String json) throws Exception {
        return mockMvc.perform(post("/api/talent/me/saved-searches").header("Authorization", bearer(p))
                .contentType("application/json").content(json));
    }

    private int createdId(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("id").asInt();
    }

    private void pause() throws Exception {
        // created_at do DB/auditing đặt; tin "mới" phải có publishedAt sau đó.
        Thread.sleep(60);
    }

    private List<String> sentTo(String email, int expectedMails) {
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(expectedMails)).sendEmail(eq(email), anyString(), html.capture());
        return html.getAllValues();
    }

    // ───────────────────────────── CRUD ─────────────────────────────

    @Test
    @DisplayName("CRUD: tạo 201 không lộ token/hash, danh sách mới nhất trước, bật/tắt thông báo, xoá 204, người khác 404, cần đăng nhập")
    void crudAndOwnership() throws Exception {
        TalentProfile owner = profile();
        TalentProfile other = profile();
        mockMvc.perform(get("/api/talent/me/saved-searches")).andExpect(status().isUnauthorized());

        ResultActions first = create(owner, "{\"name\":\"Toán Hà Nội\",\"keyword\":\" toan \",\"country\":\"vn\",\"province\":\"Ha Noi\","
                + "\"groupCode\":\"TEACHING\",\"employmentType\":\"PART_TIME\",\"subject\":\"math\",\"gradeLevel\":\"primary\","
                + "\"latitude\":21.03,\"longitude\":105.85,\"radiusKm\":15,\"online\":true}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Toán Hà Nội"))
                .andExpect(jsonPath("$.keyword").value("toan"))
                .andExpect(jsonPath("$.country").value("VN"))
                .andExpect(jsonPath("$.subject").value("MATH"))
                .andExpect(jsonPath("$.gradeLevel").value("PRIMARY"))
                .andExpect(jsonPath("$.employmentType").value("PART_TIME"))
                .andExpect(jsonPath("$.radiusKm").value(15))
                .andExpect(jsonPath("$.online").value(true))
                .andExpect(jsonPath("$.notify").value(true))
                .andExpect(jsonPath("$.createdAt").exists());
        String body = first.andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContainIgnoringCase("token").doesNotContainIgnoringCase("hash");
        int firstId = createdId(first);
        pause();
        int secondId = createdId(create(owner, "{\"keyword\":\"english\",\"notify\":false}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.notify").value(false)));

        JsonNode list = objectMapper.readTree(mockMvc.perform(get("/api/talent/me/saved-searches")
                .header("Authorization", bearer(owner))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(list).hasSize(2);
        assertThat(list.get(0).get("id").asInt()).isEqualTo(secondId);
        assertThat(list.get(1).get("id").asInt()).isEqualTo(firstId);
        assertThat(list.toString()).doesNotContainIgnoringCase("token").doesNotContainIgnoringCase("hash");
        mockMvc.perform(get("/api/talent/me/saved-searches").header("Authorization", bearer(other)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        // Người khác không sửa/xoá được: 404, dòng giữ nguyên.
        mockMvc.perform(patch("/api/talent/me/saved-searches/" + firstId).header("Authorization", bearer(other))
                .contentType("application/json").content("{\"notify\":false}")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/talent/me/saved-searches/" + firstId).header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
        assertThat(savedSearches.findById(firstId).orElseThrow().isNotify()).isTrue();

        mockMvc.perform(patch("/api/talent/me/saved-searches/" + firstId).header("Authorization", bearer(owner))
                .contentType("application/json").content("{\"notify\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.notify").value(false));
        assertThat(savedSearches.findById(firstId).orElseThrow().isNotify()).isFalse();
        mockMvc.perform(patch("/api/talent/me/saved-searches/" + firstId).header("Authorization", bearer(owner))
                .contentType("application/json").content("{}")).andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/talent/me/saved-searches/" + firstId).header("Authorization", bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(savedSearches.findById(firstId)).isEmpty();
        mockMvc.perform(delete("/api/talent/me/saved-searches/" + firstId).header("Authorization", bearer(owner)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Tìm kiếm trống bị từ chối TALENT_SAVED_SEARCH_EMPTY; tên, thông báo, bán kính không tính là bộ lọc")
    void emptySearchRejected() throws Exception {
        TalentProfile p = profile();
        for (String json : List.of("{}", "{\"name\":\"x\",\"notify\":true}", "{\"keyword\":\"  \",\"province\":\"\",\"online\":false}",
                "{\"radiusKm\":20}")) {
            create(p, json).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_SAVED_SEARCH_EMPTY"));
        }
        assertThat(savedSearches.countByTalentProfileId(p.getId())).isZero();
    }

    @Test
    @DisplayName("Tối đa 10 tìm kiếm mỗi hồ sơ: lần 11 bị TALENT_SAVED_SEARCH_LIMIT, hồ sơ khác không bị ảnh hưởng")
    void limitPerProfile() throws Exception {
        TalentProfile p = profile();
        for (int i = 0; i < 10; i++) create(p, "{\"keyword\":\"k" + i + "\"}").andExpect(status().isCreated());
        create(p, "{\"keyword\":\"k11\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("TALENT_SAVED_SEARCH_LIMIT"));
        assertThat(savedSearches.countByTalentProfileId(p.getId())).isEqualTo(10);
        create(profile(), "{\"keyword\":\"k1\"}").andExpect(status().isCreated());
        // Xoá một thì tạo lại được.
        int id = savedSearches.findByTalentProfileIdOrderByCreatedAtDescIdDesc(p.getId()).get(0).getId();
        mockMvc.perform(delete("/api/talent/me/saved-searches/" + id).header("Authorization", bearer(p))).andExpect(status().isNoContent());
        create(p, "{\"keyword\":\"again\"}").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Kiểm tra độ dài và khoảng giá trị: vĩ độ, kinh độ, bán kính, mã khối/môn, loại việc, quốc gia, toạ độ lẻ")
    void validation() throws Exception {
        TalentProfile p = profile();
        for (String json : List.of(
                "{\"keyword\":\"" + "k".repeat(101) + "\"}",
                "{\"keyword\":\"a\",\"name\":\"" + "n".repeat(121) + "\"}",
                "{\"keyword\":\"a\",\"province\":\"" + "p".repeat(121) + "\"}",
                "{\"keyword\":\"a\",\"country\":\"VNM\"}",
                "{\"latitude\":90.5,\"longitude\":10}",
                "{\"latitude\":-90.5,\"longitude\":10}",
                "{\"latitude\":10,\"longitude\":180.5}",
                "{\"latitude\":10,\"longitude\":-180.5}",
                "{\"latitude\":10}",
                "{\"keyword\":\"a\",\"radiusKm\":0}",
                "{\"keyword\":\"a\",\"radiusKm\":201}",
                "{\"keyword\":\"a\",\"employmentType\":\"WEEKENDS\"}",
                "{\"keyword\":\"a\",\"subject\":\"NOPE\"}",
                "{\"keyword\":\"a\",\"gradeLevel\":\"NOPE\"}")) {
            create(p, json).andExpect(status().isBadRequest());
        }
        assertThat(savedSearches.countByTalentProfileId(p.getId())).isZero();
        create(p, "{\"latitude\":-90,\"longitude\":180,\"radiusKm\":200}").andExpect(status().isCreated());
        create(p, "{\"latitude\":90,\"longitude\":-180,\"radiusKm\":1}").andExpect(status().isCreated());
    }

    // ───────────────────────────── digest ─────────────────────────────

    @Test
    @DisplayName("Digest: một thư mỗi ứng viên gộp mọi tìm kiếm, tối đa 5 tên + 'và N tin khác', chỉ tin mới, lần chạy sau không gửi lại")
    void digestSendsOneEmailForNewMatchesOnly() throws Exception {
        Partner root = partnerRepository.save(rootCenter("AL" + uid()));
        JobCategory c = category();
        TalentProfile p = profile();
        String tagA = "alpha" + uid(), tagB = "beta" + uid(), tagMuted = "muted" + uid();
        JobPost before = job(root, c, tagA + " cu", JobPostStatus.PUBLISHED, LocalDateTime.now().minusDays(1), null);

        create(p, "{\"name\":\"Alpha <b>\",\"keyword\":\"" + tagA + "\",\"employmentType\":\"PART_TIME\",\"subject\":\"MATH\",\"online\":true}")
                .andExpect(status().isCreated());
        create(p, "{\"keyword\":\"" + tagB + "\",\"country\":\"VN\"}").andExpect(status().isCreated());
        create(p, "{\"keyword\":\"" + tagMuted + "\",\"notify\":false}").andExpect(status().isCreated());
        pause();

        for (int i = 1; i <= 7; i++) freshJob(root, c, tagA + " job " + i);
        freshJob(root, c, tagB + " only");
        freshJob(root, c, tagMuted + " muted");
        job(root, c, tagA + " draft", JobPostStatus.DRAFT, LocalDateTime.now(), null);
        job(root, c, tagA + " expired", JobPostStatus.PUBLISHED, LocalDateTime.now(), LocalDateTime.now().minusHours(1));
        // Tin không khớp bộ lọc loại việc của tìm kiếm A.
        jobPostRepository.save(jobPostRepository.save(JobPost.builder().partnerId(root.getId()).jobCategoryId(c.getId())
                .title(tagA + " fulltime").slug("a-" + uid()).employmentType(EmploymentType.FULL_TIME).country("VN")
                .status(JobPostStatus.PUBLISHED).publishedAt(LocalDateTime.now()).subjects("MATH").online(true).build()));

        digest.run();

        String html = sentTo(p.getEmail(), 1).get(0);
        assertThat(html).contains("Alpha &lt;b&gt;").doesNotContain("Alpha <b>")
                .contains(tagB + " only")
                .contains("<strong>7</strong> tin mới / <strong>7</strong> new jobs")
                .contains("và 2 tin khác / and 2 more")
                .doesNotContain(before.getTitle()).doesNotContain(tagMuted + " muted")
                .doesNotContain("draft").doesNotContain("expired").doesNotContain("fulltime");
        assertThat(countOccurrences(html, tagA + " job ")).isEqualTo(5);
        assertThat(html).contains("/jobs?role=" + tagA + "&amp;type=PART_TIME&amp;subject=MATH&amp;online=1")
                .contains("/jobs?role=" + tagB + "&amp;country=VN");
        assertThat(countOccurrences(html, "/api/public/talent/alerts/unsubscribe?token=")).isEqualTo(2);

        // Lần chạy sau: không có tin mới, không thư.
        digest.run();
        digest.run();
        verify(emailService, times(1)).sendEmail(eq(p.getEmail()), anyString(), anyString());

        // Tin mới sau đó: đúng một thư nữa, chỉ nhắc tin mới (không nhắc lại 7 tin cũ).
        pause();
        freshJob(root, c, tagB + " second");
        digest.run();
        String second = sentTo(p.getEmail(), 2).get(1);
        assertThat(second).contains(tagB + " second").doesNotContain(tagB + " only").doesNotContain(tagA + " job ");

        // Tìm kiếm tắt thông báo không được xử lý nên không bị đổi mốc.
        assertThat(savedSearches.findByTalentProfileIdOrderByCreatedAtDescIdDesc(p.getId()))
                .filteredOn(s -> tagMuted.equals(s.getKeyword())).allMatch(s -> s.getLastNotifiedAt() == null);
    }

    @Test
    @DisplayName("Digest: hồ sơ khác nhau nhận thư riêng; ứng viên không có tin mới không nhận thư; trần số tìm kiếm mỗi lần chạy")
    void digestIsPerCandidateAndCapped() throws Exception {
        Partner root = partnerRepository.save(rootCenter("AL" + uid()));
        JobCategory c = category();
        TalentProfile a = profile(), b = profile();
        String tag = "shared" + uid();
        create(a, "{\"keyword\":\"" + tag + "\"}").andExpect(status().isCreated());
        create(b, "{\"keyword\":\"zzz" + tag + "\"}").andExpect(status().isCreated());
        pause();
        freshJob(root, c, tag + " one");
        digest.run();
        verify(emailService, times(1)).sendEmail(eq(a.getEmail()), anyString(), anyString());
        verify(emailService, never()).sendEmail(eq(b.getEmail()), anyString(), anyString());
        // Tìm kiếm của b đã được xử lý (mốc cập nhật) dù không có thư.
        assertThat(savedSearches.findByTalentProfileIdOrderByCreatedAtDescIdDesc(b.getId()).get(0).getLastNotifiedAt()).isNotNull();

        // Trần: chỉ 1 tìm kiếm mỗi lần chạy, chạy tiếp thì đến lượt cái còn lại (cái chờ lâu nhất trước).
        TalentProfile c1 = profile(), c2 = profile();
        String capTag = "cap" + uid();
        create(c1, "{\"keyword\":\"" + capTag + "\"}").andExpect(status().isCreated());
        create(c2, "{\"keyword\":\"" + capTag + "\"}").andExpect(status().isCreated());
        pause();
        freshJob(root, c, capTag + " job");
        // Đẩy mọi tìm kiếm khác ra sau hai tìm kiếm này để trần 1 chắc chắn rơi vào chúng.
        org.springframework.test.util.ReflectionTestUtils.setField(digest, "maxSearchesPerRun", 1);
        try {
            jdbc.update("update talent_saved_searches set last_notified_at = now() where keyword is distinct from ?", capTag);
            digest.run();
            long mailed = List.of(c1, c2).stream().filter(x -> mailCount(x.getEmail()) == 1).count();
            assertThat(mailed).isEqualTo(1);
            digest.run();
            assertThat(mailCount(c1.getEmail())).isEqualTo(1);
            assertThat(mailCount(c2.getEmail())).isEqualTo(1);
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(digest, "maxSearchesPerRun", 500);
        }
    }

    // ───────────────────────────── unsubscribe ─────────────────────────────

    private List<String> tokensIn(String html) {
        Matcher m = UNSUBSCRIBE_TOKEN.matcher(html);
        List<String> tokens = new java.util.ArrayList<>();
        while (m.find()) tokens.add(m.group(1));
        return tokens;
    }

    private String confirmation(String token) throws Exception {
        return mockMvc.perform(get("/api/public/talent/alerts/unsubscribe").param("token", token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("Huỷ bằng token ổn định: link thư cũ vẫn dùng được sau thư sau, token giả/lạ cùng câu trả lời, idempotent, GET và POST")
    void unsubscribeIsStableIdempotentAndEnumerationSafe() throws Exception {
        Partner root = partnerRepository.save(rootCenter("AL" + uid()));
        JobCategory c = category();
        TalentProfile p = profile();
        String tagA = "una" + uid(), tagB = "unb" + uid();
        int idA = createdId(create(p, "{\"keyword\":\"" + tagA + "\"}").andExpect(status().isCreated()));
        int idB = createdId(create(p, "{\"keyword\":\"" + tagB + "\"}").andExpect(status().isCreated()));
        pause();
        freshJob(root, c, tagA + " x");
        freshJob(root, c, tagB + " y");
        digest.run();
        List<String> oldTokens = tokensIn(sentTo(p.getEmail(), 1).get(0));
        assertThat(oldTokens).hasSize(2).allMatch(t -> t.matches("\\d+\\.[A-Za-z0-9_-]{43}"));
        assertThat(oldTokens).anyMatch(t -> t.startsWith(idA + ".")).anyMatch(t -> t.startsWith(idB + "."));

        // Thư sau: cùng token (ổn định), nên link ở thư đầu không chết.
        pause();
        freshJob(root, c, tagA + " later");
        freshJob(root, c, tagB + " later");
        digest.run();
        assertThat(tokensIn(sentTo(p.getEmail(), 2).get(1))).containsExactlyInAnyOrderElementsOf(oldTokens);
        String tokenA = oldTokens.stream().filter(t -> t.startsWith(idA + ".")).findFirst().orElseThrow();
        String tokenB = oldTokens.stream().filter(t -> t.startsWith(idB + ".")).findFirst().orElseThrow();

        // Token giả hoặc lạ: cùng câu trả lời 200 với token đúng, và không đổi gì.
        String macA = tokenA.substring(tokenA.indexOf('.') + 1);
        String flipped = macA.substring(0, 42) + (macA.charAt(42) == 'A' ? 'B' : 'A');
        List<String> forged = List.of(idA + "." + flipped, idA + "." + "A".repeat(43), "999999999.AAAA", "abc." + macA,
                idB + "." + macA /* chữ ký của tìm kiếm khác */, "." + macA, idA + ".", "short", "y".repeat(500), " ",
                "../../etc", "-1." + macA, "0." + macA, "99999999999." + macA);
        String reference = confirmation("x".repeat(43));
        for (String bad : forged) assertThat(confirmation(bad)).as(bad).isEqualTo(reference);
        assertThat(savedSearches.findByTalentProfileIdOrderByCreatedAtDescIdDesc(p.getId())).allMatch(TalentSavedSearch::isNotify);

        // Link của thư đầu tắt đúng tìm kiếm A, lặp lại thì không đổi; B còn bật.
        assertThat(confirmation(tokenA)).isEqualTo(reference);
        assertThat(confirmation(tokenA)).isEqualTo(reference);
        assertThat(savedSearches.findById(idA).orElseThrow().isNotify()).isFalse();
        assertThat(savedSearches.findById(idB).orElseThrow().isNotify()).isTrue();

        // POST (nút huỷ một chạm) tắt nốt B.
        assertThat(mockMvc.perform(post("/api/public/talent/alerts/unsubscribe").param("token", tokenB))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).isEqualTo(reference);
        assertThat(savedSearches.findById(idB).orElseThrow().isNotify()).isFalse();

        // Không còn thư dù có tin mới.
        pause();
        freshJob(root, c, tagA + " last");
        freshJob(root, c, tagB + " last");
        digest.run();
        verify(emailService, times(2)).sendEmail(eq(p.getEmail()), anyString(), anyString());
    }

    @Test
    @DisplayName("Huỷ công khai bị giới hạn tốc độ theo IP")
    void unsubscribeIsRateLimited() throws Exception {
        doReturn(false).when(limiter).tryAcquireVerification(anyString(), eq("talent-alert-unsubscribe"));
        mockMvc.perform(get("/api/public/talent/alerts/unsubscribe").param("token", "x".repeat(43)))
                .andExpect(status().isTooManyRequests());
    }

    // ───────────────────────────── erase ─────────────────────────────

    @Test
    @DisplayName("Xoá hồ sơ ứng viên xoá luôn các tìm kiếm đã lưu (và token), giữ nguyên của người khác")
    void eraseRemovesSavedSearches() throws Exception {
        TalentProfile p = profile(), other = profile();
        create(p, "{\"keyword\":\"a\"}").andExpect(status().isCreated());
        create(p, "{\"keyword\":\"b\"}").andExpect(status().isCreated());
        create(other, "{\"keyword\":\"c\"}").andExpect(status().isCreated());
        assertThat(savedSearches.countByTalentProfileId(p.getId())).isEqualTo(2);

        mockMvc.perform(delete("/api/talent/me").header("Authorization", bearer(p))
                .contentType("application/json").content("{\"confirmation\":\"DELETE\"}")).andExpect(status().isNoContent());

        assertThat(savedSearches.countByTalentProfileId(p.getId())).isZero();
        assertThat(savedSearches.countByTalentProfileId(other.getId())).isEqualTo(1);
    }

    private int mailCount(String email) {
        return mockingDetails(emailService).getInvocations().stream()
                .filter(i -> i.getMethod().getName().equals("sendEmail") && email.equals(i.getArguments()[0])).toList().size();
    }

    private static int countOccurrences(String text, String needle) {
        int n = 0;
        for (int i = text.indexOf(needle); i >= 0; i = text.indexOf(needle, i + needle.length())) n++;
        return n;
    }
}
