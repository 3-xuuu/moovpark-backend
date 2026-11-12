package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Trần gửi chiến dịch: mức nhỏ hơn của "mỗi phút" và "mỗi ngày", và bảng warm-up theo số ngày. */
class CrmCampaignThrottleTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final TimeZone ORIGINAL_ZONE = TimeZone.getDefault();
    private static final List<Integer> CAPS = List.of(150, 250, 400, 700, 1000, 1500, 2000);

    private final CrmMessageRepository messages = mock(CrmMessageRepository.class);
    private final CrmBusinessCalendar calendar = new CrmBusinessCalendar(VN, LocalTime.of(8, 0), LocalTime.of(17, 30),
            Set.of(), Clock.fixed(Instant.parse("2026-10-31T03:00:00Z"), ZoneId.of("UTC")));

    @AfterEach
    void restoreZone() {
        TimeZone.setDefault(ORIGINAL_ZONE);
    }

    private CrmCampaignThrottle throttle(int perMinute, String warmupStart) {
        var campaign = new CrmProperties.Campaign(perMinute, warmupStart, CAPS);
        var props = new CrmProperties("Asia/Ho_Chi_Minh", new CrmProperties.Workday("08:00", "17:30"), List.of(), campaign,
                new CrmProperties.Meta(List.of(), List.of(), 10, false, null, null), CrmProperties.whatsAppOff(),
                "VN", java.util.Map.of(), java.util.Map.of());
        return new CrmCampaignThrottle(messages, calendar, props);
    }

    private void sent(LocalDateTime now, long lastMinute, long today) {
        when(messages.countCampaignMailSince(eq(now.minusMinutes(1)), any())).thenReturn(lastMinute);
        when(messages.countCampaignMailSince(eq(calendar.startOfDay(calendar.dateOf(now))), any())).thenReturn(today);
    }

    @Test
    @DisplayName("Trần mỗi phút là mức chặn khi mới gửi ít trong ngày")
    void perMinuteBinds() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        LocalDateTime now = LocalDateTime.of(2026, 10, 31, 3, 0);
        sent(now, 30, 100);

        assertEquals(10, throttle(40, "2026-10-31").allowance(now));
    }

    @Test
    @DisplayName("Trần mỗi ngày là mức chặn khi đã gần hết hạn mức ngày, dù phút này còn trống")
    void dailyBinds() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        LocalDateTime now = LocalDateTime.of(2026, 10, 31, 3, 0);
        sent(now, 0, 145);

        assertEquals(5, throttle(40, "2026-10-31").allowance(now), "ngày đầu warm-up: 150/ngày");
    }

    @Test
    @DisplayName("Không bao giờ âm: đã vượt trần thì trả 0")
    void neverNegative() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        LocalDateTime now = LocalDateTime.of(2026, 10, 31, 3, 0);
        sent(now, 55, 999);

        assertEquals(0, throttle(40, "2026-10-31").allowance(now));
    }

    @Test
    @DisplayName("Hạn mức ngày tính theo ngày Việt Nam: 01:00 sáng Việt Nam trên máy chủ UTC đã sang ngày mới")
    void dailyCountStartsAtVietnamMidnight() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        // 18:00 UTC ngày 30 = 01:00 ngày 31 ở Việt Nam. Mốc đầu ngày phải là 17:00 UTC ngày 30, không phải 00:00 UTC.
        LocalDateTime now = LocalDateTime.of(2026, 10, 30, 18, 0);
        when(messages.countCampaignMailSince(eq(now.minusMinutes(1)), any())).thenReturn(0L);
        when(messages.countCampaignMailSince(eq(LocalDateTime.of(2026, 10, 30, 17, 0)), any())).thenReturn(150L);
        when(messages.countCampaignMailSince(eq(LocalDateTime.of(2026, 10, 30, 0, 0)), any())).thenReturn(0L);

        assertEquals(0, throttle(40, "2026-10-31").allowance(now),
                "150 thư đã gửi từ 00:00 giờ Việt Nam, hạn mức ngày đầu đã hết");
    }

    @Test
    @DisplayName("Bảng warm-up: ngày 0 = 150, ngày 3 = 700, qua hết bảng giữ 2000, trước ngày bắt đầu = 150")
    void warmupSchedule() {
        CrmCampaignThrottle t = throttle(40, "2026-10-28");

        assertEquals(150, t.dailyCap(LocalDate.of(2026, 10, 28)));
        assertEquals(250, t.dailyCap(LocalDate.of(2026, 10, 29)));
        assertEquals(700, t.dailyCap(LocalDate.of(2026, 10, 31)));
        assertEquals(2000, t.dailyCap(LocalDate.of(2026, 11, 3)));
        assertEquals(2000, t.dailyCap(LocalDate.of(2027, 3, 1)));
        assertEquals(150, t.dailyCap(LocalDate.of(2026, 10, 1)), "ngày bắt đầu đặt ở tương lai");
    }

    @Test
    @DisplayName("Chưa đặt warm-up-start: giữ mức thấp nhất mọi ngày")
    void withoutWarmupStartStaysAtLowestCap() {
        CrmCampaignThrottle t = throttle(40, "");

        assertEquals(150, t.dailyCap(LocalDate.of(2026, 10, 31)));
        assertEquals(150, t.dailyCap(LocalDate.of(2027, 10, 31)));
    }
}
