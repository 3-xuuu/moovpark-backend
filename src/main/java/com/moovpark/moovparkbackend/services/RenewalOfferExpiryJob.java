package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Mỗi giờ: đề nghị tái tục quá hạn giữ chỗ → hết hạn, nhả chỗ (docs/VONG_DOI_HOC_VIEN_PLAN.md §5.3, L5). */
@Component
@RequiredArgsConstructor
@Slf4j
public class RenewalOfferExpiryJob {

    private final RenewalOfferService service;

    @Scheduled(cron = "${app.renewal.expiry-cron:0 10 * * * *}")
    public void run() {
        int expired = service.expireDue(LocalDateTime.now());
        if (expired > 0) log.info("Renewal offers: {} expired", expired);
    }
}
