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
}
