package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Hằng ngày nhắc phụ huynh xác nhận "Đã xem" học bạ ở các lớp đặt REQUIRED (docs/HOC_BA_DIEN_TU_PLAN.md §3.7g). */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReportAcknowledgementReminderJob {

    private final ReportAcknowledgementReminderService service;

    @Scheduled(cron = "${app.report-ack.cron:0 30 9 * * *}")
    public void run() {
        int reminded = service.remindDue(LocalDateTime.now());
        if (reminded > 0) log.info("Report acknowledgement: reminded {} parent(s)", reminded);
    }
}
