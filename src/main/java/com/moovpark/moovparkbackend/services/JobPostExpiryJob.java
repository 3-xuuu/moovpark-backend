package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.repositories.JobPostRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.talent.TalentUrls;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Vòng đời hạn tin Talent (docs/TALENT_HOT_JOBS_REVIEW.md D3): nhắc nhà tuyển dụng trước {@code reminder-days} ngày, rồi tự đóng
 * tin hết hạn. Tin không có hạn không bị đụng tới (tin mới luôn nhận hạn mặc định lúc đăng, tin cũ đã được migration V215 điền).
 *
 * <p>Mỗi lượt đóng tối đa {@code BATCH} tin để Indexing API (quota 200 request/ngày) không bị nổ khi đóng hàng loạt lần đầu; phần
 * còn lại đóng ở đêm kế. Mỗi tin xử lý trong transaction riêng nên một tin lỗi không kéo cả lô.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobPostExpiryJob {

    private static final int BATCH = 150;
    private static final int STATS_RETENTION_DAYS = 120;

    private final JobPostRepository jobPostRepository;
    private final PartnerRepository partnerRepository;
    private final EmailService emailService;
    private final GoogleIndexingService googleIndexingService;
    private final TransactionTemplate transactionTemplate;
    private final com.moovpark.moovparkbackend.services.talent.TalentJobMetricsService metrics;

    @Value("${app.talent.url:https://talent.moovpark.com}")
    private String talentBaseUrl;

    /** Nhắc trước ngần này ngày; 0 = tắt nhắc. */
    @Value("${app.talent.job-expiry-reminder-days:3}")
    private int reminderDays;

    @Scheduled(cron = "${app.talent.job-expiry-cron:0 30 2 * * *}")
    public void run() {
        int purged = metrics.purgeOlderThan(STATS_RETENTION_DAYS);
        if (purged > 0) log.info("Job post stats: {} old rows purged", purged);
        int reminded = remind();
        int closed = closeExpired();
        if (reminded > 0 || closed > 0) log.info("Job post expiry: {} reminded, {} closed", reminded, closed);
    }

    /** @return số tin vừa nhắc */
    public int remind() {
        if (reminderDays <= 0) return 0;
        LocalDateTime now = LocalDateTime.now();
        List<JobPost> due = jobPostRepository.findByStatusAndExpiresAtBetweenAndExpiryRemindedAtIsNull(
                JobPostStatus.PUBLISHED, now, now.plusDays(reminderDays), PageRequest.of(0, BATCH, Sort.by("expiresAt")));
        int sent = 0;
        for (JobPost post : due) {
            try {
                // Cờ đã nhắc commit TRƯỚC, thư gửi sau commit: lỗi SMTP không rollback cờ nên không lặp thư mỗi đêm.
                Partner poster = transactionTemplate.execute(status -> markReminded(post.getId()));
                if (poster == null) continue;
                emailService.sendEmail(poster.getEmail(), "Your job post is about to expire", body(poster, post));
                sent++;
            } catch (Exception ex) {
                log.warn("Không nhắc được hạn tin {}: {}", post.getId(), ex.getMessage());
            }
        }
        return sent;
    }

    /** @return đơn vị đăng tin cần gửi thư, hoặc null nếu bỏ qua (đã nhắc, đã đóng, không có email). */
    private Partner markReminded(Integer id) {
        JobPost post = jobPostRepository.findById(id).orElse(null);
        if (post == null || post.getStatus() != JobPostStatus.PUBLISHED || post.getExpiryRemindedAt() != null) return null;
        post.setExpiryRemindedAt(LocalDateTime.now());
        jobPostRepository.save(post);
        Partner poster = partnerRepository.findById(post.getPartnerId()).orElse(null);
        return poster == null || poster.getEmail() == null || poster.getEmail().isBlank() ? null : poster;
    }

    /** @return số tin vừa đóng */
    public int closeExpired() {
        List<JobPost> overdue = jobPostRepository.findByStatusAndExpiresAtBefore(
                JobPostStatus.PUBLISHED, LocalDateTime.now(), PageRequest.of(0, BATCH, Sort.by("expiresAt")));
        int closed = 0;
        for (JobPost post : overdue) {
            try {
                Boolean ok = transactionTemplate.execute(status -> closeOne(post.getId()));
                if (Boolean.TRUE.equals(ok)) closed++;
            } catch (Exception ex) {
                log.warn("Không đóng được tin hết hạn {}: {}", post.getId(), ex.getMessage());
            }
        }
        return closed;
    }

    private boolean closeOne(Integer id) {
        JobPost post = jobPostRepository.findById(id).orElse(null);
        if (post == null || post.getStatus() != JobPostStatus.PUBLISHED || !post.isExpiredAt(LocalDateTime.now())) return false;
        post.close();
        jobPostRepository.save(post);
        googleIndexingService.notifyUrlDeleted(TalentUrls.jobUrl(talentBaseUrl, post));
        return true;
    }

    private String body(Partner poster, JobPost post) {
        return "<p>Hello " + escape(poster.getName()) + ",</p>"
                + "<p>Your job post <strong>" + escape(post.getTitle()) + "</strong> expires on "
                + post.getExpiresAt().toLocalDate() + " and will then be closed automatically.</p>"
                + "<p>Open the post in Moov Talent and extend its expiry date to keep receiving applications.</p>"
                + "<p>— MoovPark</p>";
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
}
