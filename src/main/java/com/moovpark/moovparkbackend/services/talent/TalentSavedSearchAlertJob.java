package com.moovpark.moovparkbackend.services.talent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Hằng ngày gửi thư báo tin mới cho tìm kiếm việc đã lưu. Cùng kiểu {@code TalentClassExpiryJob}: chạy chồng hay chạy lại đều
 * an toàn (mốc theo từng tìm kiếm), chưa có ShedLock. Lịch và trần mỗi lần chạy cấu hình qua
 * {@code app.talent.alerts-cron} / {@code app.talent.alerts-max-searches}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentSavedSearchAlertJob {

    private final TalentSavedSearchDigestService digest;

    @Scheduled(cron = "${app.talent.alerts-cron:0 0 8 * * *}")
    public void run() {
        try {
            int sent = digest.run();
            if (sent > 0) log.info("Talent saved-search alerts: {} email(s) sent", sent);
        } catch (Exception ex) {
            log.warn("Talent saved-search alerts failed: {}", ex.getMessage(), ex);
        }
    }
}
