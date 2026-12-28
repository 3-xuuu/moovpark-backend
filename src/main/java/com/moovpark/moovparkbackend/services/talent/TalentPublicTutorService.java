package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.services.crm.CrmSubdivisions;
import com.moovpark.moovparkbackend.dto.response.TalentSitemapResponses.SitemapEntry;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.Representative;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.TutorCard;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.TutorCertificate;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.TutorDetail;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.TutorPage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentCertificate;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentRoster;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.TalentRosterStatus;
import com.moovpark.moovparkbackend.repositories.TalentCertificateRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Hồ sơ gia sư công khai (docs/TALENT_PLAN.md Phase 2a).
 *
 * <p><b>Quy tắc hiển thị, ở MỘT chỗ:</b> {@link #visible()}. Gia sư chỉ có mặt ở danh sách và trang chi tiết khi
 * {@code openToWork = true} VÀ một trong hai: (a) {@code publicProfile = true} do gia sư tự bật; (b) hồ sơ do trung tâm tạo hộ
 * ({@code managedByPartnerId}) mà gia sư đã ĐỒNG Ý với đúng trung tâm đó (talent_roster CONSENTED, trung tâm còn hoạt động).
 * Rút / từ chối / gỡ thì (b) tắt ngay vì điều kiện được tính lúc truy vấn, không có cờ lưu sẵn để quên cập nhật. Hồ sơ không
 * hiện trả 404 (không phải 403) để không ai dò được "slug này có thật nhưng bị ẩn".</p>
 *
 * <p>DTO công khai không có email, SĐT, CV, toạ độ, file chứng chỉ; chỉ chứng chỉ admin đã xác minh. Liên hệ chỉ ra qua
 * {@link TalentTutorOutreachService} sau khi tổ chức đăng nhập mở khoá.</p>
 */
@Service
@RequiredArgsConstructor
public class TalentPublicTutorService {

    static final int MAX_PAGE_SIZE = 24;
    /** Trần số slug trả cho sitemap (một sitemap.xml tối đa 50.000 URL; còn chừa chỗ cho tin và lớp). */
    static final int MAX_SITEMAP_ENTRIES = 2000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String SLUG_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";

    public enum TutorSort { RECOMMENDED, NEWEST, EXPERIENCE }

    private final TalentProfileRepository profiles;
    private final TalentCertificateRepository certificates;
    private final TalentRosterDirectory rosterDirectory;
    private final CrmSubdivisions subdivisions;

    /** Điều kiện duy nhất quyết định một hồ sơ có công khai hay không. */
    public static Specification<TalentProfile> visible() {
        return (root, query, cb) -> {
            Predicate base = cb.and(cb.isTrue(root.get("openToWork")), cb.isNotNull(root.get("publicSlug")),
                    cb.isNull(root.get("reportHiddenAt")));
            Predicate selfPublic = cb.isTrue(root.get("publicProfile"));
            Subquery<Integer> consented = query.subquery(Integer.class);
            Root<TalentRoster> r = consented.from(TalentRoster.class);
            Root<Partner> org = consented.from(Partner.class);
            consented.select(r.get("id")).where(
                    cb.equal(r.get("talentProfileId"), root.get("id")),
                    cb.equal(r.get("partnerId"), root.get("managedByPartnerId")),
                    cb.equal(r.get("status"), TalentRosterStatus.CONSENTED),
                    cb.equal(org.get("id"), r.get("partnerId")),
                    cb.equal(org.get("status"), PartnerStatus.ACTIVATE));
            Predicate managedConsented = cb.and(cb.isNotNull(root.get("managedByPartnerId")), cb.exists(consented));
            return cb.and(base, cb.or(selfPublic, managedConsented));
        };
    }

    @Transactional(readOnly = true)
    public TutorPage search(String subject, String grade, String province, Boolean online, List<String> slots,
                            TutorSort sort, int page, int size) {
        int pageSize = Math.max(1, Math.min(MAX_PAGE_SIZE, size));
        int pageIndex = Math.max(0, Math.min(page, 10_000));
        Specification<TalentProfile> spec = visible().and(filters(subject, grade, province, online, slots));
        var result = profiles.findAll(spec.and(ordered(sort)), PageRequest.of(pageIndex, pageSize));

        Map<Integer, Long> verifiedByProfile = verifiedCertificates(result.getContent()).stream()
                .collect(Collectors.groupingBy(TalentCertificate::getTalentProfileId, Collectors.counting()));
        Map<Integer, List<Representative>> reps = rosterDirectory.representatives(
                result.getContent().stream().map(TalentProfile::getId).toList());
        List<TutorCard> cards = result.getContent().stream()
                .map(p -> card(p, verifiedByProfile.getOrDefault(p.getId(), 0L).intValue(), reps.getOrDefault(p.getId(), List.of())))
                .toList();
        return new TutorPage(cards, result.getTotalElements(), result.getTotalPages(), pageIndex, pageSize);
    }

    @Transactional(readOnly = true)
    public TutorDetail detail(String slug) {
        TalentProfile p = findVisible(slug);
        List<TutorCertificate> verified = verifiedCertificates(List.of(p)).stream()
                .map(c -> new TutorCertificate(c.getName())).toList();
        return new TutorDetail(p.getPublicSlug(), TalentTutorNames.display(p.getFullName()), p.getHeadline(), p.getBio(),
                p.getYearsExp(), p.getProvince(), p.getCountry(), p.isTeachOnline(), p.getTeachRadiusKm(),
                TalentTutoringCodes.split(p.getSubjects()), TalentTutoringCodes.split(p.getGradeLevels()),
                TalentTutoringCodes.split(p.getAvailability()), verified, p.getVideoUrl(), p.getIdentityVerifiedAt() != null,
                rosterDirectory.representatives(List.of(p.getId())).getOrDefault(p.getId(), List.of()), p.getAvatarUrl());
    }

    /** Slug của hồ sơ ĐANG hiện công khai (cùng {@link #visible()} với danh sách), mới cập nhật trước, tối đa {@link #MAX_SITEMAP_ENTRIES}. */
    @Transactional(readOnly = true)
    public List<SitemapEntry> sitemapEntries() {
        return profiles.findAll(visible(), PageRequest.of(0, MAX_SITEMAP_ENTRIES, Sort.by(Sort.Direction.DESC, "id")))
                .map(p -> new SitemapEntry(p.getPublicSlug(), p.getUpdatedAt())).getContent();
    }

    /** Hồ sơ đang hiện công khai theo slug, hoặc 404. */
    @Transactional(readOnly = true)
    /** Trong các id đã cho, những hồ sơ đang công khai (cùng {@link #visible()}); một truy vấn. */
    public java.util.Set<Integer> visibleIds(java.util.Collection<Integer> ids) {
        if (ids.isEmpty()) return java.util.Set.of();
        return profiles.findAll(visible().and((r, q, cb) -> r.get("id").in(ids))).stream()
                .map(TalentProfile::getId).collect(java.util.stream.Collectors.toSet());
    }

    public TalentProfile findVisible(String slug) {
        if (slug == null || slug.isBlank() || slug.length() > 80) throw notFound();
        return profiles.findOne(visible().and((r, q, cb) -> cb.equal(r.get("publicSlug"), slug)))
                .orElseThrow(TalentPublicTutorService::notFound);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Tutor not found.");
    }

    // ───────────────────────────── Gia sư tự bật / tắt ─────────────────────────────

    /**
     * Áp công tắc {@code publicProfile} từ PUT /me, gọi SAU khi mọi trường khác đã áp. Bật cần: đang mở nhận việc, có tên thật
     * (không phải phần trước @ của email do hệ thống điền tạm), có ít nhất một môn, và headline/bio không chứa liên hệ
     * ngoài hệ thống. Đang công khai mà sửa headline/bio chèn liên hệ thì cũng bị chặn.
     */
    public void applyPublicSetting(TalentProfile profile, Boolean requested) {
        if (Boolean.FALSE.equals(requested)) {
            profile.setPublicProfile(false);
            return;
        }
        boolean turningOn = Boolean.TRUE.equals(requested);
        if (!turningOn && !profile.isPublicProfile()) return;
        if (turningOn) {
            if (!Boolean.TRUE.equals(profile.getOpenToWork())) {
                throw new BusinessException("TALENT_PUBLIC_PROFILE_NEEDS_OPEN_TO_WORK",
                        "Turn on \"open to work\" before making your profile public.");
            }
            if (!hasRealName(profile)) {
                throw new BusinessException("TALENT_PUBLIC_PROFILE_NEEDS_NAME",
                        "Enter your real full name before making your profile public.");
            }
            if (TalentTutoringCodes.split(profile.getSubjects()).isEmpty()) {
                throw new BusinessException("TALENT_PUBLIC_PROFILE_NEEDS_SUBJECT",
                        "Pick at least one subject before making your profile public.");
            }
        }
        assertNoContactInText(profile);
        profile.setPublicProfile(true);
        if (profile.getPublicSlug() == null) profile.setPublicSlug(newSlug(profile.getFullName()));
    }

    /** Tên khác phần trước @ của email (giá trị tạm lúc đăng nhập lần đầu), nếu không email sẽ lộ ra công khai. */
    private static boolean hasRealName(TalentProfile p) {
        String name = p.getFullName() == null ? "" : p.getFullName().trim();
        if (name.isEmpty()) return false;
        String email = p.getEmail() == null ? "" : p.getEmail();
        int at = email.indexOf('@');
        return at <= 0 || !name.equalsIgnoreCase(email.substring(0, at));
    }

    static void assertNoContactInText(TalentProfile p) {
        var flags = JobPostRiskFilter.scan(new JobPostRiskFilter.Content(p.getHeadline(), p.getBio(), null, null,
                null, null, null, null));
        if (flags.stream().anyMatch(f -> JobPostRiskFilter.CONTACT_IN_TEXT.equals(f.code()))) {
            throw new BusinessException("TALENT_PUBLIC_PROFILE_CONTACT_IN_TEXT",
                    "Remove phone numbers, emails, links and Zalo/Facebook mentions from your headline and bio. "
                            + "Employers get your contact through MoovPark.");
        }
    }

    /** Chỉ chạy khi đang công khai: sửa headline/bio không được chèn liên hệ. */
    public void assertStillSafe(TalentProfile profile) {
        if (profile.isPublicProfile()) assertNoContactInText(profile);
    }

    /** Cấp slug công khai nếu chưa có (hồ sơ đăng hộ nhận slug lúc tạo, vẫn ẩn tới khi gia sư đồng ý). */
    void ensureSlug(TalentProfile profile) {
        if (profile.getPublicSlug() == null) profile.setPublicSlug(newSlug(profile.getFullName()));
    }

    private String newSlug(String fullName) {
        String base = SlugGenerator.toSlug(TalentTutoringCodes.matchKey(TalentTutorNames.display(fullName)));
        base = base.isBlank() ? "tutor" : base.substring(0, Math.min(base.length(), 40));
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder suffix = new StringBuilder();
            for (int i = 0; i < 8; i++) suffix.append(SLUG_ALPHABET.charAt(RANDOM.nextInt(SLUG_ALPHABET.length())));
            String slug = base + "-" + suffix;
            if (profiles.findOne((r, q, cb) -> cb.equal(r.get("publicSlug"), slug)).isEmpty()) return slug;
        }
        throw new IllegalStateException("Could not allocate a public tutor slug.");
    }

    // ───────────────────────────── nội bộ ─────────────────────────────

    private Specification<TalentProfile> filters(String subject, String grade, String province, Boolean online,
                                                        List<String> slots) {
        // Chuẩn hoá mã TRƯỚC khi vào truy vấn: mã lạ -> 400, không bao giờ nối chuỗi người dùng vào LIKE.
        String subjectCode = hasText(subject) ? TalentTutoringCodes.subjects(List.of(subject)) : null;
        if (subjectCode != null && (subjectCode.contains("%") || subjectCode.contains("_") || subjectCode.contains("\\"))) {
            throw new BusinessException("Unknown subject: " + subject);
        }
        String gradeCode = hasText(grade) ? TalentTutoringCodes.gradeLevels(List.of(grade)) : null;
        List<String> slotCodes = slots == null ? List.of()
                : slots.stream().filter(TalentPublicTutorService::hasText)
                        .map(s -> TalentTutoringCodes.scheduleSlots(List.of(s))).toList();
        Set<String> provinceNames = hasText(province) ? subdivisions.spellings(province) : null;
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (subjectCode != null) where.add(TalentTutoringCodes.containsCode(cb, root.get("subjects"), subjectCode));
            if (gradeCode != null) where.add(TalentTutoringCodes.containsCode(cb, root.get("gradeLevels"), gradeCode));
            if (provinceNames != null) where.add(cb.lower(root.get("province")).in(provinceNames));
            if (Boolean.TRUE.equals(online)) where.add(cb.isTrue(root.get("teachOnline")));
            if (!slotCodes.isEmpty()) {
                where.add(cb.or(slotCodes.stream()
                        .map(code -> TalentTutoringCodes.containsCode(cb, root.get("availability"), code))
                        .toArray(Predicate[]::new)));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    /**
     * Thứ tự nằm trong Specification (không qua Pageable.sort): Criteria API của Spring Data không hỗ trợ NULLS LAST. Spring tự
     * xoá orderBy của spec ở truy vấn đếm. Luôn kết bằng id giảm dần để thứ tự ổn định giữa các trang.
     */
    private static Specification<TalentProfile> ordered(TutorSort sort) {
        TutorSort effective = sort == null ? TutorSort.RECOMMENDED : sort;
        return (root, query, cb) -> {
            if (query.getResultType() == Long.class || query.getResultType() == long.class) return null;
            var nullsLast = switch (effective) {
                case NEWEST -> null;
                case EXPERIENCE -> root.get("yearsExp");
                case RECOMMENDED -> root.get("identityVerifiedAt");
            };
            List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();
            if (nullsLast != null) {
                orders.add(cb.asc(cb.selectCase().when(cb.isNull(nullsLast), 1).otherwise(0)));
                if (effective == TutorSort.EXPERIENCE) orders.add(cb.desc(nullsLast));
            }
            orders.add(cb.desc(root.get("id")));
            query.orderBy(orders);
            return null;
        };
    }

    private List<TalentCertificate> verifiedCertificates(List<TalentProfile> list) {
        if (list.isEmpty()) return List.of();
        return certificates.findByTalentProfileIdInOrderByIdAsc(list.stream().map(TalentProfile::getId).toList()).stream()
                .filter(c -> c.getVerifiedAt() != null).toList();
    }

    private static TutorCard card(TalentProfile p, int verifiedCertificates, List<Representative> representedBy) {
        return new TutorCard(p.getPublicSlug(), TalentTutorNames.display(p.getFullName()), p.getHeadline(), p.getYearsExp(),
                p.getProvince(), p.getCountry(), p.isTeachOnline(), TalentTutoringCodes.split(p.getSubjects()),
                TalentTutoringCodes.split(p.getGradeLevels()), p.getIdentityVerifiedAt() != null, verifiedCertificates,
                representedBy, p.getAvatarUrl());
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
