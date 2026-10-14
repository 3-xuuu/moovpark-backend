package com.moovpark.moovparkbackend.services;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Dữ liệu một phiếu kỳ cho renderer layout (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f). Nhãn giữ nguyên bản đồ đa ngôn ngữ để renderer
 * tự chọn ngôn ngữ chính / phụ; giá trị (điểm, mức) đã định dạng theo ngôn ngữ chính.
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
        LocalDate releasedOn) {

    /** Một dòng bảng điểm / xếp loại / trường tuỳ biến: {@code depth} là tầng thụt của cây mục. */
    public record Row(int depth, Map<String, String> label, String value) {}
}
