package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.repositories.TalentClassRepository;
import com.moovpark.moovparkbackend.repositories.TalentClassTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

/**
 * Hằng ngày hết hạn lớp phụ huynh quá 30 ngày (PUBLISHED / PENDING_REVIEW → EXPIRED, ẩn khỏi /classes) và xoá token quản lý đã
 * quá hạn. Cùng kiểu {@code TalentWalletExpiryJob}: chạy chồng hay chạy lại đều an toàn (mỗi lớp một transaction, khoá dòng, kiểm lại
 * trạng thái và hạn), chưa có ShedLock.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentClassExpiryJob {

    private final TalentClassRepository classes;
    private final TalentClassTokenRepository tokens;
    private final TalentClassService classService;
    private final TransactionTemplate tx;

    @Scheduled(cron = "${app.talent.class-expiry-cron:0 30 1 * * *}")
    public void run() {
        int expired = expire(LocalDateTime.now());
        if (expired > 0) log.info("Talent class expiry: {} class(es) expired", expired);
    }

    /** @return số lớp vừa hết hạn trong lần chạy này */
    public int expire(LocalDateTime now) {
        int expired = 0;
        for (Integer id : classes.findDueIds(TalentClassService.OPEN_STATUSES, now)) {
            try {
                if (classService.expire(id, now)) expired++;
            } catch (Exception ex) {
                log.warn("Talent class expiry failed for class {}: {}", id, ex.getMessage(), ex);
            }
        }
        try {
            tx.executeWithoutResult(s -> tokens.deleteExpired(now));
        } catch (Exception ex) {
            log.warn("Talent class token cleanup failed: {}", ex.getMessage(), ex);
        }
        return expired;
    }
}
