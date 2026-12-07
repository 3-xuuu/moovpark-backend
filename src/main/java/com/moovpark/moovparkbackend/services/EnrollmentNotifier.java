package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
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
    private final NotificationRepository notificationRepository;
    private final GuardianAccessService guardianAccess;

    public String languageOf(Integer rootTenantId) {
        return tenantLanguageService.uiLangFor(rootTenantId);
    }

    /** @param bodyArgs tham số của nội dung theo thứ tự template, không gồm tiêu đề */
    public void toParentOf(Integer studentId, Integer rootTenantId, ParentNotificationI18n.Key titleKey,
                           ParentNotificationI18n.Key bodyKey, Object... bodyArgs) {
        try {
            Student student = studentRepository.findById(studentId).orElse(null);
            if (student == null) return;
            String tenantLang = languageOf(rootTenantId);
            // A9-02: người giám hộ chính và các người giám hộ phụ được nhận tin (trừ bên bị hạn chế pháp lý).
            for (Integer parentId : guardianAccess.noticeRecipientParentIds(student)) {
                Parent parent = parentRepository.findById(parentId).orElse(null);
                if (parent == null || parent.getUserId() == null) continue;
                // UAT 19.3: mỗi phụ huynh nhận đúng preferred_lang của mình; tenant lang chỉ là fallback.
                String lang = parent.getPreferredLang() != null && !parent.getPreferredLang().isBlank()
                        ? parent.getPreferredLang() : tenantLang;
                notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                        ParentNotificationI18n.t(lang, titleKey), ParentNotificationI18n.t(lang, bodyKey, bodyArgs), null);
            }
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo ghi danh cho phụ huynh của học viên {}: {}", studentId, ex.getMessage());
        }
    }

    /**
     * Báo lễ tân/nhân viên của chi nhánh một việc cần xử lý về học viên (chuông trong trang quản trị, theo ngôn ngữ của
     * trung tâm). {@code bodyArgs} đứng sau tên học viên: {0}=tên bé, rồi các tham số truyền vào.
     */
    public void toStaffAbout(Integer studentId, Integer partnerId, Integer rootTenantId, String type,
                             ParentNotificationI18n.Key titleKey, ParentNotificationI18n.Key bodyKey, Object... bodyArgs) {
        try {
            Student student = studentRepository.findById(studentId).orElse(null);
            String lang = languageOf(rootTenantId);
            Object[] args = new Object[bodyArgs.length + 1];
            args[0] = student == null || student.getFullName() == null ? "#" + studentId : student.getFullName();
            System.arraycopy(bodyArgs, 0, args, 1, bodyArgs.length);
            // Notification.partnerId = root tenant, chi nhánh nằm ở branchId (NotificationScope lọc partnerId == root).
            // Lưu partnerId của chi nhánh thì danh sách quản trị không bao giờ thấy thông báo này.
            Integer root = rootTenantId != null ? rootTenantId : partnerId;
            Integer branch = partnerId != null && !partnerId.equals(root) ? partnerId : null;
            notificationRepository.save(Notification.builder()
                    .partnerId(root)
                    .branchId(branch)
                    .title(ParentNotificationI18n.t(lang, titleKey))
                    .message(ParentNotificationI18n.t(lang, bodyKey, args))
                    .type(type)
                    .createdAt(java.time.LocalDateTime.now())
                    .build());
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo cho nhân viên về học viên {}: {}", studentId, ex.getMessage());
        }
    }
}
