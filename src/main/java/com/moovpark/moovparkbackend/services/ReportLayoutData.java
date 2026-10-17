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
        String verificationCode,
        LocalDate studentBirthDate,
        List<Legend> legend) {

    public ReportLayoutData {
        signatures = signatures == null ? List.of() : List.copyOf(signatures);
        legend = legend == null ? List.of() : List.copyOf(legend);
    }

    /** Dữ liệu giao diện mới chưa có bằng chứng chữ ký điện tử. */
    public ReportLayoutData(String centerName, String studentName, String className, String programName, String teacherName,
                            Map<String, String> periodName, String level, String comment, List<Row> items,
                            List<Row> classifications, List<Row> customFields, List<String> strengths, List<String> improvements,
                            List<String> nextSteps, LocalDate releasedOn, List<Axis> radar, List<ProgressPoint> progress,
                            Attendance attendance, Integer classSize, Integer rank, String radarPreviousKind,
                            LocalDate studentBirthDate, List<Legend> legend) {
        this(centerName, studentName, className, programName, teacherName, periodName, level, comment, items, classifications,
                customFields, strengths, improvements, nextSteps, releasedOn, radar, progress, attendance, classSize, rank,
                radarPreviousKind, List.of(), null, null, null, studentBirthDate, legend);
    }

    /** Dữ liệu chưa có ngày sinh và bảng chú giải mức (phiếu cũ, bản xem thử). */
    public ReportLayoutData(String centerName, String studentName, String className, String programName, String teacherName,
                            Map<String, String> periodName, String level, String comment, List<Row> items,
                            List<Row> classifications, List<Row> customFields, List<String> strengths, List<String> improvements,
                            List<String> nextSteps, LocalDate releasedOn, List<Axis> radar, List<ProgressPoint> progress,
                            Attendance attendance, Integer classSize, Integer rank, String radarPreviousKind) {
        this(centerName, studentName, className, programName, teacherName, periodName, level, comment, items, classifications,
                customFields, strengths, improvements, nextSteps, releasedOn, radar, progress, attendance, classSize, rank,
                radarPreviousKind, List.of(), null, null, null, null, List.of());
    }

    /** Dữ liệu chưa có biểu đồ (phiếu theo mẫu cũ, bản xem thử không có khung). */
    public ReportLayoutData(String centerName, String studentName, String className, String programName, String teacherName,
                            Map<String, String> periodName, String level, String comment, List<Row> items,
                            List<Row> classifications, List<Row> customFields, List<String> strengths, List<String> improvements,
                            List<String> nextSteps, LocalDate releasedOn) {
        this(centerName, studentName, className, programName, teacherName, periodName, level, comment, items, classifications,
                customFields, strengths, improvements, nextSteps, releasedOn, List.of(), List.of(), null, null, null, null,
                List.of(), null, null, null, null, List.of());
    }

    /**
     * Một dòng bảng điểm / xếp loại / trường tuỳ biến: {@code depth} là tầng thụt của cây mục; {@code average} là trung bình lớp
     * đã định dạng (null khi ẩn hoặc không có). {@code color} là màu mức đánh giá ({@code #rrggbb}) để tô ô kết quả — null khi
     * không có mức hoặc khung không đặt màu. {@code note} true cho dòng ghi chú (giáo viên môn + nhận xét môn): giá trị là câu chữ
     * chứ không phải kết quả nên không căn giữa / tô màu.
     */
    public record Row(int depth, Map<String, String> label, String value, String average, String color, boolean note) {
        public Row(int depth, Map<String, String> label, String value, String average) {
            this(depth, label, value, average, null, false);
        }

        public Row(int depth, Map<String, String> label, String value) {
            this(depth, label, value, null, null, false);
        }
    }

    /** Bảng chú giải một thang xếp mức (ví dụ A / B / C…) đang dùng trong phiếu. */
    public record Legend(Map<String, String> name, List<LegendLevel> levels) {}

    /** Một mức trong bảng chú giải: mã, nhãn đủ, màu {@code #rrggbb} (hoặc null) và khoảng điểm đã định dạng (hoặc null). */
    public record LegendLevel(String code, Map<String, String> label, String color, String range) {}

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
