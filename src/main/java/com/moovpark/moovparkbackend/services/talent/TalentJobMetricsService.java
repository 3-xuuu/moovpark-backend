package com.moovpark.moovparkbackend.services.talent;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Đếm lượt hiển thị và lượt bấm của tin (docs/TALENT_HOT_JOBS_REVIEW.md P1-6): cơ sở để nhà tuyển dụng thấy Đẩy top / Lên trang chủ
 * mang lại gì. Beacon ẩn danh từ trình duyệt, cộng dồn theo ngày; chỉ tin đang PUBLISHED mới được ghi. Giới hạn theo IP để beacon
 * giả không thổi phồng số liệu quá dễ (số liệu chỉ để tham khảo, không dùng để tính tiền).
 */
@Service
@RequiredArgsConstructor
public class TalentJobMetricsService {

    public static final int MAX_EVENTS_PER_REQUEST = 50;
    /** Tối đa số sự kiện (không phải request) mỗi IP mỗi phút: một người xem thật cuộn trang chỉ sinh vài chục sự kiện. */
    private static final int MAX_EVENTS_PER_IP_PER_MINUTE = 300;
    private static final int MAX_SLUG_LENGTH = 240;

    public enum EventType { IMPRESSION, CLICK }

    public record Event(String slug, EventType type) {
        /** null nếu loại sự kiện không hiểu hoặc slug rỗng / quá dài. */
        public static Event parse(com.moovpark.moovparkbackend.controllers.PublicJobController.MetricEvent raw) {
            if (raw.slug() == null || raw.slug().isBlank() || raw.slug().length() > MAX_SLUG_LENGTH || raw.type() == null) return null;
            try {
                return new Event(raw.slug(), EventType.valueOf(raw.type().trim().toUpperCase()));
            } catch (IllegalArgumentException unknownType) {
                return null;
            }
        }
    }

    public record PostMetrics(Integer jobPostId, long impressions, long clicks) {}

    private final JobPostRepository posts;
    private final EntityManager em;

    private final Cache<String, AtomicInteger> perIp = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1)).maximumSize(50_000).build();

    /** @return false nếu IP vượt hạn mức sự kiện (bỏ qua batch, không lỗi để client không thử lại dồn dập). */
    public boolean allow(String ip, int events) {
        return perIp.get(ip == null ? "?" : ip, k -> new AtomicInteger()).addAndGet(events) <= MAX_EVENTS_PER_IP_PER_MINUTE;
    }

    /** Xoá số liệu cũ hơn ngần này ngày (đọc tối đa 90 ngày, giữ dư để so sánh kỳ trước). */
    @Transactional
    public int purgeOlderThan(int days) {
        return em.createNativeQuery("delete from job_post_daily_stats where day < :d")
                .setParameter("d", LocalDate.now().minusDays(days)).executeUpdate();
    }

    @Transactional
    public int record(List<Event> events) {
        if (events == null || events.isEmpty()) return 0;
        // Một (tin, loại) chỉ tính một lần trong mỗi batch: client thật đã khử trùng, lặp lại là beacon giả.
        List<Event> batch = events.stream().filter(e -> e != null && e.slug() != null && e.type() != null)
                .distinct().limit(MAX_EVENTS_PER_REQUEST).toList();
        Map<String, JobPost> bySlug = new HashMap<>();
        posts.findBySlugInAndStatus(batch.stream().map(Event::slug).distinct().toList(), JobPostStatus.PUBLISHED)
                .forEach(p -> bySlug.put(p.getSlug(), p));
        // Cộng dồn trong batch trước khi ghi: một lần UPSERT cho mỗi (tin, loại).
        // TreeMap: mọi transaction khoá dòng theo cùng thứ tự id, hai batch chồng nhau không deadlock.
        Map<Integer, int[]> sums = new java.util.TreeMap<>();
        for (Event e : batch) {
            JobPost p = bySlug.get(e.slug());
            if (p == null) continue;
            sums.computeIfAbsent(p.getId(), k -> new int[2])[e.type() == EventType.IMPRESSION ? 0 : 1]++;
        }
        LocalDate today = LocalDate.now();
        sums.forEach((id, s) -> em.createNativeQuery("""
                insert into job_post_daily_stats (job_post_id, day, impressions, clicks) values (:id, :day, :imp, :clk)
                on conflict (job_post_id, day) do update
                set impressions = job_post_daily_stats.impressions + excluded.impressions,
                    clicks = job_post_daily_stats.clicks + excluded.clicks
                """).setParameter("id", id).setParameter("day", today).setParameter("imp", s[0]).setParameter("clk", s[1]).executeUpdate());
        return sums.size();
    }

    /** Số liệu {@code days} ngày gần nhất cho các tin của đơn vị (và chi nhánh). */
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<PostMetrics> forPartner(Integer partnerId, int days) {
        LocalDate from = LocalDate.now().minusDays(Math.max(1, Math.min(days, 90)) - 1L);
        List<Object[]> rows = em.createNativeQuery("""
                select s.job_post_id, sum(s.impressions), sum(s.clicks)
                from job_post_daily_stats s join job_posts j on j.id = s.job_post_id
                where s.day >= :from
                  and (j.partner_id = :p or j.partner_id in (select id from partners where parent_id = :p))
                group by s.job_post_id
                """).setParameter("from", from).setParameter("p", partnerId).getResultList();
        return rows.stream().map(r -> new PostMetrics(((Number) r[0]).intValue(), ((Number) r[1]).longValue(), ((Number) r[2]).longValue())).toList();
    }
}
