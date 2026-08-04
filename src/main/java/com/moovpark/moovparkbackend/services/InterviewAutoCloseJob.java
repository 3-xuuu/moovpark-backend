package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.repositories.JobInterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * InterviewAutoCloseJob — đóng phòng phỏng vấn quá giờ mà admin quên bấm
 * "Completed" tay.
 *
 * <p><b>Vấn đề:</b> {@code JobInterview.status} chỉ đổi qua API thủ công
 * ({@code PATCH .../interviews/{id}/status}). Không ai bấm → phòng SCHEDULED
 * (chưa từng mở) hoặc LIVE (đã mở, phỏng vấn xong) nằm mãi ở trạng thái đó,
 * khiến trang /me/interviews của ứng viên hiển thị "Room is open · Join room"
 * cho một buổi phỏng vấn đã qua từ lâu.</p>
 *
 * <p><b>Điều kiện đóng:</b> {@code scheduledAt + durationMinutes + 60 phút ân
 * hạn < now()}. Ân hạn 60' vì phỏng vấn hay kéo dài quá dự kiến — không đóng
 * ngay lúc lý thuyết hết giờ, tránh cắt ngang buổi đang diễn ra.</p>
 *
 * <p>scheduledAt là LocalDateTime UTC trần (xem comment FE
 * TalentInterviewsClient.parseServerTime) — so trực tiếp với
 * {@code LocalDateTime.now()} (server chạy UTC) là đúng, không cần quy đổi
 * timezone như ClassMeetingReminderJob (giờ đó là wall-local theo center).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InterviewAutoCloseJob {

    private static final int GRACE_MINUTES = 60;
    private static final List<InterviewStatus> OPEN_STATUSES =
            List.of(InterviewStatus.SCHEDULED, InterviewStatus.LIVE);

    private final JobInterviewRepository interviewRepository;

    /** Quét mỗi 15 phút. Cron override qua app.interview.autoclose-cron nếu cần. */
    @Scheduled(cron = "${app.interview.autoclose-cron:0 */15 * * * *}")
    @Transactional
    public void autoCloseExpired() {
        LocalDateTime now = LocalDateTime.now();
        // Candidate rộng: mọi phòng chưa terminal có scheduledAt trong quá khứ.
        // Lọc chính xác theo duration+grace bên dưới (không đẩy vào query được
        // vì duration khác nhau mỗi dòng).
        List<JobInterview> candidates = interviewRepository.findByStatusInAndScheduledAtBefore(OPEN_STATUSES, now);
        if (candidates.isEmpty()) return;

        int closed = 0;
        for (JobInterview interview : candidates) {
            LocalDateTime cutoff = interview.getScheduledAt()
                    .plusMinutes(interview.getDurationMinutes() == null ? 30 : interview.getDurationMinutes())
                    .plusMinutes(GRACE_MINUTES);
            if (cutoff.isBefore(now)) {
                interview.setStatus(InterviewStatus.COMPLETED);
                interviewRepository.save(interview);
                closed++;
            }
        }
        if (closed > 0) {
            log.info("InterviewAutoCloseJob: closed {} expired interview(s)", closed);
        }
    }
}
