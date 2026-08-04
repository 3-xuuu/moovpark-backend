package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.enums.ApplicationStage;

/**
 * Domain event — phát ra khi admin đổi stage (kanban) của 1 JobApplication.
 *
 * WHY chỉ mang id + stage (không mang entity)?
 *   Mirror {@link SubscriptionPaidEvent}: listener chạy AFTER_COMMIT trên
 *   transaction khác → entity truyền vào sẽ detached, đụng field lazy sẽ
 *   ném LazyInitializationException. Re-load bằng id trong tx riêng an toàn hơn.
 */
public record JobApplicationStageChangedEvent(Integer applicationId, ApplicationStage newStage) {}
