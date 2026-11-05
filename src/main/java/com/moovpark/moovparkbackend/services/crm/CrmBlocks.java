package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mô hình khối của trình soạn thư kéo-thả (khung {@code BLOCKS}) và việc kiểm tra chúng.
 *
 * <p>WHY kiểm bằng danh sách cho phép (loại khối, tên thuộc tính, giá trị) thay vì nhận JSON tự do: khối được lưu rồi dựng
 * thành HTML gửi khách. Mọi giá trị đi vào style, href, src nên chỉ nhận đúng dạng đã biết (căn lề, cỡ số, URL https). Chữ
 * thì luôn được escape khi dựng, kiểm ở đây chỉ để chặn dữ liệu quá lớn hoặc sai kiểu.</p>
 *
 * <p>Cấu trúc: danh sách khối ở cấp trên; khối {@code columns} chứa đúng hai cột, mỗi cột là danh sách khối con (chỉ một
 * tầng lồng, không có columns trong columns).</p>
 *
 * @param type    loại khối, xem {@link #TOP_LEVEL}
 * @param props   thuộc tính dạng chữ (số cũng ghi dạng chữ); khoá ngoài danh sách của loại khối bị từ chối
 * @param columns chỉ dùng với {@code columns}: hai danh sách khối con
 */
public final class CrmBlocks {

    public record Block(String type, Map<String, String> props, List<List<Block>> columns) {
        public Block {
            props = props == null ? Map.of() : props;
        }

        /** Giá trị thuộc tính, hoặc null nếu không có/trống. */
        public String prop(String key) {
            String v = props.get(key);
            return v == null || v.isBlank() ? null : v;
        }
    }

    public static final int MAX_BLOCKS = 40;
    public static final int MAX_JSON_CHARS = 200_000;

    static final Set<String> TOP_LEVEL = Set.of("header", "heading", "text", "image", "button", "columns", "divider", "spacer", "social", "footer");
    /** Loại khối được đặt trong cột: không có header/footer/social/columns vì chúng chỉ có nghĩa ở cấp thư. */
    static final Set<String> IN_COLUMN = Set.of("heading", "text", "image", "button", "divider", "spacer");

    private static final Map<String, Set<String>> PROPS = Map.of(
            "header", Set.of("align"),
            "heading", Set.of("text", "align", "level"),
            "text", Set.of("markdown"),
            "image", Set.of("url", "alt", "link", "width"),
            "button", Set.of("label", "url", "align"),
            "divider", Set.of(),
            "spacer", Set.of("height"),
            "social", Set.of("align"),
            "footer", Set.of(),
            "columns", Set.of());

    private static final Set<String> ALIGN = Set.of("left", "center", "right");
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<Block>> LIST_TYPE = new TypeReference<>() {};

    private CrmBlocks() {
    }

    /** Đọc JSON đã lưu thành danh sách khối. Null hoặc trống = danh sách rỗng. Không kiểm giá trị: dùng {@link #validate}. */
    public static List<Block> parse(String json) {
        if (json == null || json.isBlank()) return List.of();
        if (json.length() > MAX_JSON_CHARS) throw invalid("Nội dung khối quá lớn");
        try {
            List<Block> blocks = MAPPER.readValue(json, LIST_TYPE);
            return blocks == null ? List.of() : blocks;
        } catch (JsonProcessingException e) {
            throw invalid("Dữ liệu khối không đọc được");
        }
    }

    public static String toJson(List<Block> blocks) {
        try {
            return MAPPER.writeValueAsString(blocks);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không ghi được khối của mẫu thư", e);
        }
    }

    /**
     * Kiểm toàn bộ cây khối và trả về bản đã chuẩn hoá (cắt khoảng trắng, bỏ thuộc tính trống).
     *
     * @throws BusinessException {@code CRM_TEMPLATE_BLOCKS_INVALID} khi sai loại, thuộc tính lạ, giá trị ngoài dạng cho phép
     *                           hoặc quá {@value #MAX_BLOCKS} khối
     */
    public static List<Block> validate(List<Block> blocks) {
        if (blocks == null) return List.of();
        int[] count = {0};
        List<Block> clean = new ArrayList<>();
        for (Block b : blocks) clean.add(validateBlock(b, false, count));
        if (count[0] > MAX_BLOCKS) throw invalid("Một thư tối đa " + MAX_BLOCKS + " khối");
        // Chân thư mang link huỷ đăng ký và địa chỉ pháp nhân: nếu có thì chỉ một khối và phải ở cuối thư.
        long footers = clean.stream().filter(b -> "footer".equals(b.type())).count();
        if (footers > 1 || (footers == 1 && !"footer".equals(clean.get(clean.size() - 1).type()))) {
            throw invalid("Chân thư chỉ có một khối và phải nằm cuối thư");
        }
        // Cùng trần với parse(): thứ lưu được thì đọc lại được. Không kiểm thì 40 khối chữ lớn lưu xong là mẫu không đọc nổi.
        if (toJson(clean).length() > MAX_JSON_CHARS) throw invalid("Nội dung thư quá lớn, hãy rút bớt chữ hoặc số khối");
        return clean;
    }

    private static Block validateBlock(Block b, boolean inColumn, int[] count) {
        if (b == null || b.type() == null) throw invalid("Khối thiếu loại");
        String type = b.type();
        if (!(inColumn ? IN_COLUMN : TOP_LEVEL).contains(type)) {
            throw invalid(inColumn ? "Khối \"" + type + "\" không đặt được trong cột" : "Loại khối không hợp lệ: " + type);
        }
        count[0]++;
        if (count[0] > MAX_BLOCKS) throw invalid("Một thư tối đa " + MAX_BLOCKS + " khối");

        Set<String> allowed = PROPS.get(type);
        Map<String, String> props = new LinkedHashMap<>();
        for (var e : b.props().entrySet()) {
            if (!allowed.contains(e.getKey())) throw invalid("Khối \"" + type + "\" không có thuộc tính \"" + e.getKey() + "\"");
            String v = e.getValue() == null ? "" : e.getValue().trim();
            if (!v.isEmpty()) props.put(e.getKey(), checkValue(type, e.getKey(), v));
        }
        if ("button".equals(type) && (!props.containsKey("label") || !props.containsKey("url"))) {
            throw invalid("Nút cần có chữ và liên kết");
        }
        if ("image".equals(type) && !props.containsKey("url")) throw invalid("Ảnh cần có liên kết ảnh");

        List<List<Block>> columns = null;
        if ("columns".equals(type)) {
            if (b.columns() == null || b.columns().size() != 2) throw invalid("Khối cột phải có đúng hai cột");
            columns = new ArrayList<>();
            for (List<Block> col : b.columns()) {
                List<Block> cleanCol = new ArrayList<>();
                if (col != null) for (Block child : col) cleanCol.add(validateBlock(child, true, count));
                columns.add(cleanCol);
            }
        } else if (b.columns() != null && !b.columns().isEmpty()) {
            throw invalid("Chỉ khối cột mới có cột");
        }
        return new Block(type, props, columns);
    }

    private static String checkValue(String type, String key, String v) {
        switch (key) {
            case "align" -> {
                if (!ALIGN.contains(v)) throw invalid("Căn lề chỉ nhận left, center hoặc right");
            }
            case "level" -> intInRange(v, 1, 3, "Cấp tiêu đề từ 1 đến 3");
            case "width" -> intInRange(v, 20, 100, "Độ rộng ảnh từ 20 đến 100 (%)");
            case "height" -> intInRange(v, 8, 80, "Chiều cao khoảng trống từ 8 đến 80 px");
            case "url", "link" -> {
                if (v.length() > 500) throw invalid("Liên kết tối đa 500 ký tự");
                if (!CrmEmailLayout.heroOk(v) || v.chars().anyMatch(ch -> ch <= ' ' || ch == '"' || ch == '<' || ch == '>')) {
                    throw invalid("Ảnh và liên kết trong khối phải là https hợp lệ");
                }
            }
            case "markdown" -> {
                if (v.length() > 20_000) throw invalid("Nội dung khối chữ tối đa 20.000 ký tự");
            }
            case "text" -> {
                if (v.length() > 200) throw invalid("Tiêu đề tối đa 200 ký tự");
            }
            case "alt" -> {
                if (v.length() > 200) throw invalid("Chữ thay thế ảnh tối đa 200 ký tự");
            }
            case "label" -> {
                if (v.length() > 80) throw invalid("Chữ trên nút tối đa 80 ký tự");
            }
            default -> throw invalid("Thuộc tính không hợp lệ: " + key);
        }
        return v;
    }

    private static void intInRange(String v, int min, int max, String message) {
        try {
            int n = Integer.parseInt(v);
            if (n < min || n > max) throw invalid(message);
        } catch (NumberFormatException e) {
            throw invalid(message);
        }
    }

    private static BusinessException invalid(String message) {
        return new BusinessException("CRM_TEMPLATE_BLOCKS_INVALID", message);
    }
}
