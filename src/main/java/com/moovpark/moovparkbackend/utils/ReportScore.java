package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Điểm chung (%) của một báo cáo học tập — dùng cho luật thưởng {@code REPORT_SCORE} (docs/WALLET_POINTS_PLAN.md §7.15).
 *
 * <p>Cùng cách tính với điểm section của nháp AI ({@code ReportAiDraftSupport.sectionScores}), gộp cả báo cáo:
 * trung bình (giá trị / thang) của mọi tiêu chí chấm được. CHECK không tick tính 0 (report chỉ lưu ô đã tick); STARS /
 * SCALE chưa chấm bỏ qua; TEXT không chấm. Báo cáo không có mẫu (legacy) hoặc không có tiêu chí chấm được → {@code null}.</p>
 */
public final class ReportScore {

    private ReportScore() {}

    /**
     * @param ratingTypeByCriterion kiểu chấm của từng tiêu chí trong mẫu (id → CHECK / STARS / SCALE_1_5 / TEXT)
     * @param results               giá trị giáo viên chấm (theo {@code criterionId})
     * @return 0–100, làm tròn; {@code null} khi không tính được
     */
    public static Integer percent(Map<Integer, String> ratingTypeByCriterion, List<ReportDetailInfo> results) {
        if (ratingTypeByCriterion == null || ratingTypeByCriterion.isEmpty()) return null;
        Map<Integer, String> values = new HashMap<>();
        if (results != null) {
            for (ReportDetailInfo r : results) {
                if (r.getCriterionId() != null && r.getValue() != null) values.put(r.getCriterionId(), r.getValue());
            }
        }
        double sum = 0;
        int count = 0;
        for (Map.Entry<Integer, String> c : ratingTypeByCriterion.entrySet()) {
            Integer max = maxOf(c.getValue());
            if (max == null) continue;
            String raw = values.get(c.getKey());
            double v;
            if (raw == null || raw.isBlank()) {
                if (!"CHECK".equalsIgnoreCase(c.getValue())) continue;
                v = 0;
            } else {
                try {
                    v = Double.parseDouble(raw.trim());
                } catch (NumberFormatException e) {
                    continue;
                }
            }
            sum += Math.max(0, Math.min(1, v / max));
            count++;
        }
        return count == 0 ? null : (int) Math.round(sum / count * 100);
    }

    /** Thang theo kiểu chấm — CHECK 1, STARS / SCALE 5, TEXT không chấm. */
    static Integer maxOf(String ratingType) {
        if (ratingType == null) return null;
        return switch (ratingType.toUpperCase()) {
            case "CHECK" -> 1;
            case "STARS", "SCALE_1_5", "SCALE" -> 5;
            default -> null;
        };
    }
}
