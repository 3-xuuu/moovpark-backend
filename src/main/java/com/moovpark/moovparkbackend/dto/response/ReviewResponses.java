package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO response cho review (danh gia cua phu huynh).
 */
public class ReviewResponses {

    /** 1 review day du — dung cho teacher/admin xem. */
    public record ReviewItem(
            Integer id,
            ReviewTargetType targetType,
            Integer targetId,
            /** Nhan dien target cho UI: ten lop / "Buoi DD/MM" / ten GV. */
            String targetLabel,
            int rating,
            String comment,
            String studentName,
            String parentName,
            LocalDateTime createdAt
    ) {}

    /** Aggregate cho 1 target (sao trung binh + so luong). */
    public record ReviewSummary(
            double average,
            long count
    ) {}

    /** Review cua chinh phu huynh (de seed form sua) — null khi chua danh gia. */
    public record MyReview(
            Integer id,
            int rating,
            String comment
    ) {}

    /** Summary + list — tra ve cho man xem review cua 1 target / teacher / partner. */
    public record ReviewList(
            ReviewSummary summary,
            List<ReviewItem> items
    ) {}
}
