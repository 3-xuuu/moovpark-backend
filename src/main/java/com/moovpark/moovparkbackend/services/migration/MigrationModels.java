package com.moovpark.moovparkbackend.services.migration;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cấu trúc JSON lưu trong migration_jobs.sheets_json / mapping_json / summary_json —
 * hợp đồng với FE wizard. Mọi record đều ignore-unknown để FE thêm field không vỡ BE.
 */
public final class MigrationModels {
    private MigrationModels() {}

    /** 1 sheet đã dò: header + vài dòng mẫu + số dòng. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SheetProfile(
            int index,
            String name,
            /** Dòng header (0-based) đã dò — bỏ qua tiêu đề trang trí phía trên. */
            int headerRow,
            List<String> headers,
            List<List<String>> samples,
            int rowCount
    ) {}

    /** Mapping của 1 sheet. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static final class SheetMapping {
        /** true = bỏ qua sheet này. */
        public boolean skip;
        /** Thực thể chính của sheet: AUTO | TEACHER | CLASS | STUDENT | LEAD. */
        public String entity = "AUTO";
        /** Cột (index 0-based, dạng chuỗi vì JSON key) → MigrationField.key. */
        public Map<String, String> columns = new HashMap<>();
        /** Giá trị cố định cho cả sheet: MigrationField.key → value (vd class.name = "Ballet A"). */
        public Map<String, String> constants = new HashMap<>();
        /** Thứ tự ngày: AUTO | DMY | MDY | YMD. AUTO = dò theo cột. */
        public String dateOrder = "AUTO";
        /** Độ tin cậy AI/heuristic theo cột (0..1) — chỉ hiển thị, không ảnh hưởng xử lý. */
        public Map<String, Double> confidence = new HashMap<>();
    }

    /** mapping_json: tên sheet → SheetMapping + tuỳ chọn chung. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static final class Mapping {
        public Map<String, SheetMapping> sheets = new HashMap<>();
        /** Nguồn mapping đã dùng: REMEMBERED | AI | HEURISTIC | MANUAL. */
        public String origin = "HEURISTIC";
        public List<String> warnings = new ArrayList<>();
    }

    /** summary_json: đếm theo thực thể × trạng thái + tổng tiền/buổi để đối soát. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static final class Summary {
        public Map<String, Map<String, Integer>> byEntity = new HashMap<>();
        public int totalRows;
        public int errors;
        public int duplicates;
        public String totalDue;      // BigDecimal dạng chuỗi
        public String totalPaid;
        public int totalCredits;
        /** Số người sẽ nhận email ngay khi ghi thật (phụ huynh mới có email + giáo viên mới). Preview: dự kiến; sau run: đã gửi. */
        public int emailsToSend;
        /** Dòng học viên bị chặn vì hết hạn mức gói; kèm tên gói, hạn mức và số chỗ còn lại LÚC BẮT ĐẦU job (để FE báo trước). */
        public int quotaBlocked;
        public String planName;
        public int studentLimit;
        public int studentSlotsLeft;

        public void inc(MigrationEntity entity, String status) {
            byEntity.computeIfAbsent(entity.name(), k -> new HashMap<>()).merge(status, 1, Integer::sum);
        }
    }
}
