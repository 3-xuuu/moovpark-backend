package com.moovpark.moovparkbackend.models.enums;

/** Loại luật thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13). */
public enum PointRewardRuleType {
    /** Không vắng không phép buổi nào trong tháng (nghỉ có phép đã duyệt vẫn được), đủ số buổi tối thiểu. */
    ATTENDANCE_FULL_MONTH,
    /** Mỗi bài có hạn nộp, nộp trước hạn và không bị đánh dấu trễ. */
    HOMEWORK_ON_TIME
}
