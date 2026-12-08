package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Các thị trường của CRM: mỗi nước một lịch làm việc, múi giờ, người gửi thư, hạn SLA và cờ GDPR, đọc từ
 * {@code app.crm.markets.<CC>}.
 *
 * <p>WHY một class tra theo nước thay vì một lịch toàn cục: hạn nhận lead, SLA, nhắc việc và email tổng hợp phải tính theo
 * giờ làm việc CỦA NƯỚC khách, không phải giờ Việt Nam. Lead ở Singapore lúc 16:00 giờ Singapore không được tính là
 * "ngoài giờ" chỉ vì ở Việt Nam đã 15:00 (hoặc ngược lại).</p>
 *
 * <p>Nước không khai báo trong cấu hình dùng thị trường mặc định ({@code app.crm.default-country}, lịch gốc
 * {@code app.crm.zone/workday/holidays}). Nhờ vậy khách ở nước chưa cấu hình vẫn có hạn hợp lý thay vì lỗi.</p>
 *
 * <p>Ngoài yml, admin khai thị trường ở màn Thị trường (bảng {@code crm_markets}); {@link #applyOverrides} nạp các dòng đó
 * và dòng DB thay hẳn mục yml của nước ấy. Nước MẶC ĐỊNH luôn lấy từ yml: lịch của nó được bean
 * {@code crmBusinessCalendar} giữ lại ở nhiều nơi, nên đổi lúc đang chạy sẽ không đến được các nơi đó.</p>
 */
public class CrmMarkets {

    /**
     * Nước áp dụng GDPR theo mặc định: 27 nước EU, 3 nước EEA (IS, LI, NO) và GB (UK GDPR). Cấu hình
     * {@code app.crm.markets.<CC>.gdpr} ghi đè từng nước.
     */
    static final Set<String> DEFAULT_GDPR_COUNTRIES = Set.of(
            "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE", "IT", "LV", "LT", "LU", "MT",
            "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE", "IS", "LI", "NO", "GB");

    /** Thị trường đã dựng xong: lịch kèm các thông số nghiệp vụ. */
    public record Market(String country, CrmBusinessCalendar calendar, String senderName, String senderEmail, int slaHours,
                         CrmProperties.QuoteEntity quoteEntity, String locale, boolean gdpr, boolean configured) {
    }

    /**
     * Một thị trường do admin khai báo ở màn Thị trường. Dòng DB đầy đủ, thay hẳn mục yml của cùng nước (không trộn từng
     * trường: người sửa thấy đúng những gì đang chạy).
     */
    public record Override(String country, String zone, String workStart, String workEnd, Set<DayOfWeek> workdays,
                           List<String> holidays, int slaHours, String locale, String senderName, String senderEmail,
                           CrmProperties.QuoteEntity quoteEntity, Boolean gdpr) {
    }

    private final String defaultCountry;
    private final Clock clock;
    /** Thị trường từ yml: nền để dựng lại mỗi lần nạp override. */
    private final Map<String, Market> ymlMarkets = new LinkedHashMap<>();
    /** Bản đang dùng. Thay nguyên cả map (không sửa tại chỗ) để luồng đang đọc không thấy trạng thái nửa vời. */
    private volatile Map<String, Market> markets;
    private final Map<String, List<String>> regions = new LinkedHashMap<>();

    public CrmMarkets(CrmProperties properties, Clock clock) {
        this.clock = clock;
        this.defaultCountry = normalize(properties.defaultCountry());
        if (defaultCountry == null) {
            throw new IllegalStateException("app.crm.default-country phải là mã ISO-2, ví dụ VN");
        }
        // Nước mặc định luôn có, kể cả khi không khai báo: lấy lịch gốc.
        ymlMarkets.put(defaultCountry, build(defaultCountry, properties.markets().get(defaultCountry), properties, clock, true));
        properties.markets().forEach((code, cfg) -> {
            String cc = normalize(code);
            if (cc == null) {
                throw new IllegalStateException("app.crm.markets." + code + ": khoá phải là mã ISO-2");
            }
            if (!cc.equals(defaultCountry)) {
                ymlMarkets.put(cc, build(cc, cfg, properties, clock, true));
            }
        });
        this.markets = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(ymlMarkets));
        properties.regions().forEach((region, countries) -> {
            List<String> codes = new ArrayList<>();
            for (String c : countries) {
                String cc = normalize(c);
                if (cc == null) {
                    throw new IllegalStateException("app.crm.regions." + region + ": '" + c + "' không phải mã ISO-2");
                }
                codes.add(cc);
            }
            regions.put(region.toUpperCase(Locale.ROOT), List.copyOf(codes));
        });
    }

    /**
     * Nạp các thị trường admin khai báo ở màn Thị trường. Gọi lúc khởi động và sau mỗi lần lưu hoặc xoá. Nước mặc định bị
     * bỏ qua (xem mô tả class). Dòng hỏng (múi giờ, giờ, ngày sai) cũng bị bỏ qua và dùng mục yml của nước đó, để một dòng
     * lỗi không làm cả CRM mất lịch; màn Thị trường kiểm dữ liệu trước khi lưu nên dòng hỏng chỉ xảy ra khi sửa tay DB.
     *
     * @return các nước bị bỏ qua vì dòng hỏng (để ghi log)
     */
    public synchronized List<String> applyOverrides(java.util.Collection<Override> rows) {
        Map<String, Market> next = new LinkedHashMap<>(ymlMarkets);
        List<String> skipped = new ArrayList<>();
        for (Override row : rows) {
            String cc = normalize(row.country());
            if (cc == null || cc.equals(defaultCountry)) continue;
            try {
                next.put(cc, buildOverride(cc, row));
            } catch (RuntimeException broken) {
                skipped.add(cc);
            }
        }
        this.markets = java.util.Collections.unmodifiableMap(next);
        return skipped;
    }

    private Market buildOverride(String cc, Override row) {
        CrmBusinessCalendar calendar = new CrmBusinessCalendar(ZoneId.of(row.zone()), LocalTime.parse(row.workStart()),
                LocalTime.parse(row.workEnd()), parseDates(row.holidays()),
                row.workdays() == null || row.workdays().isEmpty() ? CrmBusinessCalendar.MON_TO_FRI : row.workdays(), clock);
        boolean gdpr = row.gdpr() != null ? row.gdpr() : DEFAULT_GDPR_COUNTRIES.contains(cc);
        return new Market(cc, calendar, row.senderName(), row.senderEmail(), row.slaHours() > 0 ? row.slaHours() : 6,
                row.quoteEntity(), row.locale(), gdpr, true);
    }

    /** Thị trường đang khai trong yml (chưa tính dòng DB). Màn Thị trường dùng để biết nước nào do yml quản. */
    public boolean isYmlMarket(String country) {
        String cc = normalize(country);
        return cc != null && ymlMarkets.containsKey(cc);
    }

    private static Market build(String cc, CrmProperties.Market cfg, CrmProperties base, Clock clock, boolean configured) {
        String zone = cfg != null && notBlank(cfg.zone()) ? cfg.zone() : base.zone();
        CrmProperties.Workday workday = cfg != null && cfg.workday() != null ? cfg.workday() : base.workday();
        // Ngày nghỉ gốc (app.crm.holidays) là của nước mặc định. Nước khác không khai báo thì KHÔNG có ngày nghỉ riêng: thừa
        // hưởng Tết Việt Nam làm hạn SLA của khách Singapore lệch.
        boolean isDefault = cc.equals(base.defaultCountry() == null ? null : base.defaultCountry().trim().toUpperCase(java.util.Locale.ROOT));
        List<String> holidays = cfg != null && cfg.holidays() != null && !cfg.holidays().isEmpty() ? cfg.holidays()
                : isDefault ? base.holidays() : List.of();
        CrmBusinessCalendar calendar = new CrmBusinessCalendar(ZoneId.of(zone), LocalTime.parse(workday.start()),
                LocalTime.parse(workday.end()), parseDates(holidays), clock);
        boolean gdpr = cfg != null && cfg.gdpr() != null ? cfg.gdpr() : DEFAULT_GDPR_COUNTRIES.contains(cc);
        int sla = cfg != null && cfg.slaHours() > 0 ? cfg.slaHours() : 6;
        return new Market(cc, calendar, cfg == null ? null : cfg.senderName(), cfg == null ? null : cfg.senderEmail(), sla,
                cfg == null ? null : cfg.quoteEntity(), cfg == null ? null : cfg.locale(), gdpr, configured && cfg != null);
    }

    private static Set<LocalDate> parseDates(List<String> dates) {
        Set<LocalDate> out = new TreeSet<>();
        for (String d : dates) {
            if (notBlank(d)) out.add(LocalDate.parse(d.trim()));
        }
        return out;
    }

    /**
     * Thị trường của một nước. Nước null, rỗng hoặc chưa khai báo trả về thị trường mặc định (nhưng {@code gdpr} vẫn
     * theo nước thật: khách ở Đức chưa cấu hình vẫn phải được đối xử như khách GDPR).
     */
    public Market forCountry(String country) {
        // Một lần đọc: applyOverrides có thể thay cả map giữa hai lần tra.
        Map<String, Market> snapshot = markets;
        String cc = normalize(country);
        if (cc == null) return snapshot.get(defaultCountry);
        Market m = snapshot.get(cc);
        if (m != null) return m;
        Market fallback = snapshot.get(defaultCountry);
        return new Market(cc, fallback.calendar(), fallback.senderName(), fallback.senderEmail(), fallback.slaHours(),
                fallback.quoteEntity(), fallback.locale(), DEFAULT_GDPR_COUNTRIES.contains(cc), false);
    }

    public CrmBusinessCalendar calendarFor(String country) {
        return forCountry(country).calendar();
    }

    /** Nước áp dụng GDPR (không bao giờ backfill GRANTED, bắt buộc cơ sở pháp lý, có xoá/xuất dữ liệu). */
    public boolean isGdpr(String country) {
        return forCountry(country).gdpr();
    }

    /**
     * Mọi nước GDPR: danh sách mặc định, bỏ nước cấu hình {@code gdpr=false}, thêm nước cấu hình {@code gdpr=true}. Dùng để
     * dựng điều kiện truy vấn ("khách ở nước GDPR phải có căn cứ đồng ý").
     */
    public Set<String> gdprCountries() {
        Set<String> out = new TreeSet<>(DEFAULT_GDPR_COUNTRIES);
        markets.values().forEach(m -> {
            if (m.configured()) {
                if (m.gdpr()) out.add(m.country());
                else out.remove(m.country());
            }
        });
        return out;
    }

    public String defaultCountry() {
        return defaultCountry;
    }

    public CrmBusinessCalendar defaultCalendar() {
        return markets.get(defaultCountry).calendar();
    }

    /** Các nước có khai báo thị trường (gồm nước mặc định), theo thứ tự cấu hình. */
    public List<Market> configuredMarkets() {
        return List.copyOf(markets.values());
    }

    /** Khu vực → nước. Rỗng nếu chưa khai báo {@code app.crm.regions}. */
    public Map<String, List<String>> regions() {
        return Map.copyOf(regions);
    }

    /** Nước của một khu vực; rỗng nếu khu vực không tồn tại. */
    public List<String> countriesOfRegion(String region) {
        return region == null ? List.of() : regions.getOrDefault(region.toUpperCase(Locale.ROOT), List.of());
    }

    /**
     * Chuẩn hoá mã nước về ISO-2 chữ hoa; null nếu không phải mã ISO-2 hợp lệ. Chỉ nhận mã, không đoán từ tên nước: tên
     * nước ("Vietnam") do {@link CrmCountries} xử lý ở chỗ nhập liệu.
     */
    static String normalize(String code) {
        if (code == null) return null;
        String cc = code.trim().toUpperCase(Locale.ROOT);
        return cc.length() == 2 && Set.of(Locale.getISOCountries()).contains(cc) ? cc : null;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
