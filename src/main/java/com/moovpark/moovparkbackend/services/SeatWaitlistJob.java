package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Giữ danh sách chờ chạy đều (docs/VONG_DOI_HOC_VIEN_PLAN.md L1, §5.3): lời mời quá hạn → nhả chỗ cho người kế; và quét
 * mọi lớp còn người chờ để mời khi có chỗ trống mà không có sự kiện nào kích hoạt (vd. lớp tăng sĩ số, dữ liệu sửa tay).
 * Các sự kiện thường gặp (nhả chỗ, huỷ, rút lớp) đã mời ngay tại chỗ, job chỉ là lưới an toàn.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SeatWaitlistJob {

    private final RegistrationRequestRepository registrationRepository;
    private final SeatWaitlistService waitlistService;

    @Scheduled(cron = "${app.registration.waitlist-cron:0 10 * * * *}")
    public void run() {
        int lapsed = 0;
        for (Integer id : registrationRepository.findLapsedOfferIds(LocalDateTime.now())) {
            try {
                if (waitlistService.lapseOffer(id)) lapsed++;
            } catch (Exception ex) {
                log.warn("Không xử lý được lời mời hết hạn của đơn {}: {}", id, ex.getMessage());
            }
        }
        int offered = 0;
        for (Integer classId : registrationRepository.findClassIdsWithQueue()) {
            try {
                offered += waitlistService.offerFreeSeats(classId);
            } catch (Exception ex) {
                log.warn("Không mời được người chờ của lớp {}: {}", classId, ex.getMessage());
            }
        }
        if (lapsed > 0 || offered > 0) log.info("Waitlist job: {} offer(s) lapsed, {} new offer(s)", lapsed, offered);
    }
}
