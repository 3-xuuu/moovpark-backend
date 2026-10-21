package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Nhả chỗ của các đơn đã duyệt mà quá hạn giữ chỗ chưa trả tiền (docs/VONG_DOI_HOC_VIEN_PLAN.md L1, §5.3).
 *
 * <p>Mỗi đơn xử lý trong một transaction riêng (gọi qua {@link RegistrationService}) nên một đơn lỗi không làm hỏng cả
 * lô; lần chạy sau sẽ thử lại. Chạy hằng giờ — hạn giữ chỗ tính bằng giờ, không cần dày hơn.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SeatHoldExpiryJob {

    private final RegistrationRequestRepository registrationRepository;
    private final RegistrationService registrationService;

    @Scheduled(cron = "${app.registration.seat-hold-expiry-cron:0 5 * * * *}")
    public void run() {
        int released = 0;
        for (Integer id : registrationRepository.findExpiredHoldIds(LocalDateTime.now())) {
            try {
                if (registrationService.expireAwaitingPayment(id)) released++;
            } catch (Exception ex) {
                log.warn("Không nhả được chỗ của đơn {}: {}", id, ex.getMessage());
            }
        }
        if (released > 0) log.info("Seat hold expiry released {} seat(s)", released);
    }
}
