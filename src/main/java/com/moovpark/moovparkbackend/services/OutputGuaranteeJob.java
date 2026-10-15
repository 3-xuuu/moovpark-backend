package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Hằng ngày: nhắc cam kết đầu ra sắp hết hạn nộp kết quả, rồi chuyển cam kết quá hạn sang EXPIRED
 * (docs/VONG_DOI_HOC_VIEN_PLAN.md L4). Nhắc chạy trước để cam kết hết hạn hôm nay không bị nhắc ngay trước khi đóng.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutputGuaranteeJob {

    private final OutputGuaranteeService service;

    @Scheduled(cron = "${app.guarantee.cron:0 45 1 * * *}")
    public void run() {
        LocalDate today = LocalDate.now();
        int reminded = service.remindDue(today);
        int expired = service.expireDue(today);
        if (reminded > 0 || expired > 0) log.info("Output guarantee: {} reminded, {} expired", reminded, expired);
    }
}
