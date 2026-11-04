package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lịch CRM phải đúng khi máy chủ chạy UTC lẫn khi chạy giờ Việt Nam: bug thật xảy ra ở khoảng 00:00-07:00 sáng Việt
 * Nam, lúc hai múi giờ nằm ở hai ngày khác nhau. Test đổi múi giờ mặc định của JVM rồi trả lại sau mỗi test.
 */
class CrmBusinessCalendarTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final TimeZone ORIGINAL_ZONE = TimeZone.getDefault();

    @AfterEach
    void restoreZone() {
        TimeZone.setDefault(ORIGINAL_ZONE);
    }

    private static CrmBusinessCalendar calendar(Instant now, LocalDate... holidays) {
        return new CrmBusinessCalendar(VN, LocalTime.of(8, 0), LocalTime.of(17, 30), Set.of(holidays),
                Clock.fixed(now, ZoneId.of("UTC")));
    }

    @Test
    @DisplayName("today(): 01:00 sáng Việt Nam đã là ngày mới dù đồng hồ UTC còn ở ngày cũ, và không phụ thuộc múi giờ máy chủ")
    void todayFollowsCrmZone() {
        Instant oneAmVietnam = Instant.parse("2026-10-30T18:00:00Z");
        for (String serverZone : new String[]{"UTC", "Asia/Ho_Chi_Minh", "America/Los_Angeles"}) {
            TimeZone.setDefault(TimeZone.getTimeZone(serverZone));
            assertEquals(LocalDate.of(2026, 10, 31), calendar(oneAmVietnam).today(), "máy chủ " + serverZone);
        }
    }

    @Test
    @DisplayName("startOfDay(): 00:00 Việt Nam đổi sang giờ máy chủ, để so với cột LocalDateTime trong DB")
    void startOfDayIsConvertedToServerTime() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-31T03:00:00Z"));
        LocalDate day = LocalDate.of(2026, 10, 31);

        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        assertEquals(LocalDateTime.of(2026, 10, 30, 17, 0), cal.startOfDay(day));

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        assertEquals(LocalDateTime.of(2026, 10, 31, 0, 0), cal.startOfDay(day));
    }

    @Test
    @DisplayName("dateOf(): mốc 20:00 giờ UTC ngày 30 đã thuộc ngày 31 của Việt Nam; cùng mốc đó theo giờ Việt Nam vẫn là ngày 30")
    void dateOfConvertsFromServerTime() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-31T03:00:00Z"));

        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        assertEquals(LocalDate.of(2026, 10, 31), cal.dateOf(LocalDateTime.of(2026, 10, 30, 20, 0)));

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        assertEquals(LocalDate.of(2026, 10, 30), cal.dateOf(LocalDateTime.of(2026, 10, 30, 20, 0)));
    }

    @Test
    @DisplayName("isWorkday(): thứ 7, chủ nhật và ngày nghỉ khai báo không phải ngày làm việc")
    void workdays() {
        LocalDate tet = LocalDate.of(2027, 2, 8); // thứ 2
        CrmBusinessCalendar cal = calendar(Instant.parse("2027-02-01T00:00:00Z"), tet);

        assertTrue(cal.isWorkday(LocalDate.of(2027, 2, 5)), "thứ 6");
        assertFalse(cal.isWorkday(LocalDate.of(2027, 2, 6)), "thứ 7");
        assertFalse(cal.isWorkday(LocalDate.of(2027, 2, 7)), "chủ nhật");
        assertFalse(cal.isWorkday(tet), "ngày nghỉ rơi vào thứ 2");
        assertTrue(cal.isWorkday(LocalDate.of(2027, 2, 9)), "thứ 3");
    }

    @Test
    @DisplayName("isWorkingTime(): tính đầu khung 08:00, không tính cuối khung 17:30, theo giờ Việt Nam")
    void workingHours() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"));

        assertFalse(cal.isWorkingTime(Instant.parse("2026-10-30T00:59:00Z")), "07:59 Việt Nam");
        assertTrue(cal.isWorkingTime(Instant.parse("2026-10-30T01:00:00Z")), "08:00 Việt Nam");
        assertTrue(cal.isWorkingTime(Instant.parse("2026-10-30T10:29:00Z")), "17:29 Việt Nam");
        assertFalse(cal.isWorkingTime(Instant.parse("2026-10-30T10:30:00Z")), "17:30 Việt Nam");
        assertFalse(cal.isWorkingTime(Instant.parse("2026-10-31T03:00:00Z")), "10:00 thứ 7 Việt Nam");
    }

    // ───────────── plusWorkingTime / workingTimeBetween (Phase A: hạn nhận lead và SLA) ─────────────

    private static Instant vn(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(VN).toInstant();
    }

    @Test
    @DisplayName("plusWorkingTime: 16:30 thứ 6 + 2 giờ → qua cuối tuần, 09:00 thứ 2")
    void plusWorkingTimeSkipsWeekend() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"));
        assertEquals(vn("2026-11-02T09:00:00"), cal.plusWorkingTime(vn("2026-10-30T16:30:00"), java.time.Duration.ofHours(2)));
    }

    @Test
    @DisplayName("plusWorkingTime: qua đêm, 17:00 + 1 giờ → 08:30 hôm sau")
    void plusWorkingTimeCrossesNight() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-11-02T00:00:00Z"));
        assertEquals(vn("2026-11-03T08:30:00"), cal.plusWorkingTime(vn("2026-11-02T17:00:00"), java.time.Duration.ofHours(1)));
    }

    @Test
    @DisplayName("plusWorkingTime: ngày lễ không tính (thứ 2 nghỉ thì 17:00 thứ 6 + 1 giờ → 08:30 thứ 3)")
    void plusWorkingTimeSkipsHoliday() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"), LocalDate.of(2026, 11, 2));
        assertEquals(vn("2026-11-03T08:30:00"), cal.plusWorkingTime(vn("2026-10-30T17:00:00"), java.time.Duration.ofHours(1)));
    }

    @Test
    @DisplayName("plusWorkingTime: bắt đầu ngoài giờ thì đồng hồ chạy từ đầu giờ làm kế tiếp, kể cả khi cộng 0")
    void plusWorkingTimeStartsAtNextWorkStart() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-31T00:00:00Z"));
        assertEquals(vn("2026-11-02T09:00:00"), cal.plusWorkingTime(vn("2026-10-31T10:00:00"), java.time.Duration.ofHours(1)), "thứ 7");
        assertEquals(vn("2026-11-02T08:00:00"), cal.plusWorkingTime(vn("2026-11-02T06:00:00"), java.time.Duration.ZERO), "trước giờ làm");
        assertEquals(vn("2026-11-02T10:00:00"), cal.plusWorkingTime(vn("2026-11-02T10:00:00"), java.time.Duration.ZERO), "trong giờ làm giữ nguyên");
    }

    @Test
    @DisplayName("plusWorkingTime: vừa hết giờ làm thì mốc là 17:30 hôm đó, không nhảy sang hôm sau")
    void plusWorkingTimeEndsExactlyAtClosing() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-11-02T00:00:00Z"));
        assertEquals(vn("2026-11-02T17:30:00"), cal.plusWorkingTime(vn("2026-11-02T16:30:00"), java.time.Duration.ofHours(1)));
    }

    @Test
    @DisplayName("Lịch Singapore là UTC+8: 18:15 giờ SG (10:15Z) đã hết giờ làm, trong khi ở Việt Nam mới 17:15")
    void singaporeCalendarUsesItsOwnZone() {
        CrmBusinessCalendar sg = new CrmBusinessCalendar(ZoneId.of("Asia/Singapore"), LocalTime.of(9, 0), LocalTime.of(18, 0),
                Set.of(), Clock.fixed(Instant.parse("2026-11-02T00:00:00Z"), ZoneId.of("UTC")));
        CrmBusinessCalendar vnCal = calendar(Instant.parse("2026-11-02T00:00:00Z"));
        Instant t = Instant.parse("2026-11-02T10:15:00Z");

        assertTrue(vnCal.isWorkingTime(t));
        assertFalse(sg.isWorkingTime(t));
        assertEquals(Instant.parse("2026-11-03T01:00:00Z"), sg.plusWorkingTime(t, java.time.Duration.ZERO), "09:00 SG hôm sau = 01:00Z");
    }

    @Test
    @DisplayName("workingTimeBetween: 16:00 thứ 6 → 09:00 thứ 2 = 1,5 giờ + 1 giờ; đảo chiều thì 0")
    void workingTimeBetweenIgnoresWeekend() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"));
        assertEquals(java.time.Duration.ofMinutes(150), cal.workingTimeBetween(vn("2026-10-30T16:00:00"), vn("2026-11-02T09:00:00")));
        assertEquals(java.time.Duration.ZERO, cal.workingTimeBetween(vn("2026-11-02T09:00:00"), vn("2026-10-30T16:00:00")));
        assertEquals(java.time.Duration.ofHours(1), cal.workingTimeBetween(vn("2026-11-02T08:00:00"), vn("2026-11-02T09:00:00")));
    }

    // ───────────── plusWorkingDays / nextWorkingDayStart (Phase 7a: độ trễ chuỗi) ─────────────

    @Test
    @DisplayName("plusWorkingDays: thứ 6 18:00, delay 0 → thứ 2 08:00")
    void plusWorkingDaysFridayEveningDelayZeroMovesToMonday() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"));

        assertEquals(vn("2026-11-02T08:00:00"), cal.plusWorkingDays(vn("2026-10-30T18:00:00"), 0));
        assertEquals(vn("2026-11-02T08:00:00"), cal.nextWorkingDayStart(vn("2026-10-30T18:00:00")));
    }

    @Test
    @DisplayName("plusWorkingDays: delay 1 từ thứ 6 18:00 → thứ 2; delay 2 → thứ 3")
    void plusWorkingDaysCountsOnlyWorkdays() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"));

        assertEquals(vn("2026-11-02T08:00:00"), cal.plusWorkingDays(vn("2026-10-30T18:00:00"), 1));
        assertEquals(vn("2026-11-03T08:00:00"), cal.plusWorkingDays(vn("2026-10-30T18:00:00"), 2));
    }

    @Test
    @DisplayName("plusWorkingDays: ngày lễ thứ 2 bị bỏ qua, thứ 6 18:00 + 0 → thứ 3 08:00")
    void plusWorkingDaysSkipsHoliday() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"), LocalDate.of(2026, 11, 2));

        assertEquals(vn("2026-11-03T08:00:00"), cal.plusWorkingDays(vn("2026-10-30T18:00:00"), 0));
    }

    @Test
    @DisplayName("plusWorkingDays: cuối năm, 31/12 18:00 + 0, nghỉ 1/1 và cuối tuần → thứ 2 4/1 08:00")
    void plusWorkingDaysYearEnd() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-12-31T00:00:00Z"), LocalDate.of(2027, 1, 1));

        assertEquals(vn("2027-01-04T08:00:00"), cal.plusWorkingDays(vn("2026-12-31T18:00:00"), 0));
    }

    @Test
    @DisplayName("plusWorkingDays: đổi giờ mùa hè ở Berlin vẫn giữ 08:00 giờ địa phương")
    void plusWorkingDaysKeepsLocalStartAcrossDst() {
        ZoneId berlin = ZoneId.of("Europe/Berlin");
        CrmBusinessCalendar cal = new CrmBusinessCalendar(berlin, LocalTime.of(8, 0), LocalTime.of(17, 30), Set.of(),
                Clock.fixed(Instant.parse("2026-03-27T00:00:00Z"), ZoneId.of("UTC")));
        Instant start = ZonedDateTime.of(LocalDateTime.of(2026, 3, 27, 18, 0), berlin).toInstant();

        ZonedDateTime result = cal.plusWorkingDays(start, 0).atZone(berlin);
        assertEquals(LocalDateTime.of(2026, 3, 30, 8, 0), result.toLocalDateTime());
        assertEquals("+02:00", result.getOffset().getId());
    }

    @Test
    @DisplayName("nextWorkingDayStart: trước giờ làm trong ngày làm việc thì giữ hôm nay 08:00")
    void nextWorkingDayStartBeforeWorkStaysSameDay() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-10-30T00:00:00Z"));

        assertEquals(vn("2026-10-30T08:00:00"), cal.nextWorkingDayStart(vn("2026-10-30T07:00:00")));
    }

    @Test
    @DisplayName("Delay > 0 trước 08:00 vẫn sang NGÀY KẾ: 07:59 + 1 = hôm sau 08:00, 08:00 + 1 cũng hôm sau")
    void plusWorkingDaysBeforeWorkStartMovesToNextDay() {
        CrmBusinessCalendar cal = calendar(Instant.parse("2026-11-02T00:00:00Z"));

        assertEquals(vn("2026-11-03T08:00:00"), cal.plusWorkingDays(vn("2026-11-02T07:59:00"), 1));
        assertEquals(vn("2026-11-03T08:00:00"), cal.plusWorkingDays(vn("2026-11-02T08:00:00"), 1));
    }
}
