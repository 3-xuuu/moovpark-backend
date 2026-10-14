package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Hằng ngày: mở đợt rà soát cuối khoá cho lớp theo khoá vừa qua ngày kết thúc, và đóng lớp đã chốt kết quả đủ lâu nếu trung
 * tâm bật {@code completion.autoCloseDays} (docs/VONG_DOI_HOC_VIEN_PLAN.md §5.3). Việc nặng nằm ở {@link ClassEndService}.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ClassEndDetectionJob {

    private final ClassEndService service;

    @Scheduled(cron = "${app.class-end.cron:0 15 1 * * *}")
    public void run() {
        int opened = service.openDueReviews(LocalDate.now());
        int closed = service.autoCloseCompleted(LocalDateTime.now());
        if (opened > 0 || closed > 0) log.info("Class end: {} review(s) opened, {} class(es) auto-closed", opened, closed);
    }
}
