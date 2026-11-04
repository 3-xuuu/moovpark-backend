package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Hạn mức thư tự động của chuỗi theo sales. Hạn mức là 40 thư/sales/ngày (cấu hình {@code app.crm.sequence.daily-cap-per-owner})
 * và đếm cả thư đang chờ lẫn thư đã đi, để hai tick runner/outbox không cùng vượt trần.
 *
 * <p>WHY khoá advisory theo sales: runner xếp thư và outbox gửi thư chạy ở hai luồng khác nhau. Khoá theo người gửi làm
 * bước "đếm rồi quyết định" là tuần tự, không cần bảng đếm riêng và không giữ khoá toàn cục cho mọi sales.</p>
 */
@Component
@RequiredArgsConstructor
public class CrmSequenceQuota {

    /** Thư đã rời hệ thống hoặc sắp rời; FAILED/CANCELLED không ăn hạn mức. */
    static final List<CrmMessageStatus> QUOTA_STATUSES = List.of(
            CrmMessageStatus.QUEUED, CrmMessageStatus.SENT, CrmMessageStatus.DELIVERED,
            CrmMessageStatus.BOUNCED, CrmMessageStatus.COMPLAINED);

    private final CrmMessageRepository messageRepository;
    private final CrmMarkets markets;
    private final CrmViewerZone viewerZone;
    private final JdbcTemplate jdbc;

    /** Khoá transaction theo sales; gọi bên trong transaction đang mở. */
    public void lockOwner(Integer ownerUserId) {
        // 0x43524D5351455554L = "CRMSQEUT"; cộng id để mỗi sales một khoá.
        jdbc.queryForList("SELECT pg_advisory_xact_lock(?)", 0x43524D5351455554L + ownerUserId.longValue());
    }

    /** 00:00 theo múi giờ của SALES, không theo nước khách: hạn mức là của một người trong ngày làm việc của họ. */
    private LocalDateTime dayStart(Integer ownerUserId, LocalDateTime now) {
        var zone = viewerZone.zoneOf(ownerUserId);
        return CrmViewerZone.startOfDay(CrmViewerZone.dateOf(now, zone), zone);
    }

    public long countToday(Integer ownerUserId, LocalDateTime now) {
        return messageRepository.countSequenceMailForOwnerSince(ownerUserId, dayStart(ownerUserId, now), QUOTA_STATUSES);
    }

    /** Dạng cũ có {@code country}: giữ tương thích, nhưng ngày luôn tính theo múi giờ sales. */
    public long countToday(Integer ownerUserId, String country, LocalDateTime now) {
        return countToday(ownerUserId, now);
    }

    /** Số thư tự động ĐÃ RỜI hệ thống hôm nay; outbox dùng con số này để không tự chặn cả lô QUEUED của chính mình. */
    public long sentToday(Integer ownerUserId, LocalDateTime now) {
        return messageRepository.countSequenceMailForOwnerSince(ownerUserId, dayStart(ownerUserId, now),
                List.of(CrmMessageStatus.SENT, CrmMessageStatus.DELIVERED,
                        CrmMessageStatus.BOUNCED, CrmMessageStatus.COMPLAINED));
    }

    /** Dạng cũ có {@code country}: giữ tương thích, ngày vẫn theo múi giờ sales. */
    public long sentToday(Integer ownerUserId, String country, LocalDateTime now) {
        return sentToday(ownerUserId, now);
    }

    /** Runner dùng: tổng đã xếp + đã gửi phải dưới trần, nên không xếp thư thứ 41. */
    public boolean capReached(Integer ownerUserId, LocalDateTime now, int cap) {
        return cap > 0 && countToday(ownerUserId, now) >= cap;
    }

    /** Dạng cũ có {@code country}: giữ tương thích, ngày vẫn theo múi giờ sales. */
    public boolean capReached(Integer ownerUserId, String country, LocalDateTime now, int cap) {
        return capReached(ownerUserId, now, cap);
    }

    /** Outbox dùng: đã gửi đủ trần thì dời các thư còn lại; thư đang QUEUED không tự chặn lẫn nhau. */
    public boolean sendCapReached(Integer ownerUserId, LocalDateTime now, int cap) {
        return cap > 0 && sentToday(ownerUserId, now) >= cap;
    }

    /** Dạng cũ có {@code country}: giữ tương thích, ngày vẫn theo múi giờ sales. */
    public boolean sendCapReached(Integer ownerUserId, String country, LocalDateTime now, int cap) {
        return sendCapReached(ownerUserId, now, cap);
    }

    /** Đầu ngày làm việc kế tiếp theo lịch của nước khách (giờ máy chủ). */
    public LocalDateTime nextWorkingDayStart(String country, LocalDateTime now) {
        var calendar = markets.calendarFor(country);
        var instant = calendar.plusWorkingDays(now.atZone(ZoneId.systemDefault()).toInstant(), 1);
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    /** Đầu giờ làm kế tiếp (trong giờ thì trả nguyên {@code now}). */
    public LocalDateTime nextWorkingTime(String country, LocalDateTime now) {
        var calendar = markets.calendarFor(country);
        var instant = calendar.plusWorkingDays(now.atZone(ZoneId.systemDefault()).toInstant(), 0);
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    public boolean isWorkingTime(String country, LocalDateTime now) {
        return markets.calendarFor(country).isWorkingTime(now.atZone(ZoneId.systemDefault()).toInstant());
    }
}
