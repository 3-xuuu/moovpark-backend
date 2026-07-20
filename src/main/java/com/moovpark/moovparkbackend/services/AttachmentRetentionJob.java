package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AttachmentRetentionJob — xoá đính kèm chat CŨ HƠN {@code plan_limits.attachment_retention_days}
 * của gói tenant đang dùng (Trial 90 ngày, Professional 1 năm, Hyper License giữ vĩnh viễn).
 *
 * WHY xoá FILE, giữ TIN NHẮN: đính kèm là phần tốn dung lượng, không phải nội dung
 * hội thoại. Nulling attachment_url/type/name/size_bytes sau khi xoá object GCS —
 * lịch sử chat vẫn nguyên vẹn (text), chỉ mất ảnh/tệp cũ.
 *
 * WHY chạy theo TỪNG root tenant (không phải 1 DELETE toàn cục theo mốc cố định):
 * retention khác nhau theo gói — mốc cutoff phải tính riêng cho mỗi tenant dựa vào
 * plan hiện tại của họ (đổi gói thì retention đổi theo, không cần migrate dữ liệu).
 *
 * WHY chạy 04:00 hàng ngày (lệch giờ PaymentIpnLogCleanupJob 03:00):
 * tránh 2 job I/O nặng cùng lúc lúc thấp điểm.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AttachmentRetentionJob {

    private final PartnerRepository partnerRepository;
    private final MessageRepository messageRepository;
    private final PlanQuotaValidator planQuotaValidator;
    private final FileService fileService;

    @Scheduled(cron = "${app.chat.attachment-retention-cron:0 0 4 * * *}")
    public void purgeExpiredAttachments() {
        List<Partner> roots = partnerRepository.findByParentIdIsNull();
        int totalDeleted = 0;
        for (Partner root : roots) {
            Integer retentionDays = planQuotaValidator.resolveAttachmentRetentionDays(root);
            if (retentionDays == null) continue; // gói giữ vĩnh viễn, hoặc thiếu config (fail-open)

            LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
            List<Message> expired = messageRepository.findExpiredAttachmentsInRootScope(root.getId(), cutoff);
            for (Message m : expired) {
                purgeOne(m);
            }
            totalDeleted += expired.size();
        }
        if (totalDeleted > 0) {
            log.info("AttachmentRetentionJob: purged {} expired chat attachments across {} root tenants",
                    totalDeleted, roots.size());
        }
    }

    /**
     * Xoá 1 đính kèm — TÁCH TRANSACTION riêng mỗi tin (không bọc cả vòng lặp trong
     * 1 @Transactional lớn): lỗi xoá 1 object GCS (network, quyền, ...) không được
     * làm rollback những tin ĐÃ xoá thành công trước đó trong cùng batch.
     */
    @Transactional
    public void purgeOne(Message m) {
        try {
            fileService.deleteFile(m.getAttachmentUrl());
        } catch (Exception e) {
            log.warn("AttachmentRetentionJob: could not delete GCS object for message {}: {}", m.getId(), e.getMessage());
            return; // giữ nguyên row — thử lại ở lần chạy sau, KHÔNG null attachment_url khi chưa chắc đã xoá.
        }
        m.setAttachmentUrl(null);
        m.setAttachmentType(null);
        m.setAttachmentName(null);
        m.setAttachmentSizeBytes(null);
        messageRepository.save(m);
    }
}
