package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Nhắc bảo lưu sắp hết hạn (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): đúng {@value EnrollmentChangeService#FREEZE_REMINDER_DAYS}
 * ngày trước hạn thì báo nhân viên + phụ huynh; sáng hôm sau ngày hết hạn báo nhân viên một lần nữa.
 *
 * <p>Hết hạn mà chưa quay lại thì KHÔNG tự huỷ ghi danh — học viên ở lại danh sách "cần xử lý"
 * ({@code GET /api/partner/enrollments/frozen-attention}) cho nhân viên quyết định. Chạy mỗi ngày một lần, mỗi mốc nhắc
 * khớp đúng một ngày nên không gửi trùng.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FreezeEndReminderJob {

    private final StudentClassRepository studentClassRepository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final PartnerRepository partnerRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    @Scheduled(cron = "${app.enrollment.freeze-reminder-cron:0 0 8 * * *}")
    public void run() {
        int sent = remind(LocalDate.now());
        if (sent > 0) log.info("Freeze reminder: {} notice(s) sent", sent);
    }

    /** @return số học viên đã nhắc */
    public int remind(LocalDate today) {
        LocalDate warnDay = today.plusDays(EnrollmentChangeService.FREEZE_REMINDER_DAYS);
        LocalDate overdueDay = today.minusDays(1);
        int sent = 0;
        for (StudentClass sc : studentClassRepository.findFrozenUntilOnOrBefore(warnDay)) {
            boolean warn = warnDay.equals(sc.getFrozenUntil());
            boolean overdue = overdueDay.equals(sc.getFrozenUntil());
            if (!warn && !overdue) continue;
            try {
                notifyOne(sc, warn);
                sent++;
            } catch (Exception ex) {
                log.warn("Không nhắc được bảo lưu của học viên {} lớp {}: {}", sc.getStudentId(), sc.getClassId(), ex.getMessage());
            }
        }
        return sent;
    }

    private void notifyOne(StudentClass sc, boolean notifyParent) {
        ClassEntity clazz = classRepository.findById(sc.getClassId()).orElse(null);
        Student student = studentRepository.findById(sc.getStudentId()).orElse(null);
        if (clazz == null || student == null) return;
        Integer root = partnerRepository.findById(clazz.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
        if (root == null) return;
        String lang = tenantLanguageService.uiLangFor(root);
        String className = clazz.getClassName() == null ? "" : clazz.getClassName();

        String subject = (student.getFullName() == null ? "" : student.getFullName()) + " → " + className;
        notificationService.notifyStaffRole(root, StaffRole.RECEPTION, StaffNotice.FREEZE_ENDING, subject,
                "/admin/students");

        if (notifyParent && student.getParentId() != null) {
            Parent parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent != null && parent.getUserId() != null) {
                notificationService.notifyParentUser(root, parent.getUserId(),
                        ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.FREEZE_ENDING_TITLE),
                        ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.FREEZE_ENDING_BODY,
                                className, sc.getFrozenUntil()),
                        null);
            }
        }
    }
}
