package com.moovpark.moovparkbackend.services.crm;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi đêm tính lại điểm mọi khách từ dữ liệu thư, để điểm không lệch mãi sau khi đổi trọng số hay sửa dữ liệu.
 *
 * <p>Không cần khoá advisory như {@link CrmOutboxJob}: câu UPDATE chỉ ghi điểm tính từ dữ liệu và chạy lại bao nhiêu
 * lần cũng ra cùng kết quả, hai node chạy cùng lúc chỉ tốn công thừa.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.crm.score-recompute.enabled", havingValue = "true", matchIfMissing = true)
public class CrmScoreRecomputeJob {

    private final CrmScoreService scoreService;

    // Có zone tường minh: không có thì cron chạy theo múi giờ máy chủ (thường UTC), "02:30" thành 09:30 giờ Việt Nam.
    @Scheduled(cron = "${app.crm.score-recompute.cron:0 30 2 * * *}", zone = "${app.crm.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        int changed = scoreService.recomputeAll();
        if (changed > 0) log.info("CRM score recompute: {} contact(s) changed", changed);
    }
}
