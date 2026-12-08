package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrmIcsBuilderTest {

    private static final OffsetDateTime START = OffsetDateTime.of(2026, 12, 20, 18, 0, 0, 0, ZoneOffset.ofHours(7));

    private static String build(String title, String location) {
        return new String(CrmIcsBuilder.build("uid-1@moovpark.com", title, null, location, START, START.plusHours(2),
                "https://moovpark.com/f/x/t/abc", OffsetDateTime.of(2026, 12, 8, 1, 2, 3, 0, ZoneOffset.UTC)), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Giờ ghi UTC (18:00 +07 = 11:00Z), có METHOD:PUBLISH, dòng kết thúc CRLF")
    void utcAndStructure() {
        String ics = build("Webinar", "Hà Nội");
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n"));
        assertTrue(ics.contains("METHOD:PUBLISH\r\n"));
        assertTrue(ics.contains("DTSTART:20261220T110000Z\r\n"));
        assertTrue(ics.contains("DTEND:20261220T130000Z\r\n"));
        assertTrue(ics.contains("DTSTAMP:20261208T010203Z\r\n"));
        assertTrue(ics.contains("UID:uid-1@moovpark.com\r\n"));
        assertTrue(ics.endsWith("END:VEVENT\r\nEND:VCALENDAR\r\n"));
        assertFalse(ics.replace("\r\n", "").contains("\n"), "không có LF trần");
    }

    @Test
    @DisplayName("Không có giờ kết thúc thì lấy một giờ sau giờ bắt đầu")
    void defaultEnd() {
        String ics = new String(CrmIcsBuilder.build("u", "T", null, null, START, null, null, START), StandardCharsets.UTF_8);
        assertTrue(ics.contains("DTEND:20261220T120000Z\r\n"));
    }

    @Test
    @DisplayName("Escape dấu phẩy, chấm phẩy, gạch ngược, xuống dòng; không chèn được dòng lạ qua tiêu đề")
    void escaping() {
        assertEquals("a\\,b\\;c\\\\d\\ne", CrmIcsBuilder.escape("a,b;c\\d\ne"));
        String ics = build("Hack\r\nATTENDEE:mailto:evil@x.test", "Phòng 1, tầng 2");
        assertFalse(ics.contains("\r\nATTENDEE:"), "xuống dòng trong tiêu đề phải bị escape thành \\n");
        assertTrue(ics.contains("LOCATION:Phòng 1\\, tầng 2\r\n"));
    }

    @Test
    @DisplayName("Mọi dòng tối đa 75 octet UTF-8, dòng gập bắt đầu bằng dấu cách, không cắt giữa ký tự nhiều byte, gộp lại ra đúng nội dung")
    void folding() {
        String longTitle = "Hội thảo " + "Nhượng quyền thương hiệu giáo dục thể chất cho trẻ em ".repeat(6);
        String ics = build(longTitle, null);
        String unfolded = ics.replace("\r\n ", "");
        assertTrue(unfolded.contains("SUMMARY:" + longTitle.replace(",", "\\,")), "gập rồi gộp lại phải ra nguyên văn");
        for (String line : ics.split("\r\n")) {
            assertTrue(line.getBytes(StandardCharsets.UTF_8).length <= 75, "dòng quá 75 octet: " + line);
        }
        // Mọi dòng gập đều là chuỗi UTF-8 hợp lệ (không còn ký tự thay thế do cắt giữa byte).
        assertFalse(ics.contains("�"));
    }

    @Test
    @DisplayName("Link Google Calendar mã hoá tiêu đề và có khoảng giờ UTC")
    void googleLink() {
        String url = CrmIcsBuilder.googleCalendarUrl("A & B", null, "Hà Nội", START, START.plusHours(1));
        assertTrue(url.startsWith("https://calendar.google.com/calendar/render?action=TEMPLATE&text=A+%26+B"));
        assertTrue(url.contains("&dates=20261220T110000Z/20261220T120000Z"));
        assertTrue(url.contains("&location=H%C3%A0+N%E1%BB%99i"));
    }
}
