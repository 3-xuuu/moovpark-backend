package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.repositories.MakeupRightRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Quyền học bù quá hạn (hoặc đã đặt mà không đến) → {@code EXPIRED} (docs/VONG_DOI_HOC_VIEN_PLAN.md L2). Mỗi quyền một
 * transaction nên một quyền lỗi không làm hỏng cả lô. Buổi dư không bị mất theo: buổi nghỉ có phép không tiêu thẻ, quyền học
 * bù chỉ là cách dùng số buổi đó ở lớp khác.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MakeupRightExpiryJob {

    private final MakeupRightRepository rightRepository;
    private final MakeupService makeupService;

    /** Nhắc phụ huynh khi quyền chưa đặt còn ngần này ngày là hết hạn. */
    @Value("${app.makeup.expiry-reminder-days:3}")
    private int reminderDays;

    @Scheduled(cron = "${app.makeup.expiry-cron:0 15 2 * * *}")
    public void run() {
        LocalDate today = LocalDate.now();
        int expired = expireUpTo(today);
        if (expired > 0) log.info("Makeup expiry: {} right(s) expired", expired);
        int reminded = remindUpTo(today);
        if (reminded > 0) log.info("Makeup expiry: {} reminder(s) sent", reminded);
    }

    /** @return số quyền đã nhắc; mỗi quyền chỉ nhắc một lần (cột {@code expiry_reminded_at}) */
    public int remindUpTo(LocalDate today) {
        int reminded = 0;
        for (Integer id : rightRepository.findIdsNeedingExpiryReminder(today, today.plusDays(reminderDays))) {
            try {
                if (makeupService.remindExpiring(id)) reminded++;
            } catch (Exception ex) {
                log.warn("Không nhắc được quyền học bù {}: {}", id, ex.getMessage());
            }
        }
        return reminded;
    }

    public int expireUpTo(LocalDate today) {
        int expired = 0;
        for (Integer id : rightRepository.findExpiredIds(today)) {
            try {
                if (makeupService.expire(id)) expired++;
            } catch (Exception ex) {
                log.warn("Không hết hạn được quyền học bù {}: {}", id, ex.getMessage());
            }
        }
        return expired;
    }
}
