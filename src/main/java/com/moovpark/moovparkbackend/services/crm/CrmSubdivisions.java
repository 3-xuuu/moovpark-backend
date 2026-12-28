package com.moovpark.moovparkbackend.services.crm;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Array;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tra mã tỉnh/thành từ chữ người nhập ("Đà Nẵng", "da nang", "TP.HCM", "Quảng Nam" cũ).
 *
 * <p>WHY tra bằng bảng thay vì so chuỗi {@code LIKE}: tỉnh do nhân viên gõ tay, và từ 12/6/2025 một tỉnh mới gộp nhiều
 * tỉnh cũ ("Quảng Nam" nay thuộc Đà Nẵng). Bảng {@code crm_subdivisions} giữ tên mới và bí danh các tên cũ, nên khách
 * ghi tỉnh cũ vẫn vào đúng vùng.</p>
 *
 * <p>Danh mục chỉ đổi bằng migration, nên nạp một lần mỗi nước rồi giữ trong bộ nhớ.</p>
 */
@Service
public class CrmSubdivisions {

    /** Tiền tố hành chính bị bỏ trước khi so: "Tỉnh Nghệ An", "Thành phố Huế", "TP. Cần Thơ". */
    private static final List<String> PREFIXES = List.of("thanh pho ", "tinh ", "tp ", "t p ");

    /** Hậu tố tiếng Anh hay gặp: "Ho Chi Minh City". */
    private static final String CITY_SUFFIX = " city";

    private final JdbcTemplate jdbc;
    /** country → (chữ đã fold → mã). */
    private final Map<String, Map<String, String>> index = new ConcurrentHashMap<>();
    private final Map<String, Map<String, String>> names = new ConcurrentHashMap<>();

    public CrmSubdivisions(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Mã tỉnh của chữ {@code rawProvince} ở nước {@code country}; null khi nước chưa có danh mục hoặc không khớp.
     * Chuỗi có dấu phẩy ("Quận 1, TP HCM") thì thử từng phần từ cuối về đầu: tỉnh thường đứng cuối.
     */
    public String resolve(String country, String rawProvince) {
        if (country == null || rawProvince == null || rawProvince.isBlank()) return null;
        Map<String, String> byText = load(country.toUpperCase(Locale.ROOT));
        if (byText.isEmpty()) return null;

        String whole = lookup(byText, rawProvince);
        if (whole != null) return whole;
        String[] parts = rawProvince.split("[,;/]");
        for (int i = parts.length - 1; i >= 0; i--) {
            String hit = lookup(byText, parts[i]);
            if (hit != null) return hit;
        }
        return null;
    }

    /** Tên hiển thị của một mã (để web hiện "Đà Nẵng" thay vì "DA-NANG"); chính mã nếu không có trong danh mục. */
    public String nameOf(String country, String code) {
        if (code == null) return null;
        load(country.toUpperCase(Locale.ROOT));
        return names.getOrDefault(country.toUpperCase(Locale.ROOT), Map.of()).getOrDefault(code, code);
    }

    /** Danh mục tỉnh/thành của một nước (mã → tên), sắp theo tên; rỗng nếu nước chưa có danh mục. */
    public java.util.List<Map.Entry<String, String>> list(String country) {
        load(country.toUpperCase(Locale.ROOT));
        return names.getOrDefault(country.toUpperCase(Locale.ROOT), Map.of()).entrySet().stream()
                .sorted(Map.Entry.comparingByValue(java.text.Collator.getInstance(Locale.forLanguageTag("vi"))))
                .map(e -> Map.entry(e.getKey(), e.getValue())).toList();
    }

    /**
     * Mọi cách viết (chữ thường) của khu vực mang tên {@code place}, gồm cả chính chữ đó: "Hồ Chí Minh" → tphcm, sài gòn, bình dương...
     * Dùng để lọc cột tỉnh lưu chữ tự do và không kèm nước (hồ sơ gia sư, lớp học).
     */
    public Set<String> spellings(String place) {
        Set<String> out = new HashSet<>();
        out.add(place.trim().toLowerCase(Locale.ROOT));
        String wanted = CrmText.fold(place);
        if (wanted.isEmpty()) return out;
        jdbc.query("SELECT name, aliases FROM crm_subdivisions WHERE active", rs -> {
            String name = rs.getString("name");
            if (!CrmText.fold(name).equals(wanted)) return;
            out.add(name.toLowerCase(Locale.ROOT));
            for (Object alias : (Object[]) rs.getArray("aliases").getArray()) out.add(String.valueOf(alias).toLowerCase(Locale.ROOT));
        });
        return out;
    }

    /** Kiểm tra một mã có trong danh mục không, để chặn mã gõ sai vào quy tắc vùng. */
    public boolean exists(String country, String code) {
        if (country == null || code == null) return false;
        load(country.toUpperCase(Locale.ROOT));
        return names.getOrDefault(country.toUpperCase(Locale.ROOT), Map.of()).containsKey(code);
    }

    private static String lookup(Map<String, String> byText, String raw) {
        String key = CrmText.fold(raw);
        if (key.isEmpty()) return null;
        String hit = byText.get(key);
        if (hit != null) return hit;
        for (String prefix : PREFIXES) {
            if (key.startsWith(prefix)) {
                hit = byText.get(key.substring(prefix.length()).trim());
                if (hit != null) return hit;
            }
        }
        if (key.endsWith(CITY_SUFFIX)) {
            return byText.get(key.substring(0, key.length() - CITY_SUFFIX.length()).trim());
        }
        return null;
    }

    private Map<String, String> load(String country) {
        Map<String, String> cached = index.get(country);
        if (cached != null) return cached;
        Map<String, String> byText = new HashMap<>();
        Map<String, String> byCode = new HashMap<>();
        jdbc.query("SELECT code, name, aliases FROM crm_subdivisions WHERE country = ? AND active", rs -> {
            String code = rs.getString("code");
            byCode.put(code, rs.getString("name"));
            byText.put(CrmText.fold(rs.getString("name")), code);
            Array aliases = rs.getArray("aliases");
            if (aliases != null) {
                for (Object alias : (Object[]) aliases.getArray()) {
                    // Tên chính thắng bí danh khi trùng (putIfAbsent): một tên cũ trùng tên tỉnh mới thì giữ tỉnh mới.
                    byText.putIfAbsent(CrmText.fold(String.valueOf(alias)), code);
                }
            }
        }, country);
        names.put(country, byCode);
        index.put(country, byText);
        return byText;
    }
}
