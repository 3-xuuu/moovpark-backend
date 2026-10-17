package com.moovpark.moovparkbackend.assessment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

/**
 * Tài liệu layout học bạ dạng khối (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f). Cấu trúc chặt: trường lạ bị từ chối khi lưu để gõ sai tên
 * không âm thầm bị bỏ qua. Mọi chữ hiển thị là bản đồ {ngôn ngữ → chữ}; thiếu ngôn ngữ thì rơi về tiếng Anh rồi ngôn ngữ đầu tiên.
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public record LayoutDocument(Page page, Theme theme, LocaleConfig locale, List<Block> blocks) {

    public LayoutDocument {
        page = page == null ? new Page(null, null, null, null) : page;
        theme = theme == null ? new Theme(null, null, null) : theme;
        locale = locale == null ? new LocaleConfig(null, null, null) : locale;
        blocks = blocks == null ? List.of() : blocks;
    }

    /** size: A4 | LETTER; orientation: PORTRAIT | LANDSCAPE; direction: AUTO | LTR | RTL (AUTO theo ngôn ngữ chính). */
    @JsonIgnoreProperties(ignoreUnknown = false)
    public record Page(String size, String orientation, Integer marginMm, String direction) {
        public String sizeOrDefault() { return size == null ? "A4" : size; }
        public String orientationOrDefault() { return orientation == null ? "PORTRAIT" : orientation; }
        public int marginOrDefault() { return marginMm == null ? 15 : marginMm; }
        public String directionOrDefault() { return direction == null ? "AUTO" : direction; }
    }

    @JsonIgnoreProperties(ignoreUnknown = false)
    public record Theme(String primaryColor, String logoUrl, Double fontScale) {
        public String colorOrDefault() { return primaryColor == null ? "#1d3a8a" : primaryColor; }
        public double scaleOrDefault() { return fontScale == null ? 1.0 : fontScale; }
    }

    /** primary: ngôn ngữ chính (null = theo yêu cầu xuất); secondary: ngôn ngữ phụ để song ngữ; mode: STACKED (xếp chồng) | INLINE (cùng dòng). */
    @JsonIgnoreProperties(ignoreUnknown = false)
    public record LocaleConfig(String primary, String secondary, String mode) {
        public String modeOrDefault() { return mode == null ? "STACKED" : mode; }
    }

    /**
     * Một khối. Tham số theo loại: {@code title} (nhãn khối), {@code text} (RICH_TEXT, FOOTER), {@code signers} (SIGNATURES),
     * {@code columns} (GRADE_TABLE: "score" | "level" | "classAverage" — hiện điểm và mức mặc định; "classAverage" thêm cột trung bình
     * lớp khi quyền riêng tư cho phép). Khối RADAR, ATTENDANCE, PROGRESS_CHART chỉ cần {@code title}.
     */
    @JsonIgnoreProperties(ignoreUnknown = false)
    public record Block(String type, Map<String, String> title, Map<String, String> text, List<Signer> signers,
                        List<String> columns) {
        public Block {
            signers = signers == null ? List.of() : signers;
            columns = columns == null ? List.of() : columns;
        }
    }

    /**
     * {@code imageUrl}: ảnh chữ ký / con dấu đã tải lên (đường dẫn trong kho tệp của trung tâm), in trên đường ký.
     *
     * <p>{@code role}: ô này nhận chữ ký điện tử nào — {@code TEACHER} (giáo viên nộp phiếu), {@code APPROVER}
     * (học vụ / giám đốc duyệt) hoặc {@code NONE} (không điền, vd ô phụ huynh). Để trống thì suy từ tiêu đề ô
     * ({@link com.moovpark.moovparkbackend.services.impl.ReportLayoutPdfService}) để layout cũ vẫn tự có chữ ký.</p>
     */
    @JsonIgnoreProperties(ignoreUnknown = false)
    public record Signer(Map<String, String> title, String name, String imageUrl, String role) {
        public Signer(Map<String, String> title, String name) {
            this(title, name, null, null);
        }

        public Signer(Map<String, String> title, String name, String imageUrl) {
            this(title, name, imageUrl, null);
        }
    }
}
