package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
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
    /** Các thứ làm việc trong tuần. Mặc định thứ 2 đến thứ 6; nước nghỉ thứ 6 và thứ 7 khai báo khác ở màn Thị trường. */
    private final Set<DayOfWeek> workdays;
    private final Clock clock;

    /** Tuần làm việc chuẩn: thứ 2 đến thứ 6. */
    public static final Set<DayOfWeek> MON_TO_FRI = Set.copyOf(java.util.EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));

    public CrmBusinessCalendar(ZoneId zone, LocalTime workStart, LocalTime workEnd, Set<LocalDate> holidays, Clock clock) {
        this(zone, workStart, workEnd, holidays, MON_TO_FRI, clock);
    }

    public CrmBusinessCalendar(ZoneId zone, LocalTime workStart, LocalTime workEnd, Set<LocalDate> holidays,
                               Set<DayOfWeek> workdays, Clock clock) {
        this.zone = zone;
        this.workStart = workStart;
        this.workEnd = workEnd;
        this.holidays = Set.copyOf(holidays);
        this.workdays = Set.copyOf(workdays);
        this.clock = clock;
    }

    /** Số ngày tối đa mà {@link #plusWorkingTime} và {@link #workingTimeBetween} chịu duyệt: chặn vòng lặp vô hạn khi cấu hình sai (không có ngày làm việc nào). */
    private static final int MAX_SCAN_DAYS = 3660;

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

    public LocalTime workStart() {
        return workStart;
    }

    public LocalTime workEnd() {
        return workEnd;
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

    /** Thứ của tuần làm việc (mặc định thứ 2 đến thứ 6) và không nằm trong danh sách ngày nghỉ. */
    public boolean isWorkday(LocalDate day) {
        return workdays.contains(day.getDayOfWeek()) && !holidays.contains(day);
    }

    /** Các thứ làm việc trong tuần. */
    public Set<DayOfWeek> workdays() {
        return workdays;
    }

    /** Ngày nghỉ riêng của lịch này, xếp tăng dần. */
    public java.util.List<LocalDate> holidays() {
        return holidays.stream().sorted().toList();
    }

    /** Trong ngày làm việc và trong khung giờ làm (đầu khung tính, cuối khung không tính). */
    public boolean isWorkingTime(Instant instant) {
        var local = instant.atZone(zone);
        LocalTime time = local.toLocalTime();
        return isWorkday(local.toLocalDate()) && !time.isBefore(workStart) && time.isBefore(workEnd);
    }

    /**
     * Mốc sau {@code amount} thời gian LÀM VIỆC kể từ {@code start}: đêm, cuối tuần và ngày lễ không tính. Dùng cho hạn nhận
     * lead và SLA ("trong 2 giờ làm việc"): tính theo giờ treo tường thì lead đến lúc 17:00 thứ 6 sẽ quá hạn trước cả khi
     * sales đi làm lại.
     *
     * <p>Nếu {@code start} ngoài giờ làm việc thì đồng hồ bắt đầu chạy từ đầu giờ làm kế tiếp, kể cả khi {@code amount}
     * bằng 0 (trả về đầu giờ làm kế tiếp).</p>
     */
    public Instant plusWorkingTime(Instant start, Duration amount) {
        if (amount.isNegative()) {
            throw new IllegalArgumentException("amount phải không âm: " + amount);
        }
        ZonedDateTime cursor = alignToWorkingTime(start.atZone(zone));
        Duration left = amount;
        for (int i = 0; i < MAX_SCAN_DAYS; i++) {
            ZonedDateTime dayEnd = at(cursor.toLocalDate(), workEnd);
            Duration room = Duration.between(cursor, dayEnd);
            if (left.compareTo(room) < 0) {
                return cursor.plus(left).toInstant();
            }
            left = left.minus(room);
            cursor = at(nextWorkday(cursor.toLocalDate()), workStart);
            if (left.isZero()) {
                // Vừa đúng hết giờ làm của ngày trước: mốc là cuối giờ làm đó, không phải đầu ngày sau.
                return dayEnd.toInstant();
            }
        }
        throw new IllegalStateException("Không tìm được ngày làm việc trong " + MAX_SCAN_DAYS + " ngày: kiểm tra giờ làm và ngày nghỉ");
    }

    /** Tổng thời gian làm việc giữa hai mốc; 0 nếu {@code to} không sau {@code from}. */
    public Duration workingTimeBetween(Instant from, Instant to) {
        if (!to.isAfter(from)) {
            return Duration.ZERO;
        }
        ZonedDateTime start = from.atZone(zone);
        ZonedDateTime end = to.atZone(zone);
        Duration total = Duration.ZERO;
        LocalDate day = start.toLocalDate();
        LocalDate lastDay = end.toLocalDate();
        for (int i = 0; i < MAX_SCAN_DAYS && !day.isAfter(lastDay); i++, day = day.plusDays(1)) {
            if (!isWorkday(day)) {
                continue;
            }
            ZonedDateTime windowStart = later(at(day, workStart), start);
            ZonedDateTime windowEnd = earlier(at(day, workEnd), end);
            if (windowEnd.isAfter(windowStart)) {
                total = total.plus(Duration.between(windowStart, windowEnd));
            }
        }
        return total;
    }

    /**
     * Đầu ngày làm việc KẾ TIẾP, tính cả hôm nay nếu còn trước giờ làm. Trong giờ làm hoặc sau giờ làm thì sang ngày
     * làm việc sau: dùng cho hạn "đầu ngày làm việc kế tiếp" của chuỗi và các bước chờ qua đêm.
     */
    public Instant nextWorkingDayStart(Instant start) {
        ZonedDateTime t = start.atZone(zone);
        LocalDate day = t.toLocalDate();
        if (isWorkday(day) && t.toLocalTime().isBefore(workStart)) {
            return at(day, workStart).toInstant();
        }
        return at(nextWorkday(day), workStart).toInstant();
    }

    /**
     * Mốc sau {@code days} ngày LÀM VIỆC. {@code days = 0} nghĩa là ngay nếu đang trong giờ làm, còn ngoài giờ/ngày
     * nghỉ thì đầu giờ làm kế tiếp. {@code days > 0} luôn tính từ NGÀY KẾ TIẾP: thứ 6 18:00 + 1 ngày = thứ 2 08:00;
     * thứ 2 07:59 + 1 ngày = thứ 3 08:00 (không phải hôm nay 08:00).
     */
    public Instant plusWorkingDays(Instant start, int days) {
        if (days < 0) {
            throw new IllegalArgumentException("days phải không âm: " + days);
        }
        ZonedDateTime t = start.atZone(zone);
        if (days == 0) {
            if (isWorkday(t.toLocalDate()) && !t.toLocalTime().isBefore(workStart) && t.toLocalTime().isBefore(workEnd)) {
                return start;
            }
            return nextWorkingDayStart(start);
        }
        LocalDate day = nextWorkday(t.toLocalDate());
        for (int i = 1; i < days; i++) {
            day = nextWorkday(day);
        }
        return at(day, workStart).toInstant();
    }

    /** Đưa mốc về trong giờ làm: đang trong giờ thì giữ, trước giờ làm của ngày làm việc thì đầu giờ, ngoài ra là đầu giờ ngày làm kế. */
    private ZonedDateTime alignToWorkingTime(ZonedDateTime t) {
        LocalDate day = t.toLocalDate();
        if (isWorkday(day)) {
            if (t.toLocalTime().isBefore(workStart)) {
                return at(day, workStart);
            }
            if (t.toLocalTime().isBefore(workEnd)) {
                return t;
            }
        }
        return at(nextWorkday(day), workStart);
    }

    private LocalDate nextWorkday(LocalDate day) {
        LocalDate next = day.plusDays(1);
        for (int i = 0; i < MAX_SCAN_DAYS && !isWorkday(next); i++) {
            next = next.plusDays(1);
        }
        if (!isWorkday(next)) {
            throw new IllegalStateException("Không có ngày làm việc nào trong " + MAX_SCAN_DAYS + " ngày: kiểm tra ngày nghỉ");
        }
        return next;
    }

    private ZonedDateTime at(LocalDate day, LocalTime time) {
        return ZonedDateTime.of(day, time, zone);
    }

    private static ZonedDateTime later(ZonedDateTime a, ZonedDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static ZonedDateTime earlier(ZonedDateTime a, ZonedDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
