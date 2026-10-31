package com.moovpark.moovparkbackend.services.finance;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Nước mà một người dùng được xem hoá đơn và doanh thu. Admin hoặc khi cờ tắt: không giới hạn. Kế toán: các nước có dòng vùng
 * {@code SYSTEM_ACCOUNTANT}; chưa có vùng nào thì tập rỗng (danh sách rỗng kèm thông báo, không phải lỗi).
 *
 * @param restricted có giới hạn theo nước hay không
 * @param countries  nước được xem (ISO-2 chữ hoa); chỉ có nghĩa khi {@code restricted}
 */
public record AccountingScope(boolean restricted, Set<String> countries) {

    public static AccountingScope unrestricted() {
        return new AccountingScope(false, Set.of());
    }

    /**
     * Thu hẹp về một nước do người dùng chọn ở bộ lọc. Nước ngoài vùng của kế toán cho tập rỗng (không bao giờ mở rộng quyền);
     * admin chọn nước nào cũng được. Trống thì giữ nguyên.
     */
    public AccountingScope narrowedTo(String country) {
        if (country == null || country.isBlank()) return this;
        String cc = country.trim().toUpperCase(Locale.ROOT);
        // Mã sai ("Vietnam", "ALL") là lỗi của client, không phải "không có doanh thu": báo 400 như màn Phân vùng nhân sự.
        if (!Set.of(Locale.getISOCountries()).contains(cc)) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("ACCOUNTING_COUNTRY_INVALID",
                    "Country must be an ISO 3166-1 alpha-2 code, e.g. VN.");
        }
        if (restricted && !countries.contains(cc)) return new AccountingScope(true, Set.of());
        return new AccountingScope(true, Set.of(cc));
    }

    /** Nước của hoá đơn lấy từ nước của tenant (partner); partner không có nước thì không thuộc vùng nào. */
    public boolean allows(String country) {
        if (!restricted) return true;
        return country != null && countries.contains(country.trim().toUpperCase(Locale.ROOT));
    }

    /** Kế toán có giới hạn nhưng chưa được gán nước nào: web hiện thông báo thay vì bảng trống không lời giải thích. */
    public boolean emptyByDesign() {
        return restricted && countries.isEmpty();
    }

    /**
     * Danh sách nước để bind vào câu truy vấn {@code IN :countries}: không bao giờ rỗng vì {@code IN ()} làm Hibernate/Postgres
     * lỗi cú pháp; giá trị giả không khớp nước nào nên kết quả vẫn rỗng.
     */
    public List<String> queryCountries() {
        return countries.isEmpty() ? List.of("--") : List.copyOf(countries);
    }
}
