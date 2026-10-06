package com.moovpark.moovparkbackend.models.enums;

/** Loại luật thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13). */
public enum PointRewardRuleType {
    /** Không vắng không phép buổi nào trong tháng (nghỉ có phép đã duyệt vẫn được), đủ số buổi tối thiểu. */
    ATTENDANCE_FULL_MONTH,
    /** Mỗi bài có hạn nộp, nộp trước hạn và không bị đánh dấu trễ. */
    HOMEWORK_ON_TIME,
    /** Mỗi bài được chấm từ {@code min_score_percent}% trở lên (điểm chữ / thang 10 / "x/y" quy về %). V33. */
    HOMEWORK_SCORE,
    /**
     * Mỗi báo cáo học tập đã duyệt đạt từ {@code min_score_percent}% trở lên (trung bình các tiêu chí chấm được của
     * mẫu báo cáo). Không migration — dùng lại cột của V33.
     */
    REPORT_SCORE
}
