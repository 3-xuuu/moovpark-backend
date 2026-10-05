package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
@Slf4j
public class TeacherMissingDataReminderJob {

    private final TeacherRepository teacherRepository;
    private final TeacherCoachingService teacherCoachingService;
    private final NotificationService notificationService;
    private final PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    @Scheduled(cron = "${app.teacher.missing-data-cron:0 0 17 * * FRI}", zone = "${app.teacher.missing-data-zone:Asia/Ho_Chi_Minh}")
    public void remindWeekly() {
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        teacherRepository.findAll().stream()
                .filter(teacher -> teacher.isActive() && teacher.getRootTenantId() != null && teacher.getUserId() != null)
                .forEach(teacher -> new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                        remindOne(teacher.getId(), teacher.getRootTenantId(), teacher.getUserId(), weekStart)));
    }

    void remindOne(Integer teacherId, Integer rootId, Integer userId, LocalDate weekStart) {
        try {
            var summary = teacherCoachingService.missingData(rootId, teacherId, weekStart);
            if (summary.totalMissingStudents() == 0) return;
            int inserted = entityManager.createNativeQuery("""
                    INSERT INTO teacher_missing_data_reminders(root_tenant_id, teacher_id, week_start, missing_count)
                    VALUES (:rootId, :teacherId, :weekStart, :missingCount)
                    ON CONFLICT (root_tenant_id, teacher_id, week_start) DO NOTHING
                    """)
                    .setParameter("rootId", rootId)
                    .setParameter("teacherId", teacherId)
                    .setParameter("weekStart", weekStart)
                    .setParameter("missingCount", summary.totalMissingStudents())
                    .executeUpdate();
            if (inserted == 0) return;
            String detail = summary.classes().stream()
                    .limit(3)
                    .map(item -> item.className() + ": " + item.missingNoteCount())
                    .reduce((left, right) -> left + "; " + right).orElse("");
            notificationService.notifyTeacherUser(rootId, userId,
                    "Missing session notes",
                    summary.totalMissingStudents() + " students need notes this month. " + detail,
                    "/coaching");
        } catch (Exception ex) {
            log.error("Missing-data reminder failed (teacherId={}): {}", teacherId, ex.getMessage());
        }
    }
}
