package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lịch của CRM: "hôm nay" là ngày nào, có đang trong giờ làm việc không.
 *
 * <p>WHY có class riêng: máy chủ có thể chạy ở UTC trong khi sales làm việc theo giờ Việt Nam. Nếu "hôm nay" tính theo
 * giờ máy chủ thì từ 00:00 đến 07:00 sáng Việt Nam hệ thống vẫn còn ở ngày hôm qua: trần gửi mỗi ngày, việc đến hạn và
 * báo cáo đều lệch. Mọi nơi cần khái niệm ngày/giờ làm việc của CRM phải hỏi class này.</p>
 *
 * <p>CRM lưu mốc thời gian bằng {@code LocalDateTime.now()} (giờ của máy chủ, không kèm múi giờ), nên các hàm trả
 * {@code LocalDateTime} ở đây đã đổi sang giờ máy chủ để so sánh được với cột trong DB.</p>
 */
public class CrmBusinessCalendar {

    private final ZoneId zone;
    private final LocalTime workStart;
    private final LocalTime workEnd;
    private final Set<LocalDate> holidays;
    private final Clock clock;

    public CrmBusinessCalendar(ZoneId zone, LocalTime workStart, LocalTime workEnd, Set<LocalDate> holidays, Clock clock) {
        this.zone = zone;
        this.workStart = workStart;
        this.workEnd = workEnd;
        this.holidays = Set.copyOf(holidays);
        this.clock = clock;
    }

    public static CrmBusinessCalendar from(CrmProperties properties, Clock clock) {
        return new CrmBusinessCalendar(
                ZoneId.of(properties.zone()),
                LocalTime.parse(properties.workday().start()),
                LocalTime.parse(properties.workday().end()),
                properties.holidays().stream().map(LocalDate::parse).collect(Collectors.toSet()),
                clock);
    }

    public ZoneId zone() {
        return zone;
    }

    /** Ngày hiện tại theo múi giờ CRM. */
    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    /** Ngày (theo múi giờ CRM) của một mốc thời gian lưu theo giờ máy chủ. */
    public LocalDate dateOf(LocalDateTime serverTime) {
        return serverTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(zone).toLocalDate();
    }

    /** 00:00 của {@code day} theo múi giờ CRM, đổi sang giờ máy chủ để so với cột thời gian trong DB. */
    public LocalDateTime startOfDay(LocalDate day) {
        return day.atStartOfDay(zone).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** Thứ 2 đến thứ 6 và không nằm trong danh sách ngày nghỉ. */
    public boolean isWorkday(LocalDate day) {
        DayOfWeek dow = day.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(day);
    }

    /** Trong ngày làm việc và trong khung giờ làm (đầu khung tính, cuối khung không tính). */
    public boolean isWorkingTime(Instant instant) {
        var local = instant.atZone(zone);
        LocalTime time = local.toLocalTime();
        return isWorkday(local.toLocalDate()) && !time.isBefore(workStart) && time.isBefore(workEnd);
    }
}
