package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Báo phụ huynh khi ghi danh của con thay đổi (bảo lưu, chuyển lớp, rút lớp, huỷ lớp — docs/VONG_DOI_HOC_VIEN_PLAN.md luật 10).
 * Gửi theo ngôn ngữ của trung tâm. Thiếu phụ huynh hoặc lỗi gửi thì bỏ qua: thông báo không bao giờ được làm hỏng việc
 * học vụ / tiền đã ghi.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EnrollmentNotifier {

    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    public String languageOf(Integer rootTenantId) {
        return tenantLanguageService.uiLangFor(rootTenantId);
    }

    /** @param bodyArgs tham số của nội dung theo thứ tự template, không gồm tiêu đề */
    public void toParentOf(Integer studentId, Integer rootTenantId, ParentNotificationI18n.Key titleKey,
                           ParentNotificationI18n.Key bodyKey, Object... bodyArgs) {
        try {
            Student student = studentRepository.findById(studentId).orElse(null);
            if (student == null || student.getParentId() == null) return;
            Parent parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;
            String lang = languageOf(rootTenantId);
            notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                    ParentNotificationI18n.t(lang, titleKey), ParentNotificationI18n.t(lang, bodyKey, bodyArgs), null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo ghi danh cho phụ huynh của học viên {}: {}", studentId, ex.getMessage());
        }
    }
}
