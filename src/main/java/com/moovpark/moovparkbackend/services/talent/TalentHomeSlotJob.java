package com.moovpark.moovparkbackend.services.talent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Mỗi phút: đóng suất trang chủ hết 7 ngày rồi cấp suất trống cho người xếp hàng (docs/TALENT_HOT_JOBS_REVIEW.md D1).
 * Mỗi suất cấp là một transaction riêng; lỗi bất ngờ thì bỏ người đầu hàng để hàng không kẹt.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TalentHomeSlotJob {

    private static final int MAX_PROMOTIONS_PER_RUN = 50;

    private final TalentHomeSlotService service;

    @Scheduled(cron = "${app.talent.home-slot-cron:0 * * * * *}")
    public void run() {
        int ended = service.endDue();
        int processed = promoteWaiting();
        if (ended > 0 || processed > 0) log.info("Home slots: {} ended, {} waiting entries processed", ended, processed);
    }

    /** @return số mục hàng chờ đã xử lý (cấp suất hoặc bỏ khỏi hàng) */
    public int promoteWaiting() {
        int processed = 0;
        while (processed < MAX_PROMOTIONS_PER_RUN) {
            try {
                if (!Boolean.TRUE.equals(service.promoteNext())) break;
                processed++;
            } catch (com.moovpark.moovparkbackend.exceptions.BusinessException ex) {
                // Lỗi nghiệp vụ (vd hết Credits giữa chừng): người đầu hàng không cấp được nữa, bỏ họ để hàng không kẹt.
                log.warn("Cấp suất trang chủ bị từ chối, bỏ người đầu hàng: {}", ex.getMessage());
                service.dropHead();
                processed++;
            } catch (Exception ex) {
                // Lỗi tạm (DB, khoá): giữ nguyên vị trí hàng, thử lại ở lần chạy sau.
                log.error("Cấp suất trang chủ lỗi tạm, thử lại lần sau", ex);
                break;
            }
        }
        return processed;
    }
}
