package com.moovpark.moovparkbackend.services.talent;

import java.time.LocalDateTime;

/**
 * Kết quả của một mục trong hàng chờ suất trang chủ, do {@link TalentHomeSlotService#promoteNext()} phát ra.
 * {@code endsAt} chỉ có khi {@link Outcome#ACTIVATED}.
 */
public record HomeSlotQueueEvent(Integer jobPostId, Outcome outcome, LocalDateTime endsAt) {
    public enum Outcome { ACTIVATED, DROPPED_NO_CREDITS, DROPPED_POST_UNAVAILABLE }
}
