package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.PlacementTest;
import com.moovpark.moovparkbackend.models.TrialBooking;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.PlacementTestRepository;
import com.moovpark.moovparkbackend.repositories.TrialBookingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Nhắc lead trước giờ kiểm tra đầu vào / học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.7): giảm vắng mặt, chỉ số làm tốn công
 * nhất của tuyển sinh. Mỗi lịch nhắc đúng một lần ({@code reminder_sent_at}) khi còn không quá {@code lead-hours} giờ tới giờ
 * bắt đầu (tính theo giờ của trung tâm). Lead không có email thì chỉ đánh dấu đã xử lý, không quét lại mãi.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdmissionReminderJob {

    private final TrialBookingRepository trialRepository;
    private final PlacementTestRepository testRepository;
    private final ClassScheduleRepository scheduleRepository;
    private final ClassRepository classRepository;
    private final LeadRepository leadRepository;
    private final AdmissionNotifier notifier;
    private final TenantClock clock;
    private final TransactionTemplate transactions;

    /** Nhắc khi còn ≤ ngần này giờ tới giờ bắt đầu; 0 = tắt. */
    @Value("${app.admission.reminder-hours:24}")
    private int reminderHours;

    @Scheduled(cron = "${app.admission.reminder-cron:0 0 * * * *}")
    public void run() {
        int sent = remind();
        if (sent > 0) log.info("Admission reminders: {} email(s) sent", sent);
    }

    /** @return số email đã gửi */
    public int remind() {
        if (reminderHours <= 0) return 0;
        int sent = 0;
        LocalDate today = LocalDate.now();
        // Quét dư một ngày mỗi phía: ngày của máy chủ (UTC) có thể lệch ngày của trung tâm; mốc chính xác lọc theo giờ trung tâm.
        for (TrialBooking b : trialRepository.findRemindable(today.minusDays(1), today.plusDays(2))) {
            try {
                Boolean mailed = transactions.execute(status -> remindTrial(b.getId()));
                if (Boolean.TRUE.equals(mailed)) sent++;
            } catch (Exception ex) {
                log.warn("Không nhắc được lượt học thử {}: {}", b.getId(), ex.getMessage());
            }
        }
        LocalDateTime now = LocalDateTime.now();
        for (PlacementTest t : testRepository.findRemindable(now, now.plusHours(reminderHours))) {
            try {
                Boolean mailed = transactions.execute(status -> remindTest(t.getId()));
                if (Boolean.TRUE.equals(mailed)) sent++;
            } catch (Exception ex) {
                log.warn("Không nhắc được lịch kiểm tra đầu vào {}: {}", t.getId(), ex.getMessage());
            }
        }
        return sent;
    }

    private boolean remindTrial(Integer bookingId) {
        TrialBooking b = trialRepository.findByIdForUpdate(bookingId).orElse(null);
        if (b == null || b.getReminderSentAt() != null || b.getStatus() != com.moovpark.moovparkbackend.models.enums.TrialBookingStatus.BOOKED) {
            return false;
        }
        ClassSchedule schedule = scheduleRepository.findById(b.getClassScheduleId()).orElse(null);
        ClassEntity clazz = classRepository.findById(b.getClassId()).orElse(null);
        if (schedule == null || clazz == null) return false;
        LocalDateTime start = LocalDateTime.of(schedule.getDate(), schedule.getStartTime() == null ? LocalTime.MIDNIGHT : schedule.getStartTime());
        LocalDateTime now = clock.now(clazz.getPartnerId());
        if (!start.isAfter(now) || start.isAfter(now.plusHours(reminderHours))) return false;
        Lead lead = leadRepository.findById(b.getLeadId()).orElse(null);
        boolean mailed = notifier.trialReminder(lead, clazz, schedule);
        b.setReminderSentAt(LocalDateTime.now());
        trialRepository.save(b);
        return mailed;
    }

    private boolean remindTest(Integer testId) {
        PlacementTest t = testRepository.findById(testId).orElse(null);
        if (t == null || t.getReminderSentAt() != null || t.getStatus() != com.moovpark.moovparkbackend.models.enums.PlacementTestStatus.SCHEDULED) {
            return false;
        }
        // scheduledAt lưu giờ máy chủ; so với "bây giờ" cùng hệ để không lệch múi giờ.
        LocalDateTime now = LocalDateTime.now();
        if (!t.getScheduledAt().isAfter(now) || t.getScheduledAt().isAfter(now.plusHours(reminderHours))) return false;
        Lead lead = leadRepository.findById(t.getLeadId()).orElse(null);
        boolean mailed = notifier.testReminder(lead, t);
        t.setReminderSentAt(LocalDateTime.now());
        testRepository.save(t);
        return mailed;
    }
}
