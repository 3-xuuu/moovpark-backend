package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Nhắc phụ huynh nạp thêm khi lớp LIÊN TỤC (ROLLING) còn ít buổi (docs/VONG_DOI_HOC_VIEN_PLAN.md L2/L5, §4.6). Lớp theo khoá
 * không nhắc ở đây: hết buổi là hết khoá, việc của luồng tái tục.
 *
 * <p>Mỗi thẻ chỉ nhắc một lần mỗi đợt cạn: gửi xong đánh dấu {@code low_balance_notified_at}; khi số buổi lại vượt ngưỡng
 * (đã nạp) dấu bị xoá để lần cạn sau nhắc lại. Không tự nạp hay tự trừ tiền (chưa hỗ trợ — Q15).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LowBalanceReminderJob {

    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final EnrollmentNotifier notifier;

    /** Còn ≤ ngần này buổi thì nhắc; 0 = tắt. */
    @Value("${app.attendance.low-balance-threshold:2}")
    private int threshold;

    @Scheduled(cron = "${app.attendance.low-balance-cron:0 0 9 * * *}")
    public void run() {
        int sent = remind();
        if (sent > 0) log.info("Low balance reminder: {} parent(s) notified", sent);
    }

    /** @return số thẻ vừa nhắc */
    public int remind() {
        if (threshold <= 0) return 0;
        for (MoovPassKey key : keyRepository.findNotifiedAboveThreshold(threshold)) {
            key.setLowBalanceNotifiedAt(null);
            keyRepository.save(key);
        }
        int sent = 0;
        for (MoovPassKey key : keyRepository.findLowBalanceRollingKeys(threshold)) {
            try {
                Integer root = partnerRepository.findById(key.getPartnerId()).map(Partner::resolveTenantRootId).orElse(null);
                if (root == null) continue;
                notifier.toParentOf(key.getStudentId(), root, ParentNotificationI18n.Key.LOW_BALANCE_TITLE,
                        ParentNotificationI18n.Key.LOW_BALANCE_BODY, key.getClassEntity().getClassName(),
                        Math.max(0, key.getRemainingSessions()));
                key.setLowBalanceNotifiedAt(LocalDateTime.now());
                keyRepository.save(key);
                sent++;
            } catch (Exception ex) {
                log.warn("Không nhắc được thẻ {} còn ít buổi: {}", key.getId(), ex.getMessage());
            }
        }
        return sent;
    }
}
