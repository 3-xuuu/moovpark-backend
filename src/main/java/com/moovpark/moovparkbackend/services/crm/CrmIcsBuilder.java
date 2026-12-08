package com.moovpark.moovparkbackend.services.crm;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Dựng file lịch {@code .ics} (RFC 5545) cho vé sự kiện, không dùng thư viện: một VEVENT là đủ và tự viết giữ được kiểm soát
 * hai chỗ hay hỏng.
 *
 * <ul>
 *   <li>Giờ luôn ghi UTC ({@code ...Z}). Không cần khối VTIMEZONE, và lịch của người xem tự đổi sang giờ máy họ.</li>
 *   <li>Mỗi dòng gập ở 75 octet UTF-8, dòng tiếp bắt đầu bằng một dấu cách; không cắt giữa một ký tự nhiều byte. Dòng quá dài
 *       làm Outlook cũ bỏ cả sự kiện.</li>
 * </ul>
 *
 * <p>WHY {@code METHOD:PUBLISH} thay vì {@code REQUEST}: REQUEST khiến Outlook/Gmail coi đây là lời mời họp cần phản hồi và
 * gửi thư trả lời về địa chỉ người gửi; ở đây chỉ cần "thêm vào lịch".</p>
 */
final class CrmIcsBuilder {

    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final int FOLD_OCTETS = 75;

    private CrmIcsBuilder() {
    }

    /**
     * @param uid         định danh ổn định của sự kiện trong lịch (gửi lại thư không tạo bản sao)
     * @param description mô tả nhiều dòng, có thể null
     * @param end         null thì lấy một giờ sau giờ bắt đầu
     */
    static byte[] build(String uid, String title, String description, String location, OffsetDateTime start, OffsetDateTime end,
                        String url, OffsetDateTime stamp) {
        OffsetDateTime finish = end != null ? end : start.plusHours(1);
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:-//MoovPark//CRM Forms//EN");
        line(sb, "CALSCALE:GREGORIAN");
        line(sb, "METHOD:PUBLISH");
        line(sb, "BEGIN:VEVENT");
        line(sb, "UID:" + uid);
        line(sb, "DTSTAMP:" + utc(stamp));
        line(sb, "DTSTART:" + utc(start));
        line(sb, "DTEND:" + utc(finish));
        line(sb, "SEQUENCE:0");
        line(sb, "SUMMARY:" + escape(title));
        if (description != null && !description.isBlank()) line(sb, "DESCRIPTION:" + escape(description));
        if (location != null && !location.isBlank()) line(sb, "LOCATION:" + escape(location));
        if (url != null && !url.isBlank()) line(sb, "URL:" + url.replace("\r", "").replace("\n", ""));
        line(sb, "END:VEVENT");
        line(sb, "END:VCALENDAR");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Link "thêm vào Google Calendar" (mở trang soạn sự kiện có điền sẵn). */
    static String googleCalendarUrl(String title, String details, String location, OffsetDateTime start, OffsetDateTime end) {
        OffsetDateTime finish = end != null ? end : start.plusHours(1);
        StringBuilder sb = new StringBuilder("https://calendar.google.com/calendar/render?action=TEMPLATE");
        sb.append("&text=").append(enc(title));
        sb.append("&dates=").append(utc(start)).append('/').append(utc(finish));
        if (details != null && !details.isBlank()) sb.append("&details=").append(enc(details));
        if (location != null && !location.isBlank()) sb.append("&location=").append(enc(location));
        return sb.toString();
    }

    static String utc(OffsetDateTime t) {
        return t.withOffsetSameInstant(ZoneOffset.UTC).format(UTC);
    }

    /** Escape văn bản theo RFC 5545 mục 3.3.11: dấu gạch ngược, chấm phẩy, phẩy và xuống dòng. */
    static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r\n", "\\n").replace("\n", "\\n")
                .replace("\r", "\\n");
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    /** Ghi một dòng nội dung, gập ở 75 octet, kết thúc CRLF. */
    private static void line(StringBuilder out, String content) {
        int octets = 0;
        StringBuilder cur = new StringBuilder();
        // Dòng tiếp bắt đầu bằng một dấu cách (đã tính 1 octet), nên mỗi dòng vẫn tối đa 75 octet.
        int limit = FOLD_OCTETS;
        for (int i = 0; i < content.length(); ) {
            int cp = content.codePointAt(i);
            int len = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
            if (octets + len > limit) {
                out.append(cur).append("\r\n");
                cur.setLength(0);
                cur.append(' ');
                octets = 1;
                limit = FOLD_OCTETS;
            }
            cur.appendCodePoint(cp);
            octets += len;
            i += Character.charCount(cp);
        }
        out.append(cur).append("\r\n");
    }
}
