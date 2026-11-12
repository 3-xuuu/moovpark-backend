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
