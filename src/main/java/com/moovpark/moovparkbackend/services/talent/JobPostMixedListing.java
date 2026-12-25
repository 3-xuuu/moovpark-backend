package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.JobPost;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Danh sách /jobs trộn tin đẩy như quảng cáo (docs/TALENT_HOT_JOBS_REVIEW.md P1-4): mỗi trang tối đa K tin đẩy (30% số dòng), các tin đẩy
 * xoay theo hạt giống 10 phút ({@link TalentRotation}), phần còn lại là tin tự nhiên (mới đăng hoặc mới làm mới trước; Gấp chỉ là nhãn). Có 1000 tin đẩy thì
 * tin tự nhiên vẫn nằm ở trang 1 thay vì bị đẩy xuống hàng chục trang.
 *
 * <p>Phân trang nhất quán trong một khung 10 phút: trang p lấy tin đẩy [p·K, (p+1)·K) của thứ tự xoay và tin tự nhiên bắt đầu từ
 * {@code p·n − min(B, p·K)}. Hết tin đẩy thì các trang sau toàn tin tự nhiên. Người dùng lật trang đúng lúc sang khung 10 phút mới
 * có thể thấy tin đẩy lặp hoặc sót (tin tự nhiên không bị ảnh hưởng vì offset không phụ thuộc hạt giống): chấp nhận như mọi
 * danh sách xoay vòng.</p>
 */
@Component
@RequiredArgsConstructor
public class JobPostMixedListing {

    /** Tối đa tin đẩy xét mỗi lần xoay. */
    static final int POOL_LIMIT = 2000;

    private final EntityManager em;
    private final Clock clock = Clock.systemDefaultZone();

    /** Số tin đẩy tối đa mỗi trang cho cỡ trang {@code n}; 0 = không trộn (trang quá nhỏ). */
    public static int boostedPerPage(int n) {
        return n < 3 ? 0 : Math.max(1, n * 3 / 10);
    }

    public Page<JobPost> page(Specification<JobPost> base, Pageable pageable) {
        int n = pageable.getPageSize();
        int p = pageable.getPageNumber();
        int k = boostedPerPage(n);
        LocalDateTime now = LocalDateTime.now(clock);

        List<int[]> boosted = boostedPool(base.and(boostedSpec(now)));
        int b = boosted.size();
        List<int[]> rotated = TalentRotation.pick(boosted, r -> r[0], r -> r[1], TalentRotation.seed(clock), b, b);

        // long để page cực lớn không tràn số; vượt kho thì trang rỗng.
        int from = (int) Math.min((long) p * k, b);
        int to = Math.min(from + k, b);
        List<Integer> boostedIds = rotated.subList(from, to).stream().map(r -> r[0]).toList();
        long organicOffsetLong = Math.max(0, (long) p * n - Math.min(b, (long) p * k));
        int organicOffset = (int) Math.min(organicOffsetLong, Integer.MAX_VALUE);
        int organicLimit = n - boostedIds.size();

        Specification<JobPost> organic = base.and(notBoostedSpec(now));
        List<JobPost> organicRows = organicLimit <= 0 ? List.of() : fetch(organic, organicOffset, organicLimit);
        long organicTotal = count(organic);

        Map<Integer, JobPost> byId = new HashMap<>();
        if (!boostedIds.isEmpty()) {
            em.createQuery("select j from JobPost j where j.id in :ids", JobPost.class)
                    .setParameter("ids", boostedIds).getResultList().forEach(j -> byId.put(j.getId(), j));
        }
        List<JobPost> boostedRows = boostedIds.stream().map(byId::get).filter(j -> j != null).toList();
        return new PageImpl<>(interleave(boostedRows, organicRows, n), PageRequest.of(p, n), reportedTotal(b, organicTotal, n, k));
    }

    /**
     * Tổng báo cho client. Tin đẩy chỉ ra K tin mỗi trang nên khi tin đẩy nhiều hơn tin tự nhiên, số trang thật lớn hơn
     * {@code ceil((B+O)/n)}: nâng tổng lên đủ để {@code totalPages} đúng và client không dừng sớm.
     */
    static long reportedTotal(long boosted, long organic, int n, int k) {
        long pages = k == 0 ? 0 : (boosted + k - 1) / k;
        for (long p = 0; ; p++) {
            if (p * n - Math.min(boosted, p * k) >= organic) { pages = Math.max(pages, p); break; }
        }
        return Math.max(boosted + organic, Math.max(0, pages - 1) * n + 1);
    }

    /** Khoảng [from, to) của tin đẩy và tin tự nhiên nằm trong một trang. */
    record Slice(int boostedFrom, int boostedTo, long organicFrom, long organicTo) {}

    /**
     * Chia trang {@code p} (từ 0) khi có {@code boosted} tin đẩy và {@code organic} tin tự nhiên: mỗi trang tối đa K tin đẩy, hết tin
     * tự nhiên thì tin đẩy lấp chỗ trống. Mọi trang trước trang cuối đều đủ {@code n} dòng, nên tổng báo cho client là số tin thật.
     */
    static Slice slice(int boosted, long organic, int p, int n) {
        long o0 = organicBefore(boosted, organic, p, n), o1 = organicBefore(boosted, organic, p + 1L, n);
        return new Slice((int) Math.min(boosted, (long) p * n - o0), (int) Math.min(boosted, (p + 1L) * n - o1), o0, o1);
    }

    /** Số tin tự nhiên đã hiện ở {@code pages} trang đầu. */
    private static long organicBefore(int boosted, long organic, long pages, int n) {
        return Math.min(organic, pages * n - Math.min(boosted, pages * boostedPerPage(n)));
    }

    /** Tin đẩy đặt đều trong trang (vị trí 0, n/K, 2n/K...), tin tự nhiên lấp chỗ còn lại theo thứ tự. */
    static <T> List<T> interleave(List<T> boosted, List<T> organic, int pageSize) {
        List<T> out = new ArrayList<>(boosted.size() + organic.size());
        int total = boosted.size() + organic.size();
        int step = boosted.isEmpty() ? 1 : Math.max(1, pageSize / boostedPerPage(pageSize));
        int bi = 0, oi = 0;
        for (int pos = 0; pos < total; pos++) {
            boolean boostSlot = bi < boosted.size() && (pos % step == 0 || oi >= organic.size());
            out.add(boostSlot ? boosted.get(bi++) : organic.get(oi++));
        }
        return out;
    }

    private List<int[]> boostedPool(Specification<JobPost> spec) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        var cq = cb.createTupleQuery();
        Root<JobPost> root = cq.from(JobPost.class);
        cq.multiselect(root.get("id").alias("id"), root.get("partnerId").alias("partnerId"))
                .where(spec.toPredicate(root, cq, cb))
                .orderBy(cb.desc(root.get("publishedAt")), cb.desc(root.get("id")));
        List<int[]> out = new ArrayList<>();
        // Trần kho xoay như khối trang chủ: vượt thì chỉ xoay các tin đẩy đăng mới nhất.
        for (Tuple t : em.createQuery(cq).setMaxResults(POOL_LIMIT).getResultList()) out.add(new int[]{t.get("id", Integer.class), t.get("partnerId", Integer.class)});
        return out;
    }

    private List<JobPost> fetch(Specification<JobPost> spec, int offset, int limit) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        var cq = cb.createQuery(JobPost.class);
        Root<JobPost> root = cq.from(JobPost.class);
        cq.select(root).where(spec.toPredicate(root, cq, cb))
                .orderBy(newestFirst(cb, root), cb.desc(root.get("id")));
        return em.createQuery(cq).setFirstResult(offset).setMaxResults(limit).getResultList();
    }

    private long count(Specification<JobPost> spec) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        var cq = cb.createQuery(Long.class);
        Root<JobPost> root = cq.from(JobPost.class);
        cq.select(cb.count(root)).where(spec.toPredicate(root, cq, cb));
        return em.createQuery(cq).getSingleResult();
    }

    /** Mới nhất trước theo mốc làm mới (bumped_at), rơi về ngày đăng cho tin chưa có mốc. */
    public static jakarta.persistence.criteria.Order newestFirst(CriteriaBuilder cb, Root<JobPost> root) {
        return cb.desc(cb.coalesce(root.<LocalDateTime>get("bumpedAt"), root.<LocalDateTime>get("publishedAt")));
    }

    /** Đang đẩy và chưa hết hạn: khớp {@code boostRank} của JobPostServiceImpl. */
    static Specification<JobPost> boostedSpec(LocalDateTime now) {
        return (root, query, cb) -> boostedPredicate(root, cb, now);
    }

    static Specification<JobPost> notBoostedSpec(LocalDateTime now) {
        return (root, query, cb) -> cb.not(boostedPredicate(root, cb, now));
    }

    private static Predicate boostedPredicate(Root<JobPost> root, CriteriaBuilder cb, LocalDateTime now) {
        return cb.and(cb.isNotNull(root.get("featuredUntil")), cb.greaterThan(root.<LocalDateTime>get("featuredUntil"), now),
                cb.or(cb.isNull(root.get("expiresAt")), cb.greaterThan(root.<LocalDateTime>get("expiresAt"), now)));
    }
}
