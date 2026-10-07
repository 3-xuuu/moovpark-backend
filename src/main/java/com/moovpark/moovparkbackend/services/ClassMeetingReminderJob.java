package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassMeeting;
import com.moovpark.moovparkbackend.repositories.ClassMeetingRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ClassMeetingReminderJob — nhắc "sắp tới giờ họp" 30 phút trước {@code meeting_at}.
 *
 * <p><b>Timezone (GOTCHA):</b> server chạy UTC, nhưng {@code meeting_at} là giờ
 * ĐỒNG HỒ mà GV nhập (naive local, theo country center). Nên không so trực tiếp
 * với {@code now()} UTC — phải quy về giờ local của center qua
 * {@link TimeZoneResolver}. Query lấy candidate rộng (cửa sổ ±phủ hết offset
 * +7..+8) rồi lọc chính xác từng meeting theo tz của partner.</p>
 *
 * <p>Chống bắn trùng: set {@code reminder_sent_at} sau khi xử lý (kể cả meeting
 * đã qua giờ mà chưa kịp nhắc → mark để không quét lại mãi).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ClassMeetingReminderJob {

    private static final int REMIND_BEFORE_MINUTES = 30;

    private final ClassMeetingRepository meetingRepository;
    private final NotificationService notificationService;
    private final TeacherRepository teacherRepository;
    private final PartnerRepository partnerRepository;

    /** Quét mỗi phút. Cron override qua app.meeting.reminder-cron nếu cần. */
    @Scheduled(cron = "${app.meeting.reminder-cron:0 * * * * *}")
    public void scanAndRemind() {
        LocalDateTime nowUtc = LocalDateTime.now();
        // Cửa sổ candidate rộng: đủ phủ mọi tz (+7..+8) quanh "giờ họp local".
        // meeting_at (wall local) ≈ nowUtc + offset (7-8h) khi tới gần giờ.
        List<ClassMeeting> candidates = meetingRepository
                .findByReminderSentAtIsNullAndMeetingAtBetween(nowUtc.minusHours(3), nowUtc.plusDays(2));
        if (candidates.isEmpty()) return;

        // Job chạy mỗi phút, không có transaction (không có cache cấp 1): nhớ zone theo partner
        // trong lượt quét (trước: 1–2 câu partner cho MỖI buổi họp trong cửa sổ 2 ngày).
        Map<Integer, ZoneId> zoneByPartner = new HashMap<>();
        for (ClassMeeting m : candidates) {
            try {
                ZoneId zone = m.getPartnerId() == null ? resolveZone(null)
                        : zoneByPartner.computeIfAbsent(m.getPartnerId(), this::resolveZone);
                LocalDateTime nowLocal = LocalDateTime.now(zone);

                // Còn > 30' → chưa tới lúc nhắc, để candidate lại vòng sau.
                if (m.getMeetingAt().isAfter(nowLocal.plusMinutes(REMIND_BEFORE_MINUTES))) {
                    continue;
                }

                // Trong cửa sổ (now, now+30'] → nhắc. Đã qua giờ → bỏ nhắc (chỉ mark).
                if (m.getMeetingAt().isAfter(nowLocal)) {
                    String host = m.getTeacherId() == null ? null
                            : teacherRepository.findById(m.getTeacherId()).map(t -> t.getFullName()).orElse(null);
                    notificationService.sendMeetingNotification(
                            m.getClassId(), m.getPartnerId(), m.getTitle(), m.getMeetingAt(), host, true);
                }

                m.setReminderSentAt(LocalDateTime.now());
                meetingRepository.save(m);
            } catch (Exception ex) {
                log.error("Meeting reminder failed (meetingId={}): {}", m.getId(), ex.getMessage());
            }
        }
    }

    /** Zone theo country của partner lớp; fallback leo lên root; default Singapore. */
    private ZoneId resolveZone(Integer partnerId) {
        if (partnerId == null) return TimeZoneResolver.DEFAULT_ZONE;
        return partnerRepository.findById(partnerId)
                .map(p -> {
                    String country = p.getCountry();
                    if ((country == null || country.isBlank()) && p.resolveTenantRootId() != null) {
                        country = partnerRepository.findById(p.resolveTenantRootId())
                                .map(r -> r.getCountry()).orElse(null);
                    }
                    return TimeZoneResolver.fromCountry(country);
                })
                .orElse(TimeZoneResolver.DEFAULT_ZONE);
    }
}
