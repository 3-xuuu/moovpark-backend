package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.assessment.ReportSignature;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Dữ liệu một phiếu kỳ cho renderer layout (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f). Nhãn giữ nguyên bản đồ đa ngôn ngữ để renderer
 * tự chọn ngôn ngữ chính / phụ; giá trị (điểm, mức) đã định dạng theo ngôn ngữ chính.
 *
 * <p>{@code radar}, {@code progress}, {@code attendance} nuôi các khối biểu đồ (RADAR, PROGRESS_CHART, ATTENDANCE). Trung bình lớp
 * trong {@code radar} / {@code Row.average} đã được lọc theo quyền riêng tư (null = ẩn).</p>
 */
public record ReportLayoutData(
        String centerName,
        String studentName,
        String className,
        String programName,
        String teacherName,
        Map<String, String> periodName,
        String level,
        String comment,
        List<Row> items,
        List<Row> classifications,
        List<Row> customFields,
        List<String> strengths,
        List<String> improvements,
        List<String> nextSteps,
        LocalDate releasedOn,
        List<Axis> radar,
        List<ProgressPoint> progress,
        Attendance attendance,
        Integer classSize,
        Integer rank,
        String radarPreviousKind,
        List<ReportSignature> signatures,
        Integer revisionNo,
        String contentHash,
        String verificationCode) {

    public ReportLayoutData {
        signatures = signatures == null ? List.of() : List.copyOf(signatures);
    }

    /** Dữ liệu chưa có biểu đồ (phiếu theo mẫu cũ, bản xem thử không có khung). */
    public ReportLayoutData(String centerName, String studentName, String className, String programName, String teacherName,
                            Map<String, String> periodName, String level, String comment, List<Row> items,
                            List<Row> classifications, List<Row> customFields, List<String> strengths, List<String> improvements,
                            List<String> nextSteps, LocalDate releasedOn) {
        this(centerName, studentName, className, programName, teacherName, periodName, level, comment, items, classifications,
                customFields, strengths, improvements, nextSteps, releasedOn, List.of(), List.of(), null, null, null, null,
                List.of(), null, null, null);
    }

    /**
     * Một dòng bảng điểm / xếp loại / trường tuỳ biến: {@code depth} là tầng thụt của cây mục; {@code average} là trung bình lớp
     * đã định dạng (null khi ẩn hoặc không có).
     */
    public record Row(int depth, Map<String, String> label, String value, String average) {
        public Row(int depth, Map<String, String> label, String value) {
            this(depth, label, value, null);
        }
    }

    /** Một trục radar, giá trị 0–1 (1 = tốt nhất). {@code previous} / {@code classAverage} null khi chưa có hoặc bị ẩn. */
    public record Axis(Map<String, String> label, double value, Double previous, Double classAverage) {}

    /** Điểm chung 0–1 của một kỳ trong biểu đồ tiến bộ. */
    public record ProgressPoint(Map<String, String> period, double value) {}

    /** Số buổi trong kỳ theo điểm danh. */
    public record Attendance(int present, int absent, int excused) {
        public int total() {
            return present + absent + excused;
        }
    }
}
