package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.dto.request.ApplicantSearchRequests.ApplicantFilter;
import com.moovpark.moovparkbackend.dto.request.ApplicantSearchRequests.ApplicantSort;
import com.moovpark.moovparkbackend.dto.response.ApplicantSearchResponses.ApplicantRow;
import com.moovpark.moovparkbackend.dto.response.ApplicantSearchResponses.ApplicantSearchResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.BulkStageResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.JobApplication;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.JobApplicationRepository;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.talent.TalentMatchScorer.MatchScore;
import com.moovpark.moovparkbackend.utils.IdentityBlindIndex;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Màn "Tất cả ứng viên": tìm hồ sơ trên mọi tin tuyển của trung tâm (và chi nhánh), lọc, đếm theo trạng thái,
 * sắp xếp, phân trang ở server.
 *
 * <p>Hai bước. (1) SQL lọc mọi điều kiện cột được và chỉ lấy các cột nhẹ cần cho điểm khớp (không nạp email/SĐT
 * đã mã hoá). (2) Java chấm điểm khớp, lọc theo điểm/khoảng cách, đếm, sắp xếp, cắt trang; chỉ nạp đầy đủ các
 * hồ sơ của trang hiện tại. Điểm khớp không tính được trong SQL nên bước 2 là bắt buộc; quét tối đa
 * {@link #MAX_SCAN} hồ sơ mới nhất, đủ cho vài nghìn hồ sơ mỗi trung tâm.</p>
 */
@Service
@RequiredArgsConstructor
public class ApplicantSearchService {

    static final int MAX_SCAN = 10_000;
    private static final int MAX_PAGE_SIZE = 200;
    /** Trần cho xuất Excel và chuyển trạng thái hàng loạt theo bộ lọc. */
    private static final int MAX_BULK = 5_000;

    private final EntityManager entityManager;
    private final JobPostRepository jobPostRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobApplicationService jobApplicationService;
    private final DelegationGuard delegationGuard;

    /** Một hồ sơ sau bước SQL, kèm điểm khớp đã chấm. */
    private record Candidate(Integer applicationId, Integer jobPostId, ApplicationStage stage, LocalDateTime appliedAt,
                             Integer rating, Integer yearsExp, MatchScore match) {}

    private record Scan(List<Candidate> matched, Map<ApplicationStage, Long> stageCounts, Map<Integer, JobPost> jobs,
                        boolean truncated) {}

    @Transactional(readOnly = true)
    public ApplicantSearchResult search(Integer partnerId, ApplicantFilter filter, Pageable pageable) {
        Scan scan = scan(partnerId, filter);
        int size = Math.max(1, Math.min(MAX_PAGE_SIZE, pageable.getPageSize()));
        int page = Math.max(0, pageable.getPageNumber());
        int from = Math.min(page * size, scan.matched().size());
        int to = Math.min(from + size, scan.matched().size());

        List<JobApplication> apps = load(scan.matched().subList(from, to));
        List<JobApplicationSummary> summaries = jobApplicationService.summarize(apps, scan.jobs());
        List<ApplicantRow> rows = new ArrayList<>(summaries.size());
        for (int i = 0; i < apps.size(); i++) {
            JobPost job = scan.jobs().get(apps.get(i).getJobPostId());
            rows.add(new ApplicantRow(job.getId(), job.getTitle(), summaries.get(i)));
        }
        int totalPages = (int) Math.ceil((double) scan.matched().size() / size);
        return new ApplicantSearchResult(rows, scan.matched().size(), totalPages, page, size,
                scan.stageCounts(), scan.truncated());
    }

    /** {@code ids} rỗng = toàn bộ kết quả lọc; có giá trị = chỉ các id đó trong kết quả lọc. */
    @Transactional(readOnly = true)
    public byte[] export(Integer partnerId, ApplicantFilter filter, List<Integer> ids, String lang, String exportedByName) {
        Scan scan = scan(partnerId, filter);
        List<Candidate> targets = scan.matched().stream()
                .filter(c -> ids == null || ids.isEmpty() || ids.contains(c.applicationId()))
                .limit(MAX_BULK)
                .toList();
        return jobApplicationService.exportApplicationsAcrossJobs(load(targets), scan.jobs(), lang, exportedByName);
    }

    /**
     * Chuyển trạng thái nhiều hồ sơ trên nhiều tin: nhóm theo tin rồi gọi lại bulkMoveStage của từng tin,
     * nên giữ nguyên kiểm quyền, bỏ qua hồ sơ đã kết thúc, và email ứng viên như ở Kanban.
     * Id không thuộc trung tâm bị tính là bỏ qua.
     */
    @Transactional
    public BulkStageResult bulkMoveStage(Integer partnerId, List<Integer> applicationIds, ApplicationStage stage) {
        // Từ chối ngay cả khi không id nào thuộc trung tâm: HIRED chỉ đi qua hire() (TALENT_PLAN B1).
        com.moovpark.moovparkbackend.services.JobApplicationService.assertManualStageAllowed(stage);
        Map<Integer, JobPost> jobs = visibleJobs(partnerId);
        List<Integer> ids = applicationIds.stream().filter(java.util.Objects::nonNull).distinct().limit(MAX_BULK).toList();
        Map<Integer, List<Integer>> idsByJob = jobApplicationRepository.findAllById(ids).stream()
                .filter(a -> jobs.containsKey(a.getJobPostId()))
                .collect(Collectors.groupingBy(JobApplication::getJobPostId, LinkedHashMap::new,
                        Collectors.mapping(JobApplication::getId, Collectors.toList())));
        int moved = 0;
        for (var entry : idsByJob.entrySet()) {
            moved += jobApplicationService.bulkMoveStage(entry.getKey(), partnerId, entry.getValue(), stage).moved();
        }
        return new BulkStageResult(moved, ids.size() - moved);
    }

    // ══════════════════════════════════════════════════════════

    private Map<Integer, JobPost> visibleJobs(Integer partnerId) {
        delegationGuard.assertDelegated(partnerId, DelegatedCapability.MANAGE_RECRUITMENT);
        return jobPostRepository.findVisibleToCaller(partnerId, Pageable.unpaged()).getContent().stream()
                .collect(Collectors.toMap(JobPost::getId, Function.identity()));
    }

    private Scan scan(Integer partnerId, ApplicantFilter rawFilter) {
        ApplicantFilter f = rawFilter == null ? emptyFilter() : rawFilter;
        Map<Integer, JobPost> jobs = visibleJobs(partnerId);
        if (f.jobPostId() != null && !jobs.containsKey(f.jobPostId())) {
            throw new ResourceNotFoundException("Job post not found.");
        }
        List<Integer> jobIds = f.jobPostId() != null ? List.of(f.jobPostId()) : List.copyOf(jobs.keySet());

        Map<ApplicationStage, Long> counts = new EnumMap<>(ApplicationStage.class);
        for (ApplicationStage s : ApplicationStage.values()) counts.put(s, 0L);
        if (jobIds.isEmpty()) return new Scan(List.of(), counts, jobs, false);

        List<Tuple> rows = queryRows(jobIds, f);
        boolean truncated = rows.size() > MAX_SCAN;
        if (truncated) rows = rows.subList(0, MAX_SCAN);

        List<Candidate> afterMatch = new ArrayList<>();
        for (Tuple t : rows) {
            JobPost job = jobs.get(t.get("jobPostId", Integer.class));
            TalentProfile scoring = TalentProfile.builder()
                    .subjects(t.get("subjects", String.class))
                    .gradeLevels(t.get("gradeLevels", String.class))
                    .teachLatitude(t.get("teachLatitude", Double.class))
                    .teachLongitude(t.get("teachLongitude", Double.class))
                    .teachRadiusKm(t.get("teachRadiusKm", Integer.class))
                    .teachOnline(Boolean.TRUE.equals(t.get("teachOnline", Boolean.class)))
                    .availability(t.get("availability", String.class))
                    .yearsExp(t.get("yearsExp", Integer.class))
                    .build();
            MatchScore match = TalentMatchScorer.score(job, scoring);
            if (f.minMatch() != null && (match == null || match.score() < f.minMatch())) continue;
            if (f.maxDistanceKm() != null
                    && (match == null || match.distanceKm() == null || match.distanceKm() > f.maxDistanceKm())) continue;
            afterMatch.add(new Candidate(t.get("id", Integer.class), job.getId(), t.get("stage", ApplicationStage.class),
                    t.get("createdAt", LocalDateTime.class), t.get("rating", Integer.class),
                    scoring.getYearsExp(), match));
        }

        afterMatch.forEach(c -> counts.merge(c.stage(), 1L, Long::sum));
        List<Candidate> matched = afterMatch.stream()
                .filter(c -> f.effectiveStages().isEmpty() || f.effectiveStages().contains(c.stage()))
                .sorted(comparator(f.sort()))
                .toList();
        return new Scan(matched, counts, jobs, truncated);
    }

    /** Bước SQL: điều kiện theo cột, không lọc trạng thái (để đếm tab), mới nhất trước, lấy dư 1 dòng để biết bị cắt. */
    private List<Tuple> queryRows(List<Integer> jobIds, ApplicantFilter f) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> q = cb.createTupleQuery();
        Root<JobApplication> a = q.from(JobApplication.class);
        Root<TalentProfile> p = q.from(TalentProfile.class);

        List<Predicate> where = new ArrayList<>();
        where.add(cb.equal(p.get("id"), a.get("talentProfileId")));
        where.add(a.get("jobPostId").in(jobIds));
        if (hasText(f.q())) {
            String term = f.q().trim();
            String like = "%" + term.toLowerCase() + "%";
            List<Predicate> any = new ArrayList<>(List.of(
                    cb.like(cb.lower(p.get("fullName")), like),
                    cb.like(cb.lower(p.get("headline")), like)));
            // Email lưu mã hoá: chỉ so khớp chính xác qua blind index.
            IdentityBlindIndex index = IdentityBlindIndex.instance();
            if (term.contains("@") && index != null) any.add(cb.equal(p.get("emailHash"), index.hash(term)));
            where.add(cb.or(any.toArray(new Predicate[0])));
        }
        if (hasText(f.subject())) {
            where.add(TalentTutoringCodes.containsCode(cb, p.get("subjects"), TalentTutoringCodes.subjects(List.of(f.subject()))));
        }
        if (hasText(f.gradeLevel())) {
            where.add(TalentTutoringCodes.containsCode(cb, p.get("gradeLevels"), TalentTutoringCodes.gradeLevels(List.of(f.gradeLevel()))));
        }
        // 0 = không lọc: không loại hồ sơ chưa khai số năm kinh nghiệm.
        if (f.minYearsExp() != null && f.minYearsExp() > 0) where.add(cb.greaterThanOrEqualTo(p.get("yearsExp"), f.minYearsExp()));
        if (Boolean.TRUE.equals(f.hasCv())) where.add(cb.and(cb.isNotNull(p.get("cvUrl")), cb.notEqual(p.get("cvUrl"), "")));
        if (Boolean.TRUE.equals(f.hasVideo())) where.add(cb.and(cb.isNotNull(p.get("videoUrl")), cb.notEqual(p.get("videoUrl"), "")));
        if (Boolean.TRUE.equals(f.unviewedOnly())) where.add(cb.isNull(a.get("viewedAt")));
        if (f.minRating() != null) where.add(cb.greaterThanOrEqualTo(a.get("rating"), f.minRating()));
        if (Boolean.TRUE.equals(f.teachOnline())) where.add(cb.isTrue(p.get("teachOnline")));
        if (f.appliedFrom() != null) where.add(cb.greaterThanOrEqualTo(a.get("createdAt"), f.appliedFrom().atStartOfDay()));
        if (f.appliedTo() != null) where.add(cb.lessThan(a.get("createdAt"), f.appliedTo().plusDays(1).atStartOfDay()));

        q.multiselect(
                a.get("id").alias("id"), a.get("jobPostId").alias("jobPostId"), a.get("stage").alias("stage"),
                a.get("createdAt").alias("createdAt"), a.get("rating").alias("rating"),
                p.get("yearsExp").alias("yearsExp"), p.get("subjects").alias("subjects"),
                p.get("gradeLevels").alias("gradeLevels"), p.get("teachLatitude").alias("teachLatitude"),
                p.get("teachLongitude").alias("teachLongitude"), p.get("teachRadiusKm").alias("teachRadiusKm"),
                p.get("teachOnline").alias("teachOnline"), p.get("availability").alias("availability"))
                .where(where.toArray(new Predicate[0]))
                .orderBy(cb.desc(a.get("createdAt")), cb.desc(a.get("id")));
        return entityManager.createQuery(q).setMaxResults(MAX_SCAN + 1).getResultList();
    }

    private static Comparator<Candidate> comparator(ApplicantSort sort) {
        Comparator<Candidate> newest = Comparator.comparing(Candidate::appliedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Candidate::applicationId, Comparator.reverseOrder());
        if (sort == null) return newest;
        return switch (sort) {
            case NEWEST -> newest;
            case OLDEST -> newest.reversed();
            case MATCH -> Comparator.comparing((Candidate c) -> c.match() == null ? null : c.match().score(),
                    Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(newest);
            case RATING -> Comparator.comparing(Candidate::rating, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(newest);
            case EXPERIENCE -> Comparator.comparing(Candidate::yearsExp, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(newest);
        };
    }

    /** Nạp đầy đủ các đơn theo đúng thứ tự đã sắp. */
    private List<JobApplication> load(List<Candidate> candidates) {
        if (candidates.isEmpty()) return List.of();
        Map<Integer, JobApplication> byId = jobApplicationRepository
                .findAllById(candidates.stream().map(Candidate::applicationId).toList()).stream()
                .collect(Collectors.toMap(JobApplication::getId, Function.identity()));
        return candidates.stream().map(c -> byId.get(c.applicationId())).filter(java.util.Objects::nonNull).toList();
    }

    private static ApplicantFilter emptyFilter() {
        return new ApplicantFilter(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
