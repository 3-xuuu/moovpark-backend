package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.services.crm.CrmSubdivisions;
import com.moovpark.moovparkbackend.dto.request.TalentClassRequests.Submit;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.PublicClass;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.PublicClassDetail;
import com.moovpark.moovparkbackend.dto.response.TalentClassResponses.SubmitResult;
import com.moovpark.moovparkbackend.dto.response.TalentSitemapResponses.SitemapEntry;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.enums.GradeLevel;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassTakeStatus;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassTakeRepository;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lớp phụ huynh đăng công khai (docs/TALENT_PLAN.md Phase 2c): đăng + chuẩn hoá + lọc rủi ro, bảng tin, chi tiết, hết hạn.
 *
 * <p>Miễn phí cho phụ huynh và bên nhận lớp (tạm thời) nên không đụng Credits. Lớp sạch lên bảng tin ngay; lớp bị gắn cờ vào hàng
 * duyệt (/api/admin/talent/moderation/classes). Liên hệ phụ huynh không bao giờ nằm trong DTO công khai.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentClassService {

    /** Lớp mở của một email: chặn một người đăng hàng loạt qua form không xác minh email. */
    static final int MAX_OPEN_CLASSES_PER_EMAIL = 3;
    static final int DUPLICATE_WINDOW_DAYS = 30;
    private static final int PAGE_SIZE = 20;
    /** Trần số slug trả cho sitemap. */
    static final int MAX_SITEMAP_ENTRIES = 2000;
    private static final SecureRandom RANDOM = new SecureRandom();
    static final Set<TalentClassStatus> OPEN_STATUSES = EnumSet.of(TalentClassStatus.PENDING_REVIEW, TalentClassStatus.PUBLISHED);

    private final TalentClassRepository classes;
    private final TalentClassTakeRepository takes;
    private final TalentClassTokenService tokens;
    private final ApplicationEventPublisher events;
    private final CrmSubdivisions subdivisions;

    @Value("${app.talent.class-expire-days:30}")
    private int expireDays;

    @Value("${app.talent.class-max-takes:5}")
    private int maxTakes;

    // ───────────────────────────── đăng lớp ─────────────────────────────

    @Transactional
    public SubmitResult submit(Submit r) {
        String subject = TalentTutoringCodes.subjects(List.of(r.subject()));
        if (subject == null || subject.contains(",")) throw new BusinessException("Choose exactly one subject.");
        String grades = TalentTutoringCodes.gradeLevels(r.gradeLevels());
        String slots = TalentTutoringCodes.scheduleSlots(r.scheduleSlots());
        if (grades == null) throw new BusinessException("Choose at least one grade level.");
        if (slots == null) throw new BusinessException("Choose at least one time slot.");
        String province = blankToNull(r.province());
        String district = blankToNull(r.district());
        if (!r.online() && province == null) throw new BusinessException("Choose an area or select online learning.");
        String currency = r.feeCurrency() == null || r.feeCurrency().isBlank() ? "VND" : r.feeCurrency();
        String note = blankToNull(r.note());

        String emailHash = IdentityBlindIndex.hashOf(r.parentEmail().trim());
        if (classes.countByParentEmailHashAndStatusIn(emailHash, OPEN_STATUSES) >= MAX_OPEN_CLASSES_PER_EMAIL) {
            throw new RateLimitedException("This email already has " + MAX_OPEN_CLASSES_PER_EMAIL + " open classes.");
        }

        List<RiskFlag> flags = new ArrayList<>(TalentClassRiskFilter.scan(new TalentClassRiskFilter.Content(
                r.parentName(), note, r.feeAmount(), r.feeUnit(), currency)));
        String hash = JobPostRiskFilter.contentHash(note);
        if (hash != null && classes.existsDuplicateContent(hash, -1, EnumSet.of(TalentClassStatus.PUBLISHED,
                TalentClassStatus.PENDING_REVIEW, TalentClassStatus.REJECTED), LocalDateTime.now().minusDays(DUPLICATE_WINDOW_DAYS))) {
            flags.add(JobPostRiskFilter.duplicateFlag());
        }

        LocalDateTime now = LocalDateTime.now();
        TalentClass c = TalentClass.builder()
                .slug("pending").subject(subject).gradeLevels(grades).scheduleSlots(slots).online(r.online())
                .country(r.country() == null || r.country().isBlank() ? "VN" : r.country().trim().toUpperCase(Locale.ROOT))
                .province(province).district(district)
                .feeAmount(r.feeAmount()).feeUnit(r.feeUnit()).feeCurrency(currency).note(note)
                .parentName(r.parentName().trim()).parentPhone(r.parentPhone().trim()).parentEmail(r.parentEmail().trim())
                .parentEmailHash(emailHash).consentedAt(now).isPublic(true)
                .status(TalentClassStatus.PENDING_REVIEW).riskFlags(JobPostRiskFilter.toJson(flags)).contentHash(hash)
                .maxTakes(maxTakes).expiresAt(now.plusDays(expireDays)).build();
        c.setSlug(uniqueSlug(c));
        if (flags.isEmpty()) c.publish();
        classes.save(c);

        events.publishEvent(new TalentClassEvents.Submitted(c.getId(), tokens.issue(c.getId())));
        log.info("TalentClass submitted: id={}, status={}, flags={}", c.getId(), c.getStatus(), flags.size());
        return new SubmitResult(true, c.getId(), c.getSlug(), c.getStatus());
    }

    /** Chuẩn hoá và kiểm một lần sửa lớp, gán vào {@code c}. Trả cờ rủi ro mới của nội dung đã sửa. */
    List<RiskFlag> applyUpdate(TalentClass c, com.moovpark.moovparkbackend.dto.request.TalentClassRequests.Update r) {
        String grades = TalentTutoringCodes.gradeLevels(r.gradeLevels());
        String slots = TalentTutoringCodes.scheduleSlots(r.scheduleSlots());
        if (grades == null) throw new BusinessException("Choose at least one grade level.");
        if (slots == null) throw new BusinessException("Choose at least one time slot.");
        String province = blankToNull(r.province());
        if (!r.online() && province == null) throw new BusinessException("Choose an area or select online learning.");
        String currency = r.feeCurrency() == null || r.feeCurrency().isBlank() ? "VND" : r.feeCurrency();
        String note = blankToNull(r.note());
        List<RiskFlag> flags = new ArrayList<>(TalentClassRiskFilter.scan(new TalentClassRiskFilter.Content(
                c.getParentName(), note, r.feeAmount(), r.feeUnit(), currency)));
        String hash = JobPostRiskFilter.contentHash(note);
        if (hash != null && classes.existsDuplicateContent(hash, c.getId(), EnumSet.of(TalentClassStatus.PUBLISHED,
                TalentClassStatus.PENDING_REVIEW, TalentClassStatus.REJECTED), LocalDateTime.now().minusDays(DUPLICATE_WINDOW_DAYS))) {
            flags.add(JobPostRiskFilter.duplicateFlag());
        }
        c.setGradeLevels(grades);
        c.setScheduleSlots(slots);
        c.setOnline(r.online());
        c.setProvince(r.online() && province == null ? null : province);
        c.setDistrict(blankToNull(r.district()));
        c.setFeeAmount(r.feeAmount());
        c.setFeeUnit(r.feeUnit());
        c.setFeeCurrency(currency);
        c.setNote(note);
        c.setContentHash(hash);
        c.setRiskFlags(JobPostRiskFilter.toJson(flags));
        return flags;
    }

    // ───────────────────────────── bảng tin ─────────────────────────────

    /** Bộ lọc /classes. Mọi trường tuỳ chọn. */
    public record Filters(String subject, String grade, String province, String district, Boolean online,
                          Integer feeMin, Integer feeMax, SalaryUnit feeUnit, String feeCurrency) {}

    @Transactional(readOnly = true)
    public Page<PublicClass> board(Filters f, int page) {
        Specification<TalentClass> spec = visible().and(filter(f));
        var pageable = PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "publishedAt", "id"));
        return classes.findAll(spec, pageable).map(TalentClassService::toPublic);
    }

    /** Slug lớp ĐANG hiện công khai (cùng {@link #visible()} với bảng tin: PUBLISHED, công khai, chưa hết hạn), tối đa {@link #MAX_SITEMAP_ENTRIES}. */
    @Transactional(readOnly = true)
    public List<SitemapEntry> sitemapEntries() {
        var pageable = PageRequest.of(0, MAX_SITEMAP_ENTRIES, Sort.by(Sort.Direction.DESC, "publishedAt", "id"));
        return classes.findAll(visible(), pageable).map(c -> new SitemapEntry(c.getSlug(), c.getPublishedAt())).getContent();
    }

    /** {@code ref} là slug hoặc id số. Lớp không hiện công khai (chờ duyệt, đã đầy, hết hạn...) → 404. */
    @Transactional(readOnly = true)
    public PublicClassDetail detail(String ref) {
        TalentClass c = find(ref);
        if (!isVisible(c)) throw notFound();
        return toDetail(c);
    }

    private TalentClass find(String ref) {
        if (ref != null && ref.matches("\\d{1,9}")) return classes.findById(Integer.parseInt(ref)).orElseThrow(TalentClassService::notFound);
        return classes.findBySlug(ref == null ? "" : ref).orElseThrow(TalentClassService::notFound);
    }

    static boolean isVisible(TalentClass c) {
        return c.getStatus() == TalentClassStatus.PUBLISHED && c.isPublic() && c.getExpiresAt().isAfter(LocalDateTime.now());
    }

    private static Specification<TalentClass> visible() {
        return (root, q, cb) -> cb.and(cb.equal(root.get("status"), TalentClassStatus.PUBLISHED), cb.isTrue(root.get("isPublic")),
                cb.greaterThan(root.<LocalDateTime>get("expiresAt"), LocalDateTime.now()));
    }

    private Specification<TalentClass> filter(Filters f) {
        Set<String> provinceNames = f.province() == null || f.province().isBlank() ? null : subdivisions.spellings(f.province());
        return (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (f.subject() != null && !f.subject().isBlank()) {
                String s = f.subject().trim();
                if ("OTHER".equalsIgnoreCase(s)) ps.add(cb.like(root.get("subject"), TalentTutoringCodes.OTHER_SUBJECT_PREFIX + "%"));
                else ps.add(cb.equal(root.get("subject"), TalentTutoringCodes.subjects(List.of(s))));
            }
            if (f.grade() != null && !f.grade().isBlank()) {
                String g = f.grade().trim().toUpperCase(Locale.ROOT);
                try {
                    GradeLevel.valueOf(g);
                } catch (IllegalArgumentException e) {
                    throw new BusinessException("Unknown grade level: " + f.grade());
                }
                ps.add(TalentTutoringCodes.containsCode(cb, root.get("gradeLevels"), g));
            }
            if (f.online() != null) ps.add(cb.equal(root.get("online"), f.online()));
            if (provinceNames != null) ps.add(cb.lower(root.get("province")).in(provinceNames));
            if (f.district() != null && !f.district().isBlank()) {
                ps.add(cb.equal(cb.lower(root.get("district")), f.district().trim().toLowerCase(Locale.ROOT)));
            }
            if (f.feeUnit() != null) ps.add(cb.equal(root.get("feeUnit"), f.feeUnit()));
            if (f.feeCurrency() != null && !f.feeCurrency().isBlank()) {
                ps.add(cb.equal(root.get("feeCurrency"), f.feeCurrency().trim().toUpperCase(Locale.ROOT)));
            }
            if (f.feeMin() != null) ps.add(cb.greaterThanOrEqualTo(root.<Integer>get("feeAmount"), f.feeMin()));
            if (f.feeMax() != null) ps.add(cb.lessThanOrEqualTo(root.<Integer>get("feeAmount"), f.feeMax()));
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    // ───────────────────────────── hết hạn ─────────────────────────────

    /** Hết hạn một lớp: ẩn khỏi bảng tin, lượt nhận còn chờ chuyển về NOT_SELECTED. Gọi từ job, mỗi lớp một transaction. */
    @Transactional
    public boolean expire(Integer classId, LocalDateTime now) {
        TalentClass c = classes.findForUpdate(classId).orElse(null);
        if (c == null || !OPEN_STATUSES.contains(c.getStatus()) || !c.getExpiresAt().isBefore(now)) return false;
        c.setStatus(TalentClassStatus.EXPIRED);
        classes.save(c);
        releaseAndNotify(c.getId(), TalentClassEvents.ReleaseReason.EXPIRED);
        return true;
    }

    /**
     * Các lượt nhận còn chờ phụ huynh chọn → NOT_SELECTED (lớp đóng, hết hạn, đã chọn người khác hoặc bị gỡ).
     * @return id các lượt vừa chuyển (chỉ những lượt đang PENDING; lượt phụ huynh đã bấm "Không phù hợp" giữ nguyên)
     */
    List<Integer> releasePending(Integer classId) {
        List<Integer> released = new ArrayList<>();
        for (var t : takes.findByClassIdOrderByCreatedAtAsc(classId)) {
            if (t.getStatus() == TalentClassTakeStatus.PENDING) {
                t.setStatus(TalentClassTakeStatus.NOT_SELECTED);
                takes.save(t);
                released.add(t.getId());
            }
        }
        return released;
    }

    /** {@link #releasePending} rồi báo những người chưa được chọn (thư lịch sự, không có dữ liệu phụ huynh) sau khi commit. */
    void releaseAndNotify(Integer classId, TalentClassEvents.ReleaseReason reason) {
        List<Integer> released = releasePending(classId);
        if (!released.isEmpty()) events.publishEvent(new TalentClassEvents.Released(classId, released, reason));
    }

    // ───────────────────────────── mapping ─────────────────────────────

    static PublicClass toPublic(TalentClass c) {
        return new PublicClass(c.getId(), c.getSlug(), c.getSubject(), TalentTutoringCodes.split(c.getGradeLevels()),
                TalentTutoringCodes.split(c.getScheduleSlots()), c.isOnline(), c.getCountry(), c.getProvince(), c.getDistrict(),
                c.getFeeAmount(), c.getFeeUnit(), c.getFeeCurrency(), c.getPublishedAt());
    }

    static PublicClassDetail toDetail(TalentClass c) {
        return new PublicClassDetail(c.getId(), c.getSlug(), c.getSubject(), TalentTutoringCodes.split(c.getGradeLevels()),
                TalentTutoringCodes.split(c.getScheduleSlots()), c.isOnline(), c.getCountry(), c.getProvince(), c.getDistrict(),
                c.getFeeAmount(), c.getFeeUnit(), c.getFeeCurrency(), c.getNote(), c.getPublishedAt(), c.getExpiresAt());
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Class not found.");
    }

    private String uniqueSlug(TalentClass c) {
        String base = SlugGenerator.toSlug("lop " + TalentClassLabels.subject(c.getSubject()) + " "
                + TalentClassLabels.grades(c.getGradeLevels()) + " " + TalentClassLabels.area(c));
        if (base.length() > 120) base = base.substring(0, 120).replaceAll("-+$", "");
        String slug;
        do {
            slug = base + "-" + Integer.toHexString(RANDOM.nextInt(0x1000000) | 0x100000);
        } while (classes.findBySlug(slug).isPresent());
        return slug;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
