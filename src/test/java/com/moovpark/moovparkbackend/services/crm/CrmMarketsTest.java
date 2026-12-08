package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Thị trường theo nước: lịch riêng từng nước, nước chưa khai báo dùng lịch gốc, cờ GDPR, khu vực. */
class CrmMarketsTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-02T00:00:00Z"), ZoneId.of("UTC"));

    private static CrmProperties props(String defaultCountry, Map<String, List<String>> regions, Map<String, CrmProperties.Market> markets) {
        return new CrmProperties("Asia/Ho_Chi_Minh", new CrmProperties.Workday("08:00", "17:30"), List.of("2026-11-02"),
                new CrmProperties.Campaign(40, null, List.of(150)), new CrmProperties.Meta(List.of(), List.of(), 10, false, null, null),
                CrmProperties.whatsAppOff(), defaultCountry, regions, markets);
    }

    private static CrmProperties.Market market(String zone, CrmProperties.Workday workday, List<String> holidays, Boolean gdpr, int sla) {
        return new CrmProperties.Market(zone, workday, holidays, null, null, sla, null, "en", gdpr);
    }

    @Test
    @DisplayName("Nước mặc định luôn có và dùng lịch gốc; nước khai báo dùng múi giờ, giờ làm và ngày lễ riêng")
    void eachCountryHasItsOwnCalendar() {
        var markets = new CrmMarkets(props("VN", Map.of(), Map.of("SG", market("Asia/Singapore",
                new CrmProperties.Workday("09:00", "18:00"), List.of("2026-11-03"), null, 4))), CLOCK);

        assertEquals("Asia/Ho_Chi_Minh", markets.calendarFor("VN").zone().getId());
        assertEquals("Asia/Singapore", markets.calendarFor("sg").zone().getId(), "không phân biệt hoa thường");
        assertEquals(4, markets.forCountry("SG").slaHours());
        assertEquals(6, markets.forCountry("VN").slaHours(), "mặc định 6 giờ làm việc");
        // Ngày lễ riêng: 2/11 nghỉ ở VN (lịch gốc), 3/11 nghỉ ở SG.
        assertFalse(markets.calendarFor("VN").isWorkday(java.time.LocalDate.of(2026, 11, 2)));
        assertTrue(markets.calendarFor("SG").isWorkday(java.time.LocalDate.of(2026, 11, 2)), "SG không thừa hưởng ngày lễ của VN khi tự khai báo lịch");
    }

    @Test
    @DisplayName("applyOverrides: dòng DB thay mục yml; nước mặc định bị bỏ qua; dòng hỏng bị bỏ qua và báo lại; nạp lại thay cả bộ")
    void overridesReplaceYmlAndSkipDefaultAndBrokenRows() {
        var markets = new CrmMarkets(props("VN", Map.of(), Map.of("SG", market("Asia/Singapore",
                new CrmProperties.Workday("09:00", "18:00"), List.of(), null, 6))), CLOCK);

        var london = new CrmMarkets.Override("GB", "Europe/London", "09:00", "17:30", java.util.EnumSet.range(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.FRIDAY),
                List.of("2026-12-25"), 3, "en", null, null, null, null);
        var sgReplacement = new CrmMarkets.Override("SG", "Asia/Singapore", "10:00", "19:00", java.util.Set.of(java.time.DayOfWeek.SUNDAY),
                List.of(), 8, "en", null, null, null, null);
        var tryDefault = new CrmMarkets.Override("VN", "UTC", "01:00", "02:00", java.util.Set.of(java.time.DayOfWeek.MONDAY),
                List.of(), 1, "vi", null, null, null, null);
        var broken = new CrmMarkets.Override("FR", "Nowhere/Land", "09:00", "17:30", java.util.Set.of(java.time.DayOfWeek.MONDAY),
                List.of(), 6, "fr", null, null, null, null);

        List<String> skipped = markets.applyOverrides(List.of(london, sgReplacement, tryDefault, broken));

        assertEquals(List.of("FR"), skipped, "chỉ dòng hỏng được báo lại");
        assertEquals("Europe/London", markets.calendarFor("GB").zone().getId());
        assertTrue(markets.forCountry("GB").configured());
        assertEquals(3, markets.forCountry("GB").slaHours());
        assertTrue(markets.isGdpr("GB"), "GB vẫn theo danh sách GDPR mặc định khi dòng không khai gdpr");
        // SG: dòng DB thay hẳn mục yml (giờ, SLA, tuần làm việc).
        assertEquals(java.time.LocalTime.of(10, 0), markets.calendarFor("SG").workStart());
        assertEquals(8, markets.forCountry("SG").slaHours());
        assertTrue(markets.calendarFor("SG").isWorkday(java.time.LocalDate.of(2026, 11, 8)), "2026-11-08 là Chủ nhật");
        assertFalse(markets.calendarFor("SG").isWorkday(java.time.LocalDate.of(2026, 11, 9)), "thứ Hai nghỉ theo dòng DB");
        // Nước mặc định không đổi được bằng override.
        assertEquals("Asia/Ho_Chi_Minh", markets.calendarFor("VN").zone().getId());
        assertFalse(markets.forCountry("FR").configured(), "dòng hỏng: dùng mặc định");

        // Nạp lại bộ rỗng: về đúng yml.
        markets.applyOverrides(List.of());
        assertFalse(markets.forCountry("GB").configured());
        assertEquals(java.time.LocalTime.of(9, 0), markets.calendarFor("SG").workStart(), "SG về mục yml");
        assertTrue(markets.isYmlMarket("SG"));
        assertFalse(markets.isYmlMarket("GB"));
    }

    @Test
    @DisplayName("Nước chưa khai báo dùng lịch của nước mặc định, nhưng cờ GDPR vẫn theo nước thật")
    void unknownCountryFallsBackButKeepsGdpr() {
        var markets = new CrmMarkets(props("VN", Map.of(), Map.of()), CLOCK);

        assertEquals("Asia/Ho_Chi_Minh", markets.calendarFor("DE").zone().getId());
        assertEquals("Asia/Ho_Chi_Minh", markets.calendarFor(null).zone().getId());
        assertTrue(markets.isGdpr("DE"), "khách ở Đức luôn là GDPR dù chưa cấu hình thị trường");
        assertTrue(markets.isGdpr("gb"));
        assertFalse(markets.isGdpr("VN"));
        assertFalse(markets.isGdpr(null));
    }

    @Test
    @DisplayName("Cấu hình gdpr ghi đè danh sách mặc định, và gdprCountries phản ánh đúng")
    void gdprOverridesApply() {
        var markets = new CrmMarkets(props("VN", Map.of(), Map.of(
                "GB", market(null, null, null, false, 6),
                "CH", market(null, null, null, true, 6))), CLOCK);

        assertFalse(markets.isGdpr("GB"));
        assertTrue(markets.isGdpr("CH"));
        assertFalse(markets.gdprCountries().contains("GB"));
        assertTrue(markets.gdprCountries().contains("CH"));
        assertTrue(markets.gdprCountries().contains("DE"));
    }

    @Test
    @DisplayName("Khu vực → nước; tên khu vực không phân biệt hoa thường; khu vực lạ trả rỗng")
    void regionsMapToCountries() {
        var markets = new CrmMarkets(props("VN", Map.of("APAC", List.of("vn", "SG")), Map.of()), CLOCK);

        assertEquals(List.of("VN", "SG"), markets.countriesOfRegion("apac"));
        assertEquals(List.of(), markets.countriesOfRegion("MARS"));
    }

    @Test
    @DisplayName("Mã nước sai trong cấu hình làm app dừng ngay lúc khởi động, kèm tên khoá")
    void invalidCodesFailFast() {
        assertThrows(IllegalStateException.class, () -> new CrmMarkets(props("VNM", Map.of(), Map.of()), CLOCK));
        assertThrows(IllegalStateException.class, () -> new CrmMarkets(props("VN", Map.of(), Map.of("XX", market(null, null, null, null, 6))), CLOCK));
        assertThrows(IllegalStateException.class, () -> new CrmMarkets(props("VN", Map.of("EU", List.of("Germany")), Map.of()), CLOCK));
    }

    @Test
    @DisplayName("Nước khác nước mặc định không thừa hưởng ngày nghỉ gốc (Tết VN) khi không tự khai báo ngày nghỉ")
    void otherCountriesDoNotInheritDefaultHolidays() {
        var markets = new CrmMarkets(props("VN", Map.of(), Map.of("SG", market("Asia/Singapore",
                new CrmProperties.Workday("09:00", "18:00"), null, null, 6))), CLOCK);

        assertFalse(markets.calendarFor("VN").isWorkday(java.time.LocalDate.of(2026, 11, 2)), "VN có ngày nghỉ gốc 2/11");
        assertTrue(markets.calendarFor("SG").isWorkday(java.time.LocalDate.of(2026, 11, 2)), "SG không có ngày nghỉ này");
    }
}
