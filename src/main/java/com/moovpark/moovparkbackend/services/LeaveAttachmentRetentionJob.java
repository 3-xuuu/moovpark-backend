package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.LeaveRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.LeaveRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Xoá ảnh đính kèm đơn nghỉ (thường là giấy khám bệnh) sau {@code privacy.leaveAttachmentRetentionDays} ngày kể từ
 * buổi học (mặc định 90, A13-04/Q38).
 *
 * <p>WHY: ảnh y tế của trẻ em là dữ liệu nhạy cảm; chỉ cần để giáo viên duyệt đơn, không cần giữ vĩnh viễn.
 * {@code AttachmentRetentionJob} chỉ dọn đính kèm chat nên ảnh đơn nghỉ trước đây nằm lại mãi trên kho file.</p>
 *
 * <p>WHY xoá file, giữ đơn: lịch sử duyệt đơn và lý do nghỉ vẫn cần cho học bạ và chuyên cần; chỉ mất ảnh.
 * Lỗi xoá một file không được làm hỏng cả lô nên mỗi đơn có transaction riêng và lần sau thử lại.
 * Chính sách bằng 0 hoặc âm = giữ vĩnh viễn.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LeaveAttachmentRetentionJob {

    static final int DEFAULT_RETENTION_DAYS = 90;

    private final PartnerRepository partnerRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final AcademicPolicyService academicPolicies;
    private final TenantClock clock;
    private final FileService fileService;

    @Scheduled(cron = "${app.leave.attachment-retention-cron:0 30 4 * * *}")
    public int purgeExpiredAttachments() {
        int purged = 0;
        for (Partner root : partnerRepository.findByParentIdIsNull()) {
            int days = academicPolicies.intValue(root.getId(), null, null,
                    "privacy", "leaveAttachmentRetentionDays", DEFAULT_RETENTION_DAYS);
            if (days <= 0) continue;
            LocalDate cutoff = clock.today(root.getId()).minusDays(days);
            for (LeaveRequest lr : leaveRequestRepository.findExpiredAttachmentsInRootScope(root.getId(), cutoff)) {
                if (purgeOne(lr)) purged++;
            }
        }
        if (purged > 0) {
            log.info("LeaveAttachmentRetentionJob: purged {} expired leave-request attachments", purged);
        }
        return purged;
    }

    @Transactional
    public boolean purgeOne(LeaveRequest lr) {
        try {
            fileService.deleteFile(lr.getAttachmentUrl());
        } catch (Exception e) {
            // Giữ nguyên URL khi chưa chắc đã xoá được file — lần chạy sau thử lại.
            log.warn("LeaveAttachmentRetentionJob: could not delete file of leave request {}: {}", lr.getId(), e.getMessage());
            return false;
        }
        lr.setAttachmentUrl(null);
        leaveRequestRepository.save(lr);
        return true;
    }
}
