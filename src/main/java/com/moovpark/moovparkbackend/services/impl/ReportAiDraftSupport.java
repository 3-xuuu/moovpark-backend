package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.models.ReportTemplateCriterion;
import com.moovpark.moovparkbackend.models.ReportTemplateSection;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ReportAiDraftSupport — thuần tính toán cho nháp AI (plan AI_SERVICE §7): điểm section 0–1
 * từ giá trị GV chấm, và tỷ lệ GV sửa nháp (Levenshtein). Tách khỏi ReportServiceImpl để test
 * không cần Spring, và vì ReportServiceImpl đã dài.
 *
 * WHY BE tính điểm, không phải AI? → AI không được sinh số (plan §7.1); radar FE vẽ từ số này.
 */
final class ReportAiDraftSupport {

    private ReportAiDraftSupport() {}

    /** 1 tiêu chí đã chấm, flatten để gửi ai-service. */
    record CriterionRow(String section, String label, String type, String value, Integer max) {}

    record SectionScore(String section, double score) {}

    /** max thang điểm theo ratingType — CHECK 1, STARS 5, SCALE_1_5 5, TEXT không chấm. */
    static Integer maxOf(String ratingType) {
        if (ratingType == null) return null;
        return switch (ratingType.toUpperCase()) {
            case "CHECK" -> 1;
            case "STARS", "SCALE_1_5", "SCALE" -> 5;
            default -> null;
        };
    }

    /** Ghép template (section → criteria) với results GV chấm (theo criterionId). */
    static List<CriterionRow> flatten(ReportTemplate template, List<ReportDetailInfo> results) {
        Map<Integer, String> valueByCriterion = new HashMap<>();
        if (results != null) {
            for (ReportDetailInfo r : results) {
                if (r.getCriterionId() != null && r.getValue() != null) valueByCriterion.put(r.getCriterionId(), r.getValue());
            }
        }
        List<CriterionRow> rows = new ArrayList<>();
        if (template == null) {
            // Không có template (report legacy/free-text) → chỉ có nhãn snapshot.
            if (results != null) {
                for (ReportDetailInfo r : results) {
                    String label = r.getLabel() != null ? r.getLabel() : r.getTemplateTitle();
                    if (label != null) rows.add(new CriterionRow(null, label, "TEXT", r.getValue(), null));
                }
            }
            return rows;
        }
        for (ReportTemplateSection s : template.getSections()) {
            for (ReportTemplateCriterion c : s.getCriteria()) {
                rows.add(new CriterionRow(s.getHeading(), c.getLabel(), c.getRatingType(),
                        valueByCriterion.get(c.getId()), maxOf(c.getRatingType())));
            }
        }
        return rows;
    }

    /**
     * Điểm 0–1 mỗi section = trung bình (value/max).
     *
     * <p>CHECK là kiểu đạt/chưa đạt: template luôn chứa toàn bộ tiêu chí, còn report chỉ lưu
     * những checkbox đã tick. Vì vậy CHECK không có value phải được tính là 0. Nếu bỏ qua nó,
     * một section có 1/10 ô được tick sẽ bị tính sai thành 100% (1/1) thay vì 10% (1/10).
     * Các kiểu STARS/SCALE chưa chấm vẫn được bỏ qua vì chúng có trạng thái "chưa đánh giá"
     * rõ ràng trên UI.</p>
     */
    static List<SectionScore> sectionScores(List<CriterionRow> rows) {
        Map<String, double[]> acc = new LinkedHashMap<>(); // section → [sum, count]
        for (CriterionRow r : rows) {
            if (r.section() == null || r.max() == null) continue;
            double v;
            if (r.value() == null || r.value().isBlank()) {
                if (!"CHECK".equalsIgnoreCase(r.type())) continue;
                v = 0;
            } else {
                try {
                    v = Double.parseDouble(r.value().trim());
                } catch (NumberFormatException e) {
                    continue;
                }
            }
            double ratio = Math.max(0, Math.min(1, v / r.max()));
            acc.computeIfAbsent(r.section(), k -> new double[2]);
            acc.get(r.section())[0] += ratio;
            acc.get(r.section())[1] += 1;
        }
        List<SectionScore> out = new ArrayList<>();
        for (var e : acc.entrySet()) {
            double[] a = e.getValue();
            out.add(new SectionScore(e.getKey(), Math.round(a[0] / a[1] * 100.0) / 100.0));
        }
        return out;
    }

    /**
     * Tỷ lệ GV sửa nháp = Levenshtein(draft, saved) / max(len). 0 = duyệt mù, 1 = viết lại hết.
     * Null khi thiếu dữ liệu. Cắt 4.000 ký tự để O(n·m) không phình.
     */
    static BigDecimal editRatio(String draft, String saved) {
        if (draft == null || saved == null) return null;
        String a = draft.strip().length() > 4000 ? draft.strip().substring(0, 4000) : draft.strip();
        String b = saved.strip().length() > 4000 ? saved.strip().substring(0, 4000) : saved.strip();
        int max = Math.max(a.length(), b.length());
        if (max == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf((double) levenshtein(a, b) / max).setScale(4, RoundingMode.HALF_UP);
    }

    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[b.length()];
    }
}
