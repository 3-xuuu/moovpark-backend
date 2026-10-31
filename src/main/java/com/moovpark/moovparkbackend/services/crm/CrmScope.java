package com.moovpark.moovparkbackend.services.crm;

import java.util.List;
import java.util.Set;

/**
 * Phạm vi dữ liệu CRM của một người: họ được thấy những khách nào. Tính một lần mỗi request bởi {@link CrmScopeService}
 * rồi đưa vào {@code CrmContactSpecs} để danh sách, số đếm, xuất file và chiến dịch cùng dùng một điều kiện.
 *
 * <p>Một khách là THẤY ĐƯỢC khi: nằm ở một nước trong {@link #countries} (giám đốc, marketing có vùng), hoặc do chính
 * mình phụ trách, hoặc chưa có người phụ trách và rơi vào {@link #coverage} (kho vùng của sales).</p>
 *
 * @param level     tóm tắt để web hiện nhãn và chọn tab mặc định
 * @param countries nước thấy hết mọi khách (rỗng với sales thường)
 * @param userId    người xem; null với phạm vi GLOBAL của job nền
 * @param coverage  nơi người này nhận khách chưa gán: (nước, tỉnh) hoặc cả nước khi tỉnh null
 * @param managerCountries nước mà người này là giám đốc (được đổi người phụ trách và sửa quy tắc vùng). Tách khỏi
 *                  {@code countries}: marketing có vùng ở nước B thấy khách nước B nhưng không phải giám đốc nước B
 * @param admin     là SYSTEM_ADMIN (HQ): quản được mọi nước. Không suy ra từ {@code level}: khi phạm vi dữ liệu tắt mọi
 *                  người đều GLOBAL về mặt thấy dữ liệu, nhưng đó không cho họ quyền quản lý
 */
public record CrmScope(Level level, Set<String> countries, Integer userId, List<Coverage> coverage,
                       Set<String> managerCountries, boolean admin) {

    public enum Level { GLOBAL, COUNTRIES, REP }

    /** Kho chưa gán mà một sales được nhận: cả nước khi {@code subdivisionCode} null. */
    public record Coverage(String country, String subdivisionCode) {
    }

    /**
     * Thấy mọi khách VÀ quản lý mọi nước: dành cho job nền và test (tin cậy hoàn toàn). Người dùng thật không bao giờ đi qua
     * đây; {@code CrmScopeService} dựng phạm vi riêng cho họ, kể cả khi phạm vi dữ liệu đang tắt.
     */
    public static CrmScope global(Integer userId) {
        return new CrmScope(Level.GLOBAL, Set.of(), userId, List.of(), Set.of(), true);
    }

    /** Là giám đốc của ít nhất một nước. */
    public boolean manager() {
        return !managerCountries.isEmpty();
    }

    public boolean isGlobal() {
        return level == Level.GLOBAL;
    }

    /** Có thấy mọi khách của nước này không (không kể khách riêng của mình). */
    public boolean seesCountry(String country) {
        return isGlobal() || (country != null && countries.contains(country));
    }

    /** Được quản lý nước này: đổi người phụ trách, sửa quy tắc vùng, chia lại khách. Chỉ HQ hoặc giám đốc của đúng nước đó. */
    public boolean canReassignIn(String country) {
        return admin || (country != null && managerCountries.contains(country));
    }
}
