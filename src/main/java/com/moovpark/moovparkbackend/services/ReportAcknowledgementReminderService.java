package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AcademicPeriod;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.PeriodReport;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.AcademicPeriodRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Nhắc phụ huynh bấm "Đã xem" học bạ khi trung tâm đặt {@code reportSettings.workflow.parentAcknowledgement = REQUIRED}
 * (docs/HOC_BA_DIEN_TU_PLAN.md §3.7g). Mỗi bản phát hành nhắc đúng một lần, sau {@link #GRACE_DAYS} ngày kể từ lúc phát hành mà
 * chưa có xác nhận; đính chính xong phát hành bản mới thì cần xác nhận lại và được nhắc lại.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReportAcknowledgementReminderService {

    static final int GRACE_DAYS = 3;
    /** Không nhắc học bạ phát hành quá lâu rồi — phụ huynh đã bỏ qua thì nhắc muộn không giúp gì. */
    static final int LOOKBACK_DAYS = 60;

    private final PeriodReportRepository reportRepository;
    private final ClassRepository classRepository;
    private final AcademicPeriodRepository periodRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final ReportInsightsService insightsService;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final EntityManager entityManager;

    /** @return số phụ huynh đã được nhắc */
    @Transactional
    public int remindDue(LocalDateTime now) {
        @SuppressWarnings("unchecked")
        List<Number> ids = entityManager.createNativeQuery("""
                SELECT r.id FROM period_reports r
                WHERE r.deleted_at IS NULL AND r.not_released = FALSE AND r.published_revision_no IS NOT NULL
                  AND r.released_at <= :cutoff AND r.released_at > :lookback
                  AND COALESCE(r.ack_reminded_revision, 0) <> r.published_revision_no
                  AND NOT EXISTS (SELECT 1 FROM report_acknowledgements a
                                  WHERE a.report_id = r.id AND a.revision_no = r.published_revision_no)
                """)
                .setParameter("cutoff", java.sql.Timestamp.valueOf(now.minusDays(GRACE_DAYS)))
                .setParameter("lookback", java.sql.Timestamp.valueOf(now.minusDays(LOOKBACK_DAYS)))
                .getResultList();
        int reminded = 0;
        for (Number id : ids) {
            PeriodReport report = reportRepository.findById(id.intValue()).orElse(null);
            if (report == null) continue;
            ClassEntity clazz = classRepository.findById(report.getClassId()).orElse(null);
            if (clazz == null || !"REQUIRED".equals(insightsService.acknowledgementModeOf(clazz, report.getRootTenantId()))) continue;
            if (remind(report)) reminded++;
            // Đánh dấu cả khi không gửi được (phụ huynh chưa có app): lớp REQUIRED mà không nhắc được thì job không nên lặp mỗi ngày.
            report.setAckRemindedRevision(report.getPublishedRevisionNo());
            reportRepository.save(report);
        }
        return reminded;
    }

    private boolean remind(PeriodReport report) {
        try {
            Student student = studentRepository.findById(report.getStudentId()).orElse(null);
            if (student == null || student.getParentId() == null) return false;
            var parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return false;
            AcademicPeriod period = periodRepository.findById(report.getPeriodId()).orElse(null);
            String lang = tenantLanguageService.uiLangFor(report.getRootTenantId());
            notificationService.notifyParentUser(report.getRootTenantId(), parent.getUserId(),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.REPORT_ACK_TITLE),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.REPORT_ACK_BODY,
                            student.getFullName() == null ? "" : student.getFullName(), periodName(period, lang)),
                    null);
            return true;
        } catch (Exception ex) {
            log.warn("Report acknowledgement reminder failed (report {}): {}", report.getId(), ex.getMessage());
            return false;
        }
    }

    private static String periodName(AcademicPeriod period, String lang) {
        if (period == null) return "";
        Map<String, String> names = period.getNameI18n();
        if (names == null || names.isEmpty()) return "";
        String name = names.get(lang);
        return name != null ? name : names.getOrDefault("en", names.values().iterator().next());
    }
}
