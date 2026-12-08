package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.crm.CrmMarketSettingsService.MarketRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Màn Thị trường (Phase G2): admin khai lịch, SLA, người gửi, pháp nhân từng nước và CRM dùng ngay mà không deploy lại.
 *
 * <p>Dùng NZ và AE vì không lớp test nào khác dùng hai nước này, còn {@link CrmMarkets} là bean dùng chung giữa các lớp
 * test cùng cấu hình. Dọn dòng DB và nạp lại sau mỗi ca để không để lại trạng thái.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmMarketSettingsIT extends CrmScopeTestSupport {

    @Autowired CrmMarketSettingsService service;
    @Autowired CrmMarkets markets;

    private Integer admin() {
        User u = user("Admin thị trường " + uid(), UserRole.SYSTEM_ADMIN);
        return u.getId();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM crm_markets WHERE country IN ('NZ', 'AE')");
        service.reload();
    }

    private static MarketRequest london(String country) {
        return new MarketRequest("Pacific/Auckland", "09:00", "17:30", List.of("MON", "TUE", "WED", "THU", "FRI"),
                List.of("2026-12-25", "2026-12-26"), 4, "en", "MoovPark NZ", "nz@moovpark.com",
                "MoovPark NZ Ltd", "1 Queen St, Auckland", "NZBN-123", null);
    }

    @Test
    @DisplayName("Node khác đổi bảng thị trường: lượt kiểm định kỳ nạp lại, và không nạp khi bảng không đổi")
    void otherNodeChangeIsPickedUp() {
        service.save("nz", london("NZ"), admin());
        assertEquals(4, markets.forCountry("NZ").slaHours());

        // Mô phỏng node khác: sửa thẳng DB, bộ nhớ node này chưa biết.
        jdbc.update("UPDATE crm_markets SET sla_hours = 9, updated_at = now() + interval '1 second' WHERE country = 'NZ'");
        assertEquals(4, markets.forCountry("NZ").slaHours(), "chưa có lượt kiểm nào: vẫn là giá trị cũ");
        service.refreshIfChanged();
        assertEquals(9, markets.forCountry("NZ").slaHours());

        // Bảng không đổi thì lượt kiểm không đụng vào bộ nhớ.
        service.refreshIfChanged();
        assertEquals(9, markets.forCountry("NZ").slaHours());
    }

    @Test
    @DisplayName("Lưu thị trường mới: CRM dùng ngay múi giờ, giờ làm, ngày nghỉ, SLA, người gửi, pháp nhân; có nhật ký")
    void savedMarketIsUsedImmediately() {
        assertFalse(markets.forCountry("NZ").configured(), "trước khi khai, NZ dùng mặc định");
        Integer actor = admin();

        var saved = service.save("nz", london("NZ"), actor);

        assertEquals("NZ", saved.country());
        assertEquals("DB", saved.source());
        assertEquals(4, saved.slaHours());
        CrmMarkets.Market market = markets.forCountry("NZ");
        assertTrue(market.configured());
        assertEquals(ZoneId.of("Pacific/Auckland"), market.calendar().zone());
        assertEquals(LocalTime.of(9, 0), market.calendar().workStart());
        assertEquals(4, market.slaHours());
        assertEquals("nz@moovpark.com", market.senderEmail());
        assertEquals("MoovPark NZ Ltd", market.quoteEntity().name());
        assertFalse(market.calendar().isWorkday(LocalDate.of(2026, 12, 25)), "ngày nghỉ khai ở màn hình được tính");
        assertFalse(markets.isGdpr("NZ"), "NZ không thuộc danh sách GDPR mặc định");
        assertTrue(service.list().stream().anyMatch(v -> v.country().equals("NZ") && v.source().equals("DB")));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM crm_audit_events WHERE action = 'MARKET_CHANGED' AND actor_user_id = ? AND detail::text LIKE '%NZ%'",
                Integer.class, actor));
    }

    @Test
    @DisplayName("Sửa thị trường đã có thay hẳn giá trị cũ; tuần làm việc Chủ nhật đến thứ Năm tính đúng ngày làm việc")
    void updateReplacesAndWeekCanStartOnSunday() {
        Integer actor = admin();
        service.save("AE", london("AE"), actor);

        var request = new MarketRequest("Asia/Dubai", "08:00", "16:00", List.of("SUN", "MON", "TUE", "WED", "THU"),
                List.of(), 3, "en", null, null, null, null, null, null);
        service.save("AE", request, actor);

        var cal = markets.calendarFor("AE");
        assertEquals(ZoneId.of("Asia/Dubai"), cal.zone());
        assertEquals(3, markets.forCountry("AE").slaHours());
        assertEquals(null, markets.forCountry("AE").senderEmail(), "dòng mới thay hẳn dòng cũ, không giữ người gửi cũ");
        // 2026-12-06 là Chủ nhật, 2026-12-11 là thứ Sáu.
        assertTrue(cal.isWorkday(LocalDate.of(2026, 12, 6)));
        assertFalse(cal.isWorkday(LocalDate.of(2026, 12, 11)));
        assertFalse(cal.isWorkday(LocalDate.of(2026, 12, 12)), "thứ Bảy nghỉ");
        // Thứ Năm 15:00 giờ Dubai + 2 giờ làm việc: chỉ còn 1 giờ trong ngày, giờ còn lại sang Chủ nhật 08:00 → 09:00.
        Instant thursday15 = LocalDate.of(2026, 12, 10).atTime(15, 0).atZone(ZoneId.of("Asia/Dubai")).toInstant();
        Instant due = cal.plusWorkingTime(thursday15, java.time.Duration.ofHours(2));
        assertEquals(LocalDate.of(2026, 12, 13).atTime(9, 0).atZone(ZoneId.of("Asia/Dubai")).toInstant(), due);
        assertEquals(DayOfWeek.SUNDAY, due.atZone(ZoneId.of("Asia/Dubai")).getDayOfWeek());
    }

    @Test
    @DisplayName("Xoá thị trường: nước về mặc định; xoá lần hai hoặc xoá nước chưa khai báo 404")
    void removeReturnsToDefault() {
        Integer actor = admin();
        service.save("NZ", london("NZ"), actor);
        service.remove("NZ", actor);

        assertFalse(markets.forCountry("NZ").configured());
        assertEquals(markets.defaultCalendar().zone(), markets.calendarFor("NZ").zone());
        assertThrows(ResourceNotFoundException.class, () -> service.remove("NZ", actor));
        assertThrows(ResourceNotFoundException.class, () -> service.get("NZ"));
    }

    @Test
    @DisplayName("Kiểm dữ liệu: múi giờ, giờ, ngày làm việc, ngày nghỉ, SLA, ngôn ngữ, người gửi, mã nước; nước mặc định bị khoá")
    void invalidDataIsRejected() {
        Integer actor = admin();
        MarketRequest ok = london("NZ");

        assertCode("CRM_MARKET_ZONE_INVALID", () -> service.save("NZ", copy(ok, "Mars/Phobos", "09:00", "17:30", 4, "en", "nz@moovpark.com"), actor));
        assertCode("CRM_MARKET_HOURS_INVALID", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "9h", "17:30", 4, "en", "nz@moovpark.com"), actor));
        assertCode("CRM_MARKET_HOURS_INVALID", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "18:00", "09:00", 4, "en", "nz@moovpark.com"), actor));
        assertCode("CRM_MARKET_SLA_INVALID", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "09:00", "17:30", 0, "en", "nz@moovpark.com"), actor));
        assertCode("CRM_MARKET_SLA_INVALID", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "09:00", "17:30", 73, "en", "nz@moovpark.com"), actor));
        assertCode("CRM_MARKET_LOCALE_INVALID", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "09:00", "17:30", 4, "xx", "nz@moovpark.com"), actor));
        assertCode("CRM_MARKET_SENDER_INVALID", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "09:00", "17:30", 4, "en", "không-phải-email"), actor));
        assertCode("CRM_MARKET_SENDER_DOMAIN", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "09:00", "17:30", 4, "en", "boss@gmail.com"), actor));
        assertCode("CRM_MARKET_SENDER_DOMAIN", () -> service.save("NZ", copy(ok, "Pacific/Auckland", "09:00", "17:30", 4, "en", "x@evilmoovpark.com"), actor));
        assertCode("CRM_MARKET_WORKDAYS_INVALID", () -> service.save("NZ", new MarketRequest("Pacific/Auckland", "09:00", "17:30",
                List.of(), List.of(), 4, "en", null, null, null, null, null, null), actor));
        assertCode("CRM_MARKET_HOLIDAY_INVALID", () -> service.save("NZ", new MarketRequest("Pacific/Auckland", "09:00", "17:30",
                List.of("MON"), List.of("25/12/2026"), 4, "en", null, null, null, null, null, null), actor));
        assertCode("CRM_MARKET_COUNTRY_INVALID", () -> service.save("Vietnam", ok, actor));
        assertCode("CRM_MARKET_DEFAULT_LOCKED", () -> service.save(markets.defaultCountry(), ok, actor));
        assertCode("CRM_MARKET_DEFAULT_LOCKED", () -> service.remove(markets.defaultCountry(), actor));

        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_markets WHERE country = 'NZ'", Integer.class),
                "dữ liệu sai không được lưu một phần");
        assertTrue(markets.forCountry("NZ").calendar().zone().equals(markets.defaultCalendar().zone()));
    }

    @Test
    @DisplayName("Dòng DB hỏng (sửa tay) bị bỏ qua và nước đó dùng mặc định; các nước khác vẫn nạp được")
    void brokenRowIsSkippedWithoutBreakingOthers() {
        Integer actor = admin();
        service.save("AE", london("AE"), actor);
        jdbc.update("""
                INSERT INTO crm_markets (country, zone, workday_start, workday_end) VALUES ('NZ', 'Not/AZone', '09:00', '17:30')
                """);

        service.reload();

        assertTrue(markets.forCountry("AE").configured(), "dòng tốt vẫn nạp");
        assertFalse(markets.forCountry("NZ").configured(), "dòng hỏng bị bỏ qua");
    }

    private static MarketRequest copy(MarketRequest base, String zone, String start, String end, int sla, String locale, String sender) {
        return new MarketRequest(zone, start, end, base.workdays(), base.holidays(), sla, locale, base.senderName(), sender,
                base.quoteEntityName(), base.quoteEntityAddress(), base.quoteEntityTaxId(), base.gdpr());
    }

    private static void assertCode(String code, org.junit.jupiter.api.function.Executable call) {
        BusinessException e = assertThrows(BusinessException.class, call);
        assertEquals(code, e.getErrorCode());
    }
}
