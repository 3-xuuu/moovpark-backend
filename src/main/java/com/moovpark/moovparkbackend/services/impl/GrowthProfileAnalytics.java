package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.ReportTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Deterministic calculations for growth profiles. AI never calculates these values. */
final class GrowthProfileAnalytics {

    private GrowthProfileAnalytics() {}

    record Point(LocalDate date, double score, int reportCount) {}

    static Map<String, Double> scoreBySkill(ReportTemplate template, List<ReportDetailInfo> results) {
        if (template == null || template.getSections() == null || template.getSections().isEmpty()) {
            return Map.of();
        }
        Map<Integer, String> valueByCriterion = new HashMap<>();
        if (results != null) {
            for (ReportDetailInfo result : results) {
                if (result.getCriterionId() != null && result.getValue() != null) {
                    valueByCriterion.put(result.getCriterionId(), result.getValue());
                }
            }
        }

        Map<String, List<Double>> sectionScoresBySkill = new LinkedHashMap<>();
        for (var section : template.getSections()) {
            String skillKey = normalizeKey(section.getSkillKey());
            if (skillKey == null) continue;
            var rows = section.getCriteria().stream()
                    .map(criterion -> new ReportAiDraftSupport.CriterionRow(
                            section.getHeading(), criterion.getLabel(), criterion.getRatingType(),
                            valueByCriterion.get(criterion.getId()),
                            ReportAiDraftSupport.maxOf(criterion.getRatingType())))
                    .toList();
            var sectionScores = ReportAiDraftSupport.sectionScores(rows);
            if (!sectionScores.isEmpty()) {
                sectionScoresBySkill.computeIfAbsent(skillKey, ignored -> new ArrayList<>())
                        .add(sectionScores.get(0).score());
            }
        }

        Map<String, Double> scores = new LinkedHashMap<>();
        sectionScoresBySkill.forEach((skillKey, sectionScores) -> scores.put(
                skillKey,
                round(sectionScores.stream().mapToDouble(Double::doubleValue).average().orElse(0))));
        return scores;
    }

    static Map<String, List<Point>> buildSeries(
            List<Report> reports,
            Map<Integer, ReportTemplate> templatesById
    ) {
        Map<String, TreeMap<LocalDate, double[]>> grouped = new LinkedHashMap<>();
        reports.stream()
                .sorted(Comparator.comparing(GrowthProfileAnalytics::reportDate,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(report -> {
                    LocalDate date = reportDate(report);
                    if (date == null || report.getReportTemplateId() == null) return;
                    ReportTemplate template = templatesById.get(report.getReportTemplateId());
                    scoreBySkill(template, report.getResults()).forEach((skillKey, score) -> {
                        double[] aggregate = grouped
                                .computeIfAbsent(skillKey, ignored -> new TreeMap<>())
                                .computeIfAbsent(date, ignored -> new double[2]);
                        aggregate[0] += score;
                        aggregate[1] += 1;
                    });
                });

        Map<String, List<Point>> series = new LinkedHashMap<>();
        grouped.forEach((skillKey, byDate) -> series.put(skillKey, byDate.entrySet().stream()
                .map(entry -> new Point(
                        entry.getKey(),
                        round(entry.getValue()[0] / entry.getValue()[1]),
                        (int) entry.getValue()[1]))
                .toList()));
        return series;
    }

    /** Một điểm kỹ năng 0–1 từ học bạ theo kỳ đã phát hành, gắn ngày kết thúc kỳ. */
    record Observation(String skillKey, LocalDate date, double score) {}

    /**
     * Gộp điểm kỹ năng từ học bạ theo kỳ vào chuỗi sẵn có từ phiếu theo buổi: cùng (kỹ năng, ngày) thì lấy trung bình có trọng
     * số theo số phiếu. Chuỗi có sẵn giữ thứ tự; kỹ năng mới (chỉ có ở học bạ kỳ) xếp sau.
     */
    static Map<String, List<Point>> mergeSeries(Map<String, List<Point>> base, List<Observation> extra) {
        Map<String, TreeMap<LocalDate, double[]>> grouped = new LinkedHashMap<>();
        base.forEach((skill, points) -> {
            TreeMap<LocalDate, double[]> byDate = grouped.computeIfAbsent(skill, k -> new TreeMap<>());
            for (Point p : points) {
                double[] agg = byDate.computeIfAbsent(p.date(), k -> new double[2]);
                agg[0] += p.score() * p.reportCount();
                agg[1] += p.reportCount();
            }
        });
        for (Observation o : extra) {
            if (o.date() == null) continue;
            double[] agg = grouped.computeIfAbsent(o.skillKey(), k -> new TreeMap<>())
                    .computeIfAbsent(o.date(), k -> new double[2]);
            agg[0] += o.score();
            agg[1] += 1;
        }
        Map<String, List<Point>> merged = new LinkedHashMap<>();
        grouped.forEach((skill, byDate) -> merged.put(skill, byDate.entrySet().stream()
                .map(e -> new Point(e.getKey(), round(e.getValue()[0] / e.getValue()[1]), (int) e.getValue()[1]))
                .toList()));
        return merged;
    }

    static String trend(List<Point> points) {
        if (points == null || points.size() < 2) return "STEADY";
        double delta;
        if (points.size() == 2) {
            delta = points.get(1).score() - points.get(0).score();
        } else {
            int n = points.size();
            double meanX = (n - 1) / 2.0;
            double meanY = points.stream().mapToDouble(Point::score).average().orElse(0);
            double numerator = 0;
            double denominator = 0;
            for (int i = 0; i < n; i++) {
                double x = i - meanX;
                numerator += x * (points.get(i).score() - meanY);
                denominator += x * x;
            }
            delta = denominator == 0 ? 0 : numerator / denominator * (n - 1);
        }
        // Scores are two-decimal business values. Normalize binary floating-point noise
        // so an exact 0.50 -> 0.60 change reaches the documented ten-point threshold.
        double normalizedDelta = Math.round(delta * 10_000.0) / 10_000.0;
        if (normalizedDelta >= 0.10) return "UP";
        if (normalizedDelta <= -0.10) return "DOWN";
        return "STEADY";
    }

    static LocalDate reportDate(Report report) {
        if (report.getSessionDate() != null) return report.getSessionDate();
        if (report.getApprovedAt() != null) return report.getApprovedAt().toLocalDate();
        return report.getCreatedAt() == null ? null : report.getCreatedAt().toLocalDate();
    }

    private static String normalizeKey(String value) {
        return value == null || value.isBlank() ? null : value.strip().toLowerCase(java.util.Locale.ROOT);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
