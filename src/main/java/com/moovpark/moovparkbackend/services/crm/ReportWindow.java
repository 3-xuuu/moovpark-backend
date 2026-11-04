package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Kỳ báo cáo theo NGÀY ở múi giờ người xem. {@code to} bao gồm cả ngày cuối: truy vấn dùng khoảng
 * {@code [startOfDay(from), startOfDay(to + 1))} đã đổi sang giờ máy chủ.
 *
 * <p>Mặc định đầu tháng tới hôm nay. Tối đa 366 ngày (một năm nhuận) để một lần mở báo cáo không quét cả lịch sử; vượt
 * thì trả 400 {@code CRM_REPORT_PERIOD_INVALID}. Kỳ trước cùng số ngày, kết thúc ngay trước {@code from}.</p>
 */
public record ReportWindow(LocalDate from, LocalDate to, ZoneId zone) {

    public static final int MAX_DAYS = 366;

    public ReportWindow {
        if (from == null || to == null || zone == null) {
            throw new IllegalArgumentException("ReportWindow cần from, to và zone");
        }
        if (from.isAfter(to)) {
            throw new BusinessException("CRM_REPORT_PERIOD_INVALID", "Từ ngày phải trước hoặc bằng đến ngày");
        }
        // Trong compact constructor chưa gán field, nên đếm bằng tham số chứ không gọi dayCount().
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw new BusinessException("CRM_REPORT_PERIOD_INVALID", "Kỳ báo cáo tối đa " + MAX_DAYS + " ngày");
        }
    }

    /**
     * Dựng kỳ từ tham số người dùng; tham số thiếu lấy mặc định. {@code today} do service truyền theo múi giờ người xem để
     * test cố định được ngày.
     */
    public static ReportWindow of(LocalDate from, LocalDate to, ZoneId zone, LocalDate today) {
        LocalDate end = to != null ? to : today;
        LocalDate start = from != null ? from : (to != null ? to.withDayOfMonth(1) : today.withDayOfMonth(1));
        return new ReportWindow(start, end, zone);
    }

    public long dayCount() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    /** 00:00 ngày đầu kỳ, đổi sang giờ máy chủ (cột thời gian trong DB lưu giờ máy chủ). */
    public LocalDateTime fromInclusive() {
        return CrmViewerZone.startOfDay(from, zone);
    }

    /** 00:00 ngày SAU ngày cuối kỳ: dùng {@code <} để bao gồm trọn ngày cuối. */
    public LocalDateTime toExclusive() {
        return CrmViewerZone.startOfDay(to.plusDays(1), zone);
    }

    /** Kỳ trước cùng số ngày, kết thúc ngay trước ngày đầu kỳ này. */
    public ReportWindow previous() {
        LocalDate previousTo = from.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(dayCount() - 1);
        return new ReportWindow(previousFrom, previousTo, zone);
    }
}
