package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentEmployerMember;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.TalentEmployerMemberRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentRosterRepository;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.talent.TalentRosterService;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Trung tâm gia sư đăng hộ (docs/TALENT_PLAN.md Phase 2b): chỉ TUTOR_CENTER mời được; chưa đồng ý thì không có gì công khai; đồng ý
 * (qua token trong thư hoặc trong /me) thì hiện kèm "Đại diện bởi"; rút / từ chối / gỡ thì ẩn ngay; token chỉ lưu hash, hết hạn,
 * dùng lại; hồ sơ do trung tâm tạo hộ ẩn tới khi gia sư đồng ý; xoá hồ sơ; hạn mức; liên hệ qua trung tâm không lộ liên hệ gia sư.
 */
class TalentRosterIT extends RoleAuditTestSupport {

    private static final String TUTOR_PHONE = "0987654321";
    private static final String CV = "talent-cv/secret-cv.pdf";
    private static final Pattern LINK = Pattern.compile("/roster/consent/([A-Za-z0-9_-]+)");

    @MockBean FlexibleAddonService flexibleAddonService;
    @MockBean BotVerificationService bots;
    @SpyBean LeadIntakeRateLimiter limiter;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Autowired TalentRosterRepository rosterRepository;
    @Autowired TalentEmployerMemberRepository memberRepository;
    @Autowired TalentProfileRepository profileRepository;
    @Autowired TalentRosterService rosterService;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @BeforeEach
    void openLimiter() {
        doReturn(true).when(limiter).tryAcquirePublicIntake(anyString(), anyString());
        doReturn(true).when(limiter).tryAcquireVerification(anyString(), anyString());
        doReturn(true).when(limiter).tryAcquireKeyed(anyString(), anyString());
    }

    @AfterEach
    void restoreLimits() {
        Object target = AopProxyUtils.getSingletonTarget(rosterService);
        ReflectionTestUtils.setField(target == null ? rosterService : target, "rosterMax", 50);
        ReflectionTestUtils.setField(target == null ? rosterService : target, "invitesPerDay", 20);
    }

    private void setLimits(int max, int perDay) {
        Object target = AopProxyUtils.getSingletonTarget(rosterService);
        ReflectionTestUtils.setField(target == null ? rosterService : target, "rosterMax", max);
        ReflectionTestUtils.setField(target == null ? rosterService : target, "invitesPerDay", perDay);
    }

    // ───────────────────────────── fixtures ─────────────────────────────

    private Partner org(TalentOrgType type, boolean verified) {
        String email = "centre-" + uid() + "@test.local";
        Partner org = partnerRepository.save(Partner.builder()
                .name("Trung tam gia su " + uid()).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE)
                .orgType(type).status(PartnerStatus.ACTIVATE).email(email).slug("tc-" + uid())
                .verifiedAt(verified ? LocalDateTime.now() : null).build());
        memberRepository.save(TalentEmployerMember.builder().partnerId(org.getId()).email(email)
                .emailHash(IdentityBlindIndex.hashOf(email)).build());
        return org;
    }

    private Partner centre() {
        return org(TalentOrgType.TUTOR_CENTER, true);
    }

    private String employerBearer(Partner org) {
        return "Bearer " + jwtService.generateTokenForSubject(TalentEmployerPrincipal.subjectOf(org.getEmail()),
                Map.of("role", "TALENT_EMPLOYER", "partnerId", org.getId(), "email", org.getEmail()));
    }

    private String tutorBearer(TalentProfile p) {
        return "Bearer " + jwtService.generateTokenForSubject(p.getEmail(),
                Map.of("role", "TALENT", "userType", "TALENT", "profileId", p.getId(), "email", p.getEmail()));
    }

    /** Gia sư tự đăng ký, có SĐT, CV, và (tuỳ chọn) tự bật công khai. */
    private TalentProfile selfTutor(boolean publicProfile, String province) {
        String id = uid();
        return profileRepository.save(TalentProfile.builder()
                .email("tutor-" + id + "@test.local").fullName("Nguyễn Văn An").phone(TUTOR_PHONE)
                .headline("Gia sư " + id).bio("Dạy kèm có kinh nghiệm").yearsExp(4).cvUrl(CV)
                .country("VN").province(province).subjects("MATH").gradeLevels("LOWER_SECONDARY").teachOnline(true)
                .availability("MON_MORNING").openToWork(true).publicProfile(publicProfile)
                .publicSlug(publicProfile ? "t-" + id : null).build());
    }

    private static String province() {
        return "Prov-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String newEmail() {
        return "new-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    private Map<String, Object> inviteBody(String email, String name) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("email", email);
        m.put("name", name);
        return m;
    }

    private Map<String, Object> managedBody(String email, String province) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("email", email);
        m.put("fullName", "Trần Thị Bình");
        m.put("subjects", List.of("MATH", "PHYSICS"));
        m.put("gradeLevels", List.of("UPPER_SECONDARY"));
        m.put("province", province);
        m.put("headline", "Gia sư Toán Lý cấp 3");
        m.put("bio", "Mười năm dạy kèm, kiên nhẫn.");
        m.put("availability", List.of("MON_EVENING"));
        m.put("teachOnline", true);
        return m;
    }

    private ResultActions postJson(String url, String auth, Object body) throws Exception {
        var req = post(url).contentType("application/json").content(objectMapper.writeValueAsString(body));
        if (auth != null) req = req.header("Authorization", auth);
        return mockMvc.perform(req);
    }

    private JsonNode invite(Partner centre, String email, String name) throws Exception {
        String res = postJson("/api/talent/employer/roster/invites", employerBearer(centre), inviteBody(email, name))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res);
    }

    private JsonNode managed(Partner centre, String email, String province) throws Exception {
        String res = postJson("/api/talent/employer/roster/managed-profiles", employerBearer(centre), managedBody(email, province))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res);
    }

    private static String sha256(String raw) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * Token thô trong thư gửi {@code email}: chọn thư có hash khớp token đang sống của dòng (thư cũ sau gửi lại có token đã chết).
     * Thư gửi async nên thư mang token mới có thể tới SAU thư cũ: `verify(timeout).atLeastOnce()` trả về ngay khi thư đầu tiên
     * có mặt, và chụp danh sách lúc đó thì bỏ lỡ thư mới (CI chậm hơn máy local). Vì thế thăm dò tới khi thấy token sống.
     */
    private String tokenFor(Integer rosterId, String email) throws Exception {
        String liveHash = jdbc.queryForObject("select token_hash from talent_roster where id = ?", String.class, rosterId);
        long deadline = System.currentTimeMillis() + 10_000;
        do {
            ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
            verify(emailService, timeout(5000).atLeastOnce()).sendEmail(eq(email), anyString(), html.capture());
            for (String body : html.getAllValues()) {
                Matcher m = LINK.matcher(body);
                while (m.find()) if (sha256(m.group(1)).equals(liveHash)) return m.group(1);
            }
            Thread.sleep(150);
        } while (System.currentTimeMillis() < deadline);
        throw new AssertionError("no email carries the live token for roster " + rosterId);
    }

    private ResultActions consentGet(String token) throws Exception {
        return mockMvc.perform(get("/api/public/talent/roster/consent/" + token));
    }

    private ResultActions consentPost(String token, String action) throws Exception {
        return mockMvc.perform(post("/api/public/talent/roster/consent/" + token + "/" + action));
    }

    private JsonNode publicDetail(String slug) throws Exception {
        String res = mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res);
    }

    private String listJson(String province) throws Exception {
        return mockMvc.perform(get("/api/public/talent/tutors").param("province", province)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String slugOf(Integer profileId) {
        return jdbc.queryForObject("select public_slug from talent_profiles where id = ?", String.class, profileId);
    }

    private String rosterStatus(Integer rosterId) {
        return jdbc.queryForObject("select status from talent_roster where id = ?", String.class, rosterId);
    }

    // ───────────────────────────── ai được mời ─────────────────────────────

    @Test
    @DisplayName("Chỉ tổ chức org_type TUTOR_CENTER mời được; trung tâm thường, token ứng viên, không token đều bị chặn")
    void onlyTutorCentersCanInvite() throws Exception {
        Partner plain = org(TalentOrgType.CENTER, true);
        postJson("/api/talent/employer/roster/invites", employerBearer(plain), inviteBody(newEmail(), "An"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_TUTOR_CENTER_ONLY"));
        mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", employerBearer(plain)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_TUTOR_CENTER_ONLY"));
        postJson("/api/talent/employer/managed-profiles-none", null, Map.of()).andExpect(status().is4xxClientError());

        TalentProfile tutor = selfTutor(false, province());
        postJson("/api/talent/employer/roster/invites", tutorBearer(tutor), inviteBody(newEmail(), "An")).andExpect(status().isUnauthorized());
        postJson("/api/talent/employer/roster/invites", null, inviteBody(newEmail(), "An")).andExpect(status().isUnauthorized());

        invite(centre(), newEmail(), "An");
    }

    @Test
    @DisplayName("Mời email đã có hồ sơ và email mới cho cùng một phản hồi; trung tâm chỉ thấy tên + email nó gõ")
    void inviteResponseDoesNotRevealProfileExistence() throws Exception {
        Partner c = centre();
        TalentProfile existing = selfTutor(false, province());
        JsonNode a = invite(c, existing.getEmail(), "Ten Do Trung Tam Go");
        JsonNode b = invite(c, newEmail(), "Ten Do Trung Tam Go");

        assertThat(a.fieldNames()).toIterable().containsExactlyInAnyOrderElementsOf(() -> b.fieldNames());
        assertThat(a.get("status").asText()).isEqualTo("INVITED");
        assertThat(a.get("name").asText()).isEqualTo("Ten Do Trung Tam Go");
        assertThat(a.get("managedProfile").asBoolean()).isFalse();
        assertThat(a.get("slug").isNull()).isTrue();
        String all = a.toString() + b.toString();
        assertThat(all).doesNotContain(TUTOR_PHONE).doesNotContain(CV).doesNotContain("Nguyễn Văn An").doesNotContain("Dạy kèm");

        // Danh sách cũng chỉ có đúng dữ liệu đó
        String list = mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", employerBearer(c)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.used").value(2)).andExpect(jsonPath("$.max").value(50))
                .andReturn().getResponse().getContentAsString();
        assertThat(list).doesNotContain(TUTOR_PHONE).doesNotContain(CV).doesNotContain("Nguyễn Văn An");
    }

    @Test
    @DisplayName("Mời gửi thư có link; token chỉ lưu SHA-256 (không có token thô trong DB); thư không chứa liên hệ trung tâm")
    void inviteEmailAndTokenAtRest() throws Exception {
        Partner c = centre();
        String email = newEmail();
        JsonNode entry = invite(c, email, "Binh");
        String token = tokenFor(entry.get("id").asInt(), email);

        String hash = jdbc.queryForObject("select token_hash from talent_roster where id = ?", String.class, entry.get("id").asInt());
        assertThat(hash).hasSize(64).isEqualTo(sha256(token)).isNotEqualTo(token);
        Integer rawHits = jdbc.queryForObject("select count(*) from talent_roster where token_hash = ? or invited_name = ?",
                Integer.class, token, token);
        assertThat(rawHits).isZero();
        LocalDateTime exp = jdbc.queryForObject("select token_expires_at from talent_roster where id = ?", LocalDateTime.class,
                entry.get("id").asInt());
        assertThat(exp).isBetween(LocalDateTime.now().plusDays(13), LocalDateTime.now().plusDays(15));

        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000).atLeastOnce()).sendEmail(eq(email), anyString(), html.capture());
        assertThat(html.getValue()).contains(c.getName()).doesNotContain(c.getEmail());
        // Trung tâm không nhận thư nào chứa email gia sư
        verify(emailService, never()).sendEmail(eq(c.getEmail()), anyString(), org.mockito.ArgumentMatchers.contains(email));
    }

    // ───────────────────────────── trang đồng ý ─────────────────────────────

    @Test
    @DisplayName("Trang đồng ý chỉ lộ tên trung tâm + tên do trung tâm gõ; không SĐT/email/CV của hồ sơ có sẵn; token sai là 404")
    void consentViewDoesNotLeakProfile() throws Exception {
        Partner c = centre();
        TalentProfile existing = selfTutor(false, province());
        JsonNode entry = invite(c, existing.getEmail(), "Ten Go Boi Trung Tam");
        String token = tokenFor(entry.get("id").asInt(), existing.getEmail());

        String body = consentGet(token).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INVITED"))
                .andExpect(jsonPath("$.centreName").value(c.getName())).andExpect(jsonPath("$.centreVerified").value(true))
                .andExpect(jsonPath("$.tutorName").value("Ten Go Boi Trung Tam")).andExpect(jsonPath("$.managedProfile").value(false))
                .andExpect(jsonPath("$.preview").doesNotExist()).andExpect(jsonPath("$.canAccept").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(TUTOR_PHONE).doesNotContain(existing.getEmail()).doesNotContain(CV)
                .doesNotContain("Nguyễn Văn An").doesNotContain("Dạy kèm");

        consentGet("khong-phai-token-that-su-1234567890").andExpect(status().isNotFound());
        consentGet("a").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Chưa đồng ý: hồ sơ gia sư tự bật công khai không hiện 'Đại diện bởi'; không công khai thì không hiện gì")
    void invitedOnlyPublishesNothing() throws Exception {
        Partner c = centre();
        String prov = province();
        TalentProfile tutor = selfTutor(true, prov);
        invite(c, tutor.getEmail(), "An");

        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy")).isEmpty();

        String managedProv = province();
        JsonNode m = managed(c, newEmail(), managedProv);
        assertThat(m.get("managedProfile").asBoolean()).isTrue();
        assertThat(m.get("publiclyVisible").asBoolean()).isFalse();
        assertThat(m.get("slug").isNull()).isTrue();
        assertThat(objectMapper.readTree(listJson(managedProv)).get("totalElements").asInt()).isZero();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, m.get("id").asInt());
        mockMvc.perform(get("/api/public/talent/tutors/" + slugOf(pid))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Hồ sơ trung tâm tạo hộ: ẩn tới khi gia sư đồng ý; đồng ý thì hiện kèm 'Đại diện bởi'; dùng lại link không đổi gì")
    void managedProfilePublicOnlyAfterConsent() throws Exception {
        Partner c = centre();
        String prov = province();
        String email = newEmail();
        JsonNode m = managed(c, email, prov);
        int rosterId = m.get("id").asInt();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, rosterId);
        String slug = slugOf(pid);
        String token = tokenFor(rosterId, email);

        // Bản xem trước đúng nội dung do trung tâm gõ, không có liên hệ
        String view = consentGet(token).andExpect(status().isOk()).andExpect(jsonPath("$.managedProfile").value(true))
                .andExpect(jsonPath("$.preview.headline").value("Gia sư Toán Lý cấp 3")).andReturn().getResponse().getContentAsString();
        assertThat(view).doesNotContain(email);
        mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andExpect(status().isNotFound());

        consentPost(token, "accept").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONSENTED"))
                .andExpect(jsonPath("$.canWithdraw").value(true));

        JsonNode detail = publicDetail(slug);
        assertThat(detail.get("representedBy")).hasSize(1);
        assertThat(detail.get("representedBy").get(0).get("name").asText()).isEqualTo(c.getName());
        assertThat(detail.get("representedBy").get(0).get("verified").asBoolean()).isTrue();
        assertThat(detail.get("representedBy").get(0).get("slug").asText()).isEqualTo(c.getSlug());
        assertThat(detail.get("displayName").asText()).isEqualTo("Trần B.");
        assertThat(detail.toString()).doesNotContain(email);
        JsonNode list = objectMapper.readTree(listJson(prov));
        assertThat(list.get("totalElements").asInt()).isEqualTo(1);
        assertThat(list.get("items").get(0).get("representedBy").get(0).get("name").asText()).isEqualTo(c.getName());

        // Nhật ký đồng ý
        var row = rosterRepository.findById(rosterId).orElseThrow();
        assertThat(row.getConsentedAt()).isNotNull();
        assertThat(row.getConsentTextVersion()).isEqualTo("2026-11-20");
        assertThat(row.getConsentIpHash()).isNotBlank().hasSizeLessThanOrEqualTo(64).doesNotContain(".");
        LocalDateTime first = row.getConsentedAt();

        // Dùng lại link đồng ý: không đổi thời điểm đồng ý, vẫn là một dòng
        consentPost(token, "accept").andExpect(status().isOk());
        assertThat(rosterRepository.findById(rosterId).orElseThrow().getConsentedAt()).isEqualTo(first);

        // Trung tâm thấy hồ sơ đang công khai
        mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", employerBearer(c))).andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].status").value("CONSENTED")).andExpect(jsonPath("$.entries[0].publiclyVisible").value(true))
                .andExpect(jsonPath("$.entries[0].slug").value(slug));
    }

    @Test
    @DisplayName("Rút bằng link trong thư: hồ sơ ẩn ngay, link chết; danh sách không còn hồ sơ")
    void withdrawByTokenHidesImmediately() throws Exception {
        Partner c = centre();
        String prov = province();
        String email = newEmail();
        int rosterId = managed(c, email, prov).get("id").asInt();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, rosterId);
        String slug = slugOf(pid);
        String token = tokenFor(rosterId, email);
        consentPost(token, "accept").andExpect(status().isOk());
        assertThat(publicDetail(slug).get("representedBy")).hasSize(1);

        consentPost(token, "withdraw").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("WITHDRAWN"));

        mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andExpect(status().isNotFound());
        assertThat(objectMapper.readTree(listJson(prov)).get("totalElements").asInt()).isZero();
        assertThat(rosterStatus(rosterId)).isEqualTo("WITHDRAWN");
        assertThat(rosterRepository.findById(rosterId).orElseThrow().getWithdrawnAt()).isNotNull();
        // Link đã chết: không xem, không đồng ý lại, không rút lại
        consentGet(token).andExpect(status().isNotFound());
        consentPost(token, "accept").andExpect(status().isNotFound());
        consentPost(token, "withdraw").andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select token_hash from talent_roster where id = ?", String.class, rosterId)).isNull();
    }

    @Test
    @DisplayName("Từ chối: dòng DECLINED, link chết, hồ sơ đăng hộ bị xoá; trung tâm chưa mời lại được trong thời gian chờ")
    void declineKillsTokenAndErasesManagedProfile() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = managed(c, email, province()).get("id").asInt();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, rosterId);
        String token = tokenFor(rosterId, email);

        consentPost(token, "decline").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DECLINED"));
        consentGet(token).andExpect(status().isNotFound());
        consentPost(token, "accept").andExpect(status().isNotFound());

        // Hồ sơ do trung tâm tạo hộ mà gia sư từ chối: dữ liệu bị xoá (dòng talent_roster đi cùng)
        TalentProfile erased = profileRepository.findById(pid).orElseThrow();
        assertThat(erased.getFullName()).isEqualTo("Deleted candidate");
        assertThat(erased.getHeadline()).isNull();
        assertThat(erased.getManagedByPartnerId()).isNull();
        assertThat(rosterRepository.findById(rosterId)).isEmpty();
    }

    @Test
    @DisplayName("Gia sư có hồ sơ riêng từ chối: giữ nhật ký DECLINED, trung tâm mời lại bị chặn trong 90 ngày")
    void declinedCooldown() throws Exception {
        Partner c = centre();
        TalentProfile tutor = selfTutor(false, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        String token = tokenFor(rosterId, tutor.getEmail());
        consentPost(token, "decline").andExpect(status().isOk());
        assertThat(rosterStatus(rosterId)).isEqualTo("DECLINED");
        assertThat(profileRepository.findById(tutor.getId()).orElseThrow().getFullName()).isEqualTo("Nguyễn Văn An");

        postJson("/api/talent/employer/roster/invites", employerBearer(c), inviteBody(tutor.getEmail(), "An"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_DECLINED_COOLDOWN"));
        // Quá thời gian chờ thì mời lại được (dòng mới)
        jdbc.update("update talent_roster set ended_at = ? where id = ?", LocalDateTime.now().minusDays(91), rosterId);
        JsonNode again = invite(c, tutor.getEmail(), "An");
        assertThat(again.get("id").asInt()).isNotEqualTo(rosterId);
        assertThat(again.get("status").asText()).isEqualTo("INVITED");
    }

    @Test
    @DisplayName("Token hết hạn (14 ngày) là 404 như token sai")
    void expiredToken() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = invite(c, email, "An").get("id").asInt();
        String token = tokenFor(rosterId, email);
        jdbc.update("update talent_roster set token_expires_at = ? where id = ?", LocalDateTime.now().minusMinutes(1), rosterId);
        consentGet(token).andExpect(status().isNotFound());
        consentPost(token, "accept").andExpect(status().isNotFound());
        assertThat(rosterStatus(rosterId)).isEqualTo("INVITED");
    }

    @Test
    @DisplayName("Trung tâm bị khoá thì link đồng ý chết và 'Đại diện bởi' biến mất")
    void deactivatedCentreHidesRepresentation() throws Exception {
        Partner c = centre();
        TalentProfile tutor = selfTutor(true, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        String token = tokenFor(rosterId, tutor.getEmail());
        consentPost(token, "accept").andExpect(status().isOk());
        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy")).hasSize(1);

        c.setStatus(PartnerStatus.SUSPENDED);
        partnerRepository.save(c);
        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy")).isEmpty();
        consentGet(token).andExpect(status().isNotFound());
    }

    // ───────────────────────────── gia sư tự công khai + đăng hộ ─────────────────────────────

    @Test
    @DisplayName("Gia sư tự công khai đồng ý đăng hộ: hiện 'Đại diện bởi'; mở liên hệ và mời trực tiếp bị chặn, không trừ Credits")
    void representedTutorCannotBeUnlocked() throws Exception {
        Partner c = centre();
        Partner buyer = org(TalentOrgType.CENTER, false);
        TalentProfile tutor = selfTutor(true, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        consentPost(tokenFor(rosterId, tutor.getEmail()), "accept").andExpect(status().isOk());

        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy").get(0).get("name").asText()).isEqualTo(c.getName());

        mockMvc.perform(get("/api/talent/employer/tutors/" + tutor.getPublicSlug() + "/contact")
                        .header("Authorization", employerBearer(buyer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.represented").value(true)).andExpect(jsonPath("$.contact").doesNotExist());
        String res = postJson("/api/talent/employer/tutors/" + tutor.getPublicSlug() + "/unlock", employerBearer(buyer),
                Map.of("confirmCharge", true)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("TALENT_TUTOR_REPRESENTED")).andReturn().getResponse().getContentAsString();
        assertThat(res).doesNotContain(TUTOR_PHONE).doesNotContain(tutor.getEmail());
        assertThat(jdbc.queryForObject("select count(*) from talent_contact_unlocks where talent_profile_id = ?", Integer.class,
                tutor.getId())).isZero();
        postJson("/api/talent/employer/tutors/" + tutor.getPublicSlug() + "/invite", employerBearer(buyer), Map.of("jobPostId", 1))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_TUTOR_REPRESENTED"));
    }

    @Test
    @DisplayName("Gia sư không công khai đồng ý đăng hộ: đăng hộ KHÔNG tự công khai hồ sơ")
    void consentDoesNotPublishNonPublicSelfProfile() throws Exception {
        Partner c = centre();
        String prov = province();
        TalentProfile tutor = selfTutor(false, prov);
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        consentPost(tokenFor(rosterId, tutor.getEmail()), "accept").andExpect(status().isOk());

        assertThat(objectMapper.readTree(listJson(prov)).get("totalElements").asInt()).isZero();
        mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", employerBearer(c)))
                .andExpect(jsonPath("$.entries[0].status").value("CONSENTED")).andExpect(jsonPath("$.entries[0].publiclyVisible").value(false))
                .andExpect(jsonPath("$.entries[0].slug").doesNotExist());
    }

    // ───────────────────────────── trong /me ─────────────────────────────

    @Test
    @DisplayName("Gia sư đăng nhập xem lời mời trong /me, đồng ý rồi rút: có hiệu lực ngay; token trung tâm không vào được /me/roster")
    void tutorManagesRosterFromMe() throws Exception {
        Partner c = centre();
        TalentProfile tutor = selfTutor(true, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();

        mockMvc.perform(get("/api/talent/me/roster").header("Authorization", employerBearer(c))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/talent/me/roster")).andExpect(status().isUnauthorized());

        String list = mockMvc.perform(get("/api/talent/me/roster").header("Authorization", tutorBearer(tutor))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("INVITED")).andExpect(jsonPath("$[0].centreName").value(c.getName()))
                .andExpect(jsonPath("$[0].canAccept").value(true)).andReturn().getResponse().getContentAsString();
        assertThat(list).doesNotContain(c.getEmail());

        mockMvc.perform(post("/api/talent/me/roster/" + rosterId + "/accept").header("Authorization", tutorBearer(tutor)))
                .andExpect(status().isNoContent());
        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy")).hasSize(1);

        mockMvc.perform(post("/api/talent/me/roster/" + rosterId + "/withdraw").header("Authorization", tutorBearer(tutor)))
                .andExpect(status().isNoContent());
        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy")).isEmpty();
        assertThat(rosterStatus(rosterId)).isEqualTo("WITHDRAWN");
        // Dòng khác của gia sư khác không động được
        TalentProfile other = selfTutor(false, province());
        mockMvc.perform(post("/api/talent/me/roster/" + rosterId + "/withdraw").header("Authorization", tutorBearer(other)))
                .andExpect(status().isNotFound());
    }

    // ───────────────────────────── trung tâm gỡ, xoá hồ sơ ─────────────────────────────

    @Test
    @DisplayName("Trung tâm gỡ gia sư: ẩn ngay; hồ sơ đăng hộ không còn ai đại diện bị xoá")
    void centreRevokeHidesAndErases() throws Exception {
        Partner c = centre();
        String prov = province();
        String email = newEmail();
        int rosterId = managed(c, email, prov).get("id").asInt();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, rosterId);
        String slug = slugOf(pid);
        String token = tokenFor(rosterId, email);
        consentPost(token, "accept").andExpect(status().isOk());
        assertThat(publicDetail(slug).get("representedBy")).hasSize(1);

        mockMvc.perform(delete("/api/talent/employer/roster/" + rosterId).header("Authorization", employerBearer(c)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andExpect(status().isNotFound());
        assertThat(profileRepository.findById(pid).orElseThrow().getFullName()).isEqualTo("Deleted candidate");
        consentGet(token).andExpect(status().isNotFound());

        // Trung tâm khác không gỡ được dòng của người khác
        Partner other = centre();
        int otherRoster = invite(other, newEmail(), "X").get("id").asInt();
        mockMvc.perform(delete("/api/talent/employer/roster/" + otherRoster).header("Authorization", employerBearer(c)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Trung tâm gỡ gia sư tự đăng ký: dòng REVOKED, hồ sơ của gia sư giữ nguyên")
    void revokeKeepsSelfProfile() throws Exception {
        Partner c = centre();
        TalentProfile tutor = selfTutor(true, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        consentPost(tokenFor(rosterId, tutor.getEmail()), "accept").andExpect(status().isOk());

        mockMvc.perform(delete("/api/talent/employer/roster/" + rosterId).header("Authorization", employerBearer(c)))
                .andExpect(status().isNoContent());
        assertThat(rosterStatus(rosterId)).isEqualTo("REVOKED");
        assertThat(profileRepository.findById(tutor.getId()).orElseThrow().getFullName()).isEqualTo("Nguyễn Văn An");
        assertThat(publicDetail(tutor.getPublicSlug()).get("representedBy")).isEmpty();
    }

    @Test
    @DisplayName("Xoá hồ sơ (DELETE /me): xoá mọi dòng đăng hộ, hồ sơ đăng hộ ẩn và hết thuộc trung tâm")
    void privacyEraseCoversRoster() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = managed(c, email, province()).get("id").asInt();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, rosterId);
        String slug = slugOf(pid);
        consentPost(tokenFor(rosterId, email), "accept").andExpect(status().isOk());
        TalentProfile profile = profileRepository.findById(pid).orElseThrow();
        assertThat(publicDetail(slug).get("representedBy")).hasSize(1);

        mockMvc.perform(delete("/api/talent/me").header("Authorization", tutorBearer(profile)).contentType("application/json")
                .content("{\"confirmation\":\"DELETE\"}")).andExpect(status().isNoContent());

        assertThat(rosterRepository.findByTalentProfileIdOrderByIdDesc(pid)).isEmpty();
        mockMvc.perform(get("/api/public/talent/tutors/" + slug)).andExpect(status().isNotFound());
        assertThat(profileRepository.findById(pid).orElseThrow().getManagedByPartnerId()).isNull();
        mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", employerBearer(c)))
                .andExpect(jsonPath("$.entries").isEmpty());
    }

    // ───────────────────────────── hạn mức ─────────────────────────────

    @Test
    @DisplayName("Giới hạn kích thước danh sách: vượt thì TALENT_ROSTER_FULL; gỡ bớt thì mời tiếp được")
    void rosterSizeCap() throws Exception {
        setLimits(2, 20);
        Partner c = centre();
        invite(c, newEmail(), "A");
        int second = invite(c, newEmail(), "B").get("id").asInt();
        postJson("/api/talent/employer/roster/invites", employerBearer(c), inviteBody(newEmail(), "C"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_FULL"));
        mockMvc.perform(delete("/api/talent/employer/roster/" + second).header("Authorization", employerBearer(c)))
                .andExpect(status().isNoContent());
        invite(c, newEmail(), "C");
    }

    @Test
    @DisplayName("Hạn mức lời mời mỗi ngày: vượt thì TALENT_ROSTER_INVITE_RATE_LIMIT")
    void invitesPerDayLimit() throws Exception {
        setLimits(50, 3);
        Partner c = centre();
        for (int i = 0; i < 3; i++) invite(c, newEmail(), "T" + i);
        postJson("/api/talent/employer/roster/invites", employerBearer(c), inviteBody(newEmail(), "T4"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_INVITE_RATE_LIMIT"));
        mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", employerBearer(c)))
                .andExpect(jsonPath("$.invitesLeftToday").value(0));
    }

    @Test
    @DisplayName("Gửi lại lời mời: chưa đủ 24 giờ thì chặn; sau đó phát token mới và link cũ chết")
    void resendInvitation() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = invite(c, email, "An").get("id").asInt();
        String oldToken = tokenFor(rosterId, email);

        postJson("/api/talent/employer/roster/" + rosterId + "/resend", employerBearer(c), Map.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_RESEND_TOO_SOON"));
        jdbc.update("update talent_roster set invited_at = ? where id = ?", LocalDateTime.now().minusHours(25), rosterId);
        postJson("/api/talent/employer/roster/" + rosterId + "/resend", employerBearer(c), Map.of()).andExpect(status().isOk());

        consentGet(oldToken).andExpect(status().isNotFound());
        String fresh = tokenFor(rosterId, email);
        assertThat(fresh).isNotEqualTo(oldToken);
        consentGet(fresh).andExpect(status().isOk());
        // Dòng đã đồng ý thì không gửi lại được
        consentPost(fresh, "accept").andExpect(status().isOk());
        postJson("/api/talent/employer/roster/" + rosterId + "/resend", employerBearer(c), Map.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_NOT_RESENDABLE"));
    }

    @Test
    @DisplayName("Mời lại cùng email khi đang mời: trả dòng cũ, không tạo dòng thứ hai, không gửi thêm thư")
    void inviteIsIdempotent() throws Exception {
        Partner c = centre();
        String email = newEmail();
        JsonNode first = invite(c, email, "An");
        JsonNode again = invite(c, email.toUpperCase(), "An");
        assertThat(again.get("id").asInt()).isEqualTo(first.get("id").asInt());
        assertThat(rosterRepository.findByPartnerIdOrderByIdDesc(c.getId())).hasSize(1);
    }

    @Test
    @DisplayName("Hồ sơ tạo hộ: cần ít nhất một môn, chữ có SĐT/link bị chặn; email đã có hồ sơ khác thì dữ liệu bị bỏ qua")
    void managedProfileValidationAndExistingEmail() throws Exception {
        Partner c = centre();
        Map<String, Object> noSubject = managedBody(newEmail(), province());
        noSubject.put("subjects", List.of());
        postJson("/api/talent/employer/roster/managed-profiles", employerBearer(c), noSubject)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_ROSTER_MANAGED_NEEDS_SUBJECT"));
        Map<String, Object> contact = managedBody(newEmail(), province());
        contact.put("bio", "Gọi 0912 345 678 hoặc zalo.me/abc");
        postJson("/api/talent/employer/roster/managed-profiles", employerBearer(c), contact)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_PUBLIC_PROFILE_CONTACT_IN_TEXT"));
        assertThat(rosterRepository.findByPartnerIdOrderByIdDesc(c.getId())).isEmpty();

        TalentProfile existing = selfTutor(false, province());
        JsonNode entry = managed(c, existing.getEmail(), "Tinh-khac");
        assertThat(entry.get("managedProfile").asBoolean()).isFalse();
        TalentProfile after = profileRepository.findById(existing.getId()).orElseThrow();
        assertThat(after.getHeadline()).isEqualTo(existing.getHeadline());
        assertThat(after.getFullName()).isEqualTo("Nguyễn Văn An");
        assertThat(after.getManagedByPartnerId()).isNull();
    }

    // ───────────────────────────── liên hệ qua trung tâm ─────────────────────────────

    private Map<String, Object> contactBody() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("senderName", "Phu Huynh Nam");
        m.put("senderEmail", "parent-" + uid() + "@test.local");
        m.put("senderPhone", "0911222333");
        m.put("message", "Em muon hoi lich day mon Toan lop 9 vao toi thu hai.");
        return m;
    }

    @Test
    @DisplayName("Liên hệ qua trung tâm: thư tới EMAIL TRUNG TÂM (Reply-To người gửi), không lộ SĐT/email gia sư; miễn phí")
    void contactCentreDoesNotLeakTutor() throws Exception {
        Partner c = centre();
        TalentProfile tutor = selfTutor(true, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        consentPost(tokenFor(rosterId, tutor.getEmail()), "accept").andExpect(status().isOk());
        Map<String, Object> body = contactBody();

        String res = postJson("/api/public/talent/tutors/" + tutor.getPublicSlug() + "/contact-centre", null, body)
                .andExpect(status().isOk()).andExpect(jsonPath("$.sent").value(true)).andReturn().getResponse().getContentAsString();
        assertThat(res).doesNotContain(TUTOR_PHONE).doesNotContain(tutor.getEmail());

        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000)).sendEmail(eq(c.getEmail()), anyString(), html.capture(), eq((String) body.get("senderEmail")));
        assertThat(html.getValue()).contains("Phu Huynh Nam").contains("lich day mon Toan").contains("Nguyễn A.")
                .doesNotContain(TUTOR_PHONE).doesNotContain(tutor.getEmail()).doesNotContain("Nguyễn Văn An");
        // Không có thư nào tới email gia sư vì form này
        verify(emailService, never()).sendEmail(eq(tutor.getEmail()), org.mockito.ArgumentMatchers.contains("Liên hệ gia sư"),
                anyString(), anyString());
        verify(bots).verify(org.mockito.ArgumentMatchers.any(), eq("talent_roster_contact"), org.mockito.ArgumentMatchers.any(), anyString());
    }

    @Test
    @DisplayName("Liên hệ qua trung tâm: gia sư không có đại diện hoặc không công khai thì lỗi; honeypot và hạn mức hoạt động")
    void contactCentreGuards() throws Exception {
        TalentProfile plain = selfTutor(true, province());
        postJson("/api/public/talent/tutors/" + plain.getPublicSlug() + "/contact-centre", null, contactBody())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("TALENT_TUTOR_NOT_REPRESENTED"));
        postJson("/api/public/talent/tutors/khong-ton-tai/contact-centre", null, contactBody()).andExpect(status().isNotFound());

        Partner c = centre();
        TalentProfile tutor = selfTutor(true, province());
        int rosterId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        consentPost(tokenFor(rosterId, tutor.getEmail()), "accept").andExpect(status().isOk());

        Map<String, Object> bot = contactBody();
        bot.put("website", "http://spam.example");
        postJson("/api/public/talent/tutors/" + tutor.getPublicSlug() + "/contact-centre", null, bot).andExpect(status().isOk());
        verify(emailService, never()).sendEmail(eq(c.getEmail()), anyString(), anyString(), anyString());

        Map<String, Object> wrongCentre = contactBody();
        wrongCentre.put("centreSlug", "khong-phai-trung-tam");
        postJson("/api/public/talent/tutors/" + tutor.getPublicSlug() + "/contact-centre", null, wrongCentre).andExpect(status().isNotFound());

        Map<String, Object> shortMessage = contactBody();
        shortMessage.put("message", "hi");
        postJson("/api/public/talent/tutors/" + tutor.getPublicSlug() + "/contact-centre", null, shortMessage).andExpect(status().isBadRequest());

        doReturn(false).when(limiter).tryAcquirePublicIntake(anyString(), anyString());
        postJson("/api/public/talent/tutors/" + tutor.getPublicSlug() + "/contact-centre", null, contactBody())
                .andExpect(status().isTooManyRequests());
    }

    // ───────────────────────────── phân quyền + admin ─────────────────────────────

    @Test
    @DisplayName("Admin hệ thống xem được danh sách chỉ đọc (không email); trung tâm và gia sư thì không")
    void adminReadOnlyList() throws Exception {
        Partner c = centre();
        String email = newEmail();
        invite(c, email, "An");

        String body = mockMvc.perform(get("/api/admin/talent/roster").param("status", "INVITED")
                        .header("Authorization", bearer(user("sysadmin", UserRole.SYSTEM_ADMIN))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].status").value("INVITED"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).contains(c.getName()).doesNotContain(email);
        mockMvc.perform(get("/api/admin/talent/roster").header("Authorization", employerBearer(c))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/talent/roster")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Đường consent công khai không cần token đăng nhập; token ứng viên gửi vào employer/roster là 401")
    void securityChain() throws Exception {
        consentGet("token-khong-ton-tai-0123456789abc").andExpect(status().isNotFound());
        consentPost("token-khong-ton-tai-0123456789abc", "accept").andExpect(status().isNotFound());
        TalentProfile tutor = selfTutor(false, province());
        mockMvc.perform(get("/api/talent/employer/roster").header("Authorization", tutorBearer(tutor))).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/talent/employer/roster")).andExpect(status().isUnauthorized());
    }

    // ───────────────────────────── thư báo cho trung tâm ─────────────────────────────

    /** Các thư đã gửi tới email trung tâm (mỗi trung tâm trong test có email riêng nên không lẫn). */
    private List<String> centreMails(Partner c, int expected) {
        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000).times(expected)).sendEmail(eq(c.getEmail()), subject.capture(), html.capture());
        List<String> out = new java.util.ArrayList<>();
        for (int i = 0; i < expected; i++) out.add(subject.getAllValues().get(i) + "\n" + html.getAllValues().get(i));
        return out;
    }

    @Test
    @DisplayName("Gia sư đồng ý rồi rút: trung tâm nhận đúng 2 thư vi+en, có tên do trung tâm gõ + link /employer/roster, không lộ email gia sư; dùng lại link không gửi thêm")
    void centreNoticedOnConsentAndWithdraw() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = managed(c, email, province()).get("id").asInt();
        String token = tokenFor(rosterId, email);

        consentPost(token, "accept").andExpect(status().isOk());
        List<String> afterConsent = centreMails(c, 1);
        assertThat(afterConsent.get(0)).contains("đồng ý").contains("agreed").contains("Trần Thị Bình").contains("/employer/roster")
                .doesNotContain(email).doesNotContain(TUTOR_PHONE);

        consentPost(token, "accept").andExpect(status().isOk()); // dùng lại link: không đổi gì, không thư mới
        consentPost(token, "withdraw").andExpect(status().isOk());
        List<String> all = centreMails(c, 2);
        assertThat(all.get(1)).contains("rút").contains("withdrew").contains("/employer/roster").doesNotContain(email);
        verify(emailService, org.mockito.Mockito.after(600).times(2)).sendEmail(eq(c.getEmail()), anyString(), anyString());
    }

    @Test
    @DisplayName("Gia sư từ chối (kể cả hồ sơ đăng hộ bị xoá ngay): trung tâm vẫn nhận thư; trung tâm tự gỡ thì không có thư")
    void centreNoticedOnDeclineButNotOnOwnRevoke() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = managed(c, email, province()).get("id").asInt();
        String token = tokenFor(rosterId, email);
        consentPost(token, "decline").andExpect(status().isOk());
        assertThat(rosterRepository.findById(rosterId)).isEmpty(); // dòng đã bị xoá cùng hồ sơ
        List<String> mails = centreMails(c, 1);
        assertThat(mails.get(0)).contains("từ chối").contains("declined").contains("Trần Thị Bình").doesNotContain(email);

        // Đồng ý trong /me (không có token) cũng báo; trung tâm gỡ thì không tự gửi thư cho mình
        TalentProfile tutor = selfTutor(true, province());
        int mineId = invite(c, tutor.getEmail(), "An").get("id").asInt();
        mockMvc.perform(post("/api/talent/me/roster/" + mineId + "/accept").header("Authorization", tutorBearer(tutor)))
                .andExpect(status().isNoContent());
        assertThat(centreMails(c, 2).get(1)).contains("An").contains("đồng ý");
        mockMvc.perform(delete("/api/talent/employer/roster/" + mineId).header("Authorization", employerBearer(c)))
                .andExpect(status().isNoContent());
        verify(emailService, org.mockito.Mockito.after(600).times(2)).sendEmail(eq(c.getEmail()), anyString(), anyString());
    }

    @Test
    @DisplayName("Feed slug sitemap: hồ sơ đăng hộ chỉ có khi đã CONSENTED; chờ đồng ý và đã rút thì không có")
    void sitemapSlugsFollowRosterConsent() throws Exception {
        Partner c = centre();
        String email = newEmail();
        int rosterId = managed(c, email, province()).get("id").asInt();
        Integer pid = jdbc.queryForObject("select talent_profile_id from talent_roster where id = ?", Integer.class, rosterId);
        String slug = slugOf(pid);
        java.util.function.Supplier<String> feed = () -> {
            try {
                return mockMvc.perform(get("/api/public/talent/tutors/slugs")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        };
        assertThat(feed.get()).doesNotContain(slug);
        String token = tokenFor(rosterId, email);
        consentPost(token, "accept").andExpect(status().isOk());
        assertThat(feed.get()).contains(slug).doesNotContain(email);
        consentPost(token, "withdraw").andExpect(status().isOk());
        assertThat(feed.get()).doesNotContain(slug);
    }
}
