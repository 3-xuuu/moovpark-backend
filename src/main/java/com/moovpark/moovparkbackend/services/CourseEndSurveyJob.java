package com.moovpark.moovparkbackend.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Gửi khảo sát cuối khóa mỗi ngày cho lớp vừa đóng; idempotent nhờ unique (class_id, student_id). */
@Component
@RequiredArgsConstructor
@Slf4j
public class CourseEndSurveyJob {

    private final CourseEndSurveyService courseEndSurveyService;

    @Scheduled(cron = "${app.surveys.course-end-cron:0 0 10 * * *}", zone = "${app.surveys.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        try {
            int sent = courseEndSurveyService.sendForRecentlyClosedClasses(LocalDateTime.now());
            if (sent > 0) log.info("Course-end surveys sent: {}", sent);
        } catch (RuntimeException error) {
            log.error("Course-end survey job failed: {}", error.getMessage());
        }
    }
}
