package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TalentClass;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentReport;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.TalentClassStatus;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.repositories.TalentReportRepository;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Báo cáo tin / hồ sơ gia sư / lớp phụ huynh từ khách (docs/TALENT_PLAN.md Phase 1). Mỗi IP chỉ tính một lần cho một đối
 * tượng; đủ {@code app.talent.report-hide-threshold} người báo cáo khác nhau thì đối tượng tự ẩn chờ admin:
 * tin và lớp về PENDING_REVIEW (hàng duyệt có sẵn), hồ sơ gia sư ẩn bằng {@code report_hidden_at}.
 * Admin khoá một tổ chức Lite bằng cách chuyển SUSPENDED: tin của họ rời công khai và không ghi được nữa.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TalentReportService {

    public static final String JOB_POST = "JOB_POST";
    public static final String TUTOR = "TUTOR";
    public static final String CLASS = "CLASS";
    public static final String REPORTED_FLAG = "REPORTED";

    public enum Reason { SCAM, FEE_BEFORE_CLASS, CONTACT_IN_TEXT, INAPPROPRIATE, OTHER }

    private final TalentReportRepository reports;
    private final JobPostRepository jobPosts;
    private final TalentProfileRepository profiles;
    private final TalentClassRepository classes;
    private final PartnerRepository partners;
    private final TalentOpenInterviews openInterviews;
    private final TalentAlertTokens fingerprints;

    @Value("${app.talent.report-hide-threshold:3}")
    private int hideThreshold;

    /** Một báo cáo đã xử lý xong (kể cả báo cáo lặp, lặng lẽ bỏ qua để người xấu không dò được ai đã báo). */
    @Transactional
    public void report(String type, String slug, Reason reason, String note, String clientIp) {
        Integer id = resolvePublicTarget(type, slug);
        String who = fingerprints.fingerprint(clientIp);
        if (reports.existsByTargetTypeAndTargetIdAndReporterHashAndResolvedAtIsNull(type, id, who)) return;
        reports.save(TalentReport.builder().targetType(type).targetId(id).reporterHash(who)
                .reason(reason.name()).note(note == null || note.isBlank() ? null : note.trim()).build());
        long count = reports.countByTargetTypeAndTargetIdAndResolvedAtIsNull(type, id);
        if (count >= hideThreshold) hide(type, id, count);
    }

    private Integer resolvePublicTarget(String type, String slug) {
        return switch (type) {
            case JOB_POST -> jobPosts.findBySlugAndStatus(slug, JobPostStatus.PUBLISHED).map(JobPost::getId)
                    .orElseThrow(() -> new ResourceNotFoundException("Job post not found."));
            case TUTOR -> profiles.findByPublicSlug(slug).filter(p -> p.getReportHiddenAt() == null).map(TalentProfile::getId)
                    .orElseThrow(() -> new ResourceNotFoundException("Tutor not found."));
            case CLASS -> classes.findBySlug(slug).filter(c -> c.getStatus() == TalentClassStatus.PUBLISHED).map(TalentClass::getId)
                    .orElseThrow(() -> new ResourceNotFoundException("Class not found."));
            default -> throw new BusinessException("TALENT_REPORT_TYPE", "Unknown report target.");
        };
    }

    private void hide(String type, Integer id, long count) {
        switch (type) {
            case JOB_POST -> jobPosts.findById(id).filter(p -> p.getStatus() == JobPostStatus.PUBLISHED).ifPresent(p -> {
                List<RiskFlag> flags = new ArrayList<>(JobPostRiskFilter.fromJson(p.getRiskFlags()));
                flags.removeIf(f -> REPORTED_FLAG.equals(f.code()));
                flags.add(new RiskFlag(REPORTED_FLAG, "Reported by " + count + " visitors"));
                p.hideForReports(JobPostRiskFilter.toJson(flags));
                jobPosts.save(p);
            });
            case TUTOR -> profiles.findById(id).ifPresent(p -> {
                if (p.getReportHiddenAt() == null) {
                    p.setReportHiddenAt(LocalDateTime.now());
                    profiles.save(p);
                }
            });
            case CLASS -> classes.findById(id).filter(c -> c.getStatus() == TalentClassStatus.PUBLISHED).ifPresent(c -> {
                c.setStatus(TalentClassStatus.PENDING_REVIEW);
                classes.save(c);
            });
            default -> { }
        }
        log.info("Talent report threshold reached: type={}, id={}, reports={}", type, id, count);
    }

    // ───────────────────────── Admin ─────────────────────────

    public record ReasonCount(String reason, long count) {}

    public record ReportedItem(String targetType, Integer targetId, String title, String ref, long reports,
                               LocalDateTime latestAt, boolean hidden, Integer partnerId, String partnerName,
                               boolean partnerSuspended, boolean partnerLite, List<ReasonCount> reasons) {}

    @Transactional(readOnly = true)
    public List<ReportedItem> openItems() {
        List<ReportedItem> out = new ArrayList<>();
        for (Object[] row : reports.openTargets()) {
            String type = (String) row[0];
            Integer id = (Integer) row[1];
            long count = (Long) row[2];
            LocalDateTime latest = (LocalDateTime) row[3];
            Map<String, Long> byReason = new LinkedHashMap<>();
            reports.findByTargetTypeAndTargetIdAndResolvedAtIsNullOrderByCreatedAtDesc(type, id)
                    .forEach(r -> byReason.merge(r.getReason(), 1L, Long::sum));
            List<ReasonCount> reasons = byReason.entrySet().stream().map(e -> new ReasonCount(e.getKey(), e.getValue())).toList();
            switch (type) {
                case JOB_POST -> jobPosts.findById(id).ifPresent(p -> {
                    Partner org = partners.findById(p.getPartnerId()).orElse(null);
                    out.add(new ReportedItem(type, id, p.getTitle(), p.getSlug(), count, latest,
                            p.getStatus() != JobPostStatus.PUBLISHED, p.getPartnerId(), org == null ? null : org.getName(),
                            org != null && org.getStatus() == PartnerStatus.SUSPENDED,
                            org != null && org.getTenantKind() == TenantKind.TALENT_LITE, reasons));
                });
                case TUTOR -> profiles.findById(id).ifPresent(p -> out.add(new ReportedItem(type, id,
                        p.getHeadline() == null || p.getHeadline().isBlank() ? "Tutor #" + id : p.getHeadline(), p.getPublicSlug(),
                        count, latest, p.getReportHiddenAt() != null, null, null, false, false, reasons)));
                case CLASS -> classes.findById(id).ifPresent(c -> out.add(new ReportedItem(type, id,
                        c.getSubject() + (c.getProvince() == null ? "" : " · " + c.getProvince()), c.getSlug(), count, latest,
                        c.getStatus() != TalentClassStatus.PUBLISHED, null, null, false, false, reasons)));
                default -> { }
            }
        }
        return out;
    }

    /** Bỏ qua báo cáo: đóng mọi báo cáo đang mở; hồ sơ gia sư hiện lại. Tin / lớp đã về hàng duyệt thì duyệt ở đó. */
    @Transactional
    public void dismiss(String type, Integer id, Integer adminUserId) {
        reports.resolveAll(type, id, LocalDateTime.now(), adminUserId);
        if (TUTOR.equals(type)) {
            profiles.findById(id).ifPresent(p -> {
                p.setReportHiddenAt(null);
                profiles.save(p);
            });
        }
    }

    /** Khoá tổ chức Lite: SUSPENDED nên tin rời công khai và không ghi được. Khách MoovOS dùng quản lý đối tác sẵn có. */
    @Transactional
    public void suspendLiteOrg(Integer partnerId, Integer adminUserId) {
        Partner org = liteOrg(partnerId);
        org.setStatus(PartnerStatus.SUSPENDED);
        partners.save(org);
        openInterviews.afterSuspension(partnerId);
        log.info("Talent Lite org suspended: partner={}, admin={}", partnerId, adminUserId);
    }

    @Transactional
    public void reinstateLiteOrg(Integer partnerId, Integer adminUserId) {
        Partner org = liteOrg(partnerId);
        org.setStatus(PartnerStatus.ACTIVATE);
        partners.save(org);
        log.info("Talent Lite org reinstated: partner={}, admin={}", partnerId, adminUserId);
    }

    /**
     * Admin đã đối chiếu giấy phép kinh doanh ngoài hệ thống: bật hoặc gỡ {@code verifiedAt} của tổ chức Lite. Chỉ cột này mới
     * cho Lite huy hiệu "Verified Partner" công khai (xem JobPostServiceImpl#isVerifiedEmployer).
     */
    @Transactional
    public void setLiteVerified(Integer partnerId, boolean verified, Integer adminUserId) {
        Partner org = liteOrg(partnerId);
        org.setVerifiedAt(verified ? LocalDateTime.now() : null);
        partners.save(org);
        log.info("Talent Lite org verified={}: partner={}, admin={}", verified, partnerId, adminUserId);
    }

    private Partner liteOrg(Integer partnerId) {
        Partner org = partners.findById(partnerId).orElseThrow(() -> new ResourceNotFoundException("Organisation not found."));
        if (org.getTenantKind() != TenantKind.TALENT_LITE) {
            throw new BusinessException("TALENT_NOT_LITE", "Only Talent Lite organisations can be suspended here.");
        }
        return org;
    }
}
