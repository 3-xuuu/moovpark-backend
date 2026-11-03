package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

/**
 * SLA phản hồi 6 giờ làm việc (Phase C).
 *
 * <p>Một lần đo bắt đầu khi khách được gán người phụ trách, hoặc khi khách gửi thư/tin mới (trừ trả lời tự động — việc
 * lọc nằm ở {@code CrmInboundService}). Hạn tính bằng {@link CrmBusinessCalendar#plusWorkingTime} của nước khách, nên
 * lead giao 16:00 thứ 6 ở VN có hạn 14:00 thứ 2, không phải 22:00 thứ 6.</p>
 *
 * <p>Phản hồi hợp lệ: thư 1-1 của người phụ trách, hoặc log nhanh CALL / ZALO / MEETING của chính người phụ trách.
 * Gán lại người khác là lần đo mới (xoá phản hồi cũ).</p>
 */
@Service
@RequiredArgsConstructor
public class CrmSlaService {

    /** Mỗi lần job quét tối đa chừng này dòng mỗi loại; lần chạy sau xử lý phần còn lại. */
    static final int BATCH = 200;
    private static final long WARNING_WINDOW_HOURS = 24;

    private final CrmContactRepository contactRepository;
    private final CrmMarkets markets;
    private final CrmNotificationService notificationService;
    private final CrmManagers managers;

    /** Cảnh báo trước hạn bao nhiêu phút LÀM VIỆC; 0 = tắt cảnh báo. */
    @Value("${app.crm.sla.warning-minutes:60}")
    private int warningMinutes;

    /** Hạn phản hồi của một khách, tính từ {@code start} theo giờ làm việc của nước khách. */
    public LocalDateTime dueFor(String country, LocalDateTime start) {
        ZoneId server = ZoneId.systemDefault();
        Instant due = markets.calendarFor(country).plusWorkingTime(start.atZone(server).toInstant(),
                Duration.ofHours(markets.forCountry(country).slaHours()));
        return LocalDateTime.ofInstant(due, server);
    }

    /** Bắt đầu lần đo mới trên entity đang được quản lý (đường gán lead). */
    public void startOn(CrmContact contact, LocalDateTime now) {
        contact.setSlaStatus(CrmSlaStatus.RUNNING);
        contact.setSlaStartedAt(now);
        contact.setSlaDueAt(dueFor(contact.getCountry(), now));
        contact.setFirstResponseAt(null);
        contact.setSlaBreachedAt(null);
    }

    /** Bắt đầu lần đo mới bằng UPDATE có mục tiêu (đường thư đến, không sở hữu toàn bộ hồ sơ). */
    @Transactional
    public void startById(Integer contactId, String country, LocalDateTime at) {
        contactRepository.startSla(contactId, at, dueFor(country, at), LocalDateTime.now());
    }

    /** Bỏ người phụ trách: hết nghĩa vụ phản hồi. */
    public void clearOn(CrmContact contact) {
        contact.setSlaStatus(CrmSlaStatus.NONE);
        contact.setSlaStartedAt(null);
        contact.setSlaDueAt(null);
        contact.setFirstResponseAt(null);
        contact.setSlaBreachedAt(null);
    }

    @Transactional
    public void clearById(Integer contactId) {
        contactRepository.clearSla(contactId, LocalDateTime.now());
    }

    /**
     * Khách vừa gửi thư/tin: mở lần đo mới cho người phụ trách. Không có người phụ trách thì chưa có nghĩa vụ.
     */
    @Transactional
    public void onCustomerMessage(Integer contactId, String country, Integer ownerUserId, LocalDateTime at) {
        if (ownerUserId == null) return;
        startById(contactId, country, at);
    }

    /**
     * Ghi nhận phản hồi đầu tiên. Trả về true nếu có thay đổi. Phản hồi sau hạn vẫn ghi {@code firstResponseAt} nhưng
     * trạng thái là BREACHED, để báo cáo không đếm một phản hồi muộn là đạt SLA.
     */
    public boolean recordResponse(CrmContact contact, LocalDateTime at) {
        if (contact.getSlaStatus() != CrmSlaStatus.RUNNING) return false;
        contact.setFirstResponseAt(at);
        LocalDateTime due = contact.getSlaDueAt();
        if (due != null && at.isAfter(due)) {
            contact.setSlaStatus(CrmSlaStatus.BREACHED);
            contact.setSlaBreachedAt(due);
        } else {
            contact.setSlaStatus(CrmSlaStatus.MET);
        }
        return true;
    }

    /**
     * Job 5 phút: chuyển RUNNING quá hạn sang BREACHED, và báo trước cho giám đốc nước khi còn {@code warning-minutes}
     * phút làm việc. Thông báo có khoá chống trùng theo (khách, hạn) nên chạy lại không báo hai lần.
     *
     * @return số thông báo mới
     */
    @Transactional
    public int sweep(LocalDateTime now) {
        int created = 0;
        for (CrmContact c : contactRepository.findSlaBreaches(now, PageRequest.of(0, BATCH))) {
            if (c.getSlaDueAt() == null) continue;
            if (contactRepository.markSlaBreached(c.getId(), c.getSlaDueAt(), now) == 0) continue;
            created += notifyManagers(c, CrmNotificationService.SLA_BREACHED, "sla-breached:", c.getSlaDueAt());
        }
        LocalDateTime horizon = now.plusHours(WARNING_WINDOW_HOURS);
        for (CrmContact c : contactRepository.findSlaWarnings(now, horizon, PageRequest.of(0, BATCH))) {
            if (warningMinutes <= 0 || c.getSlaStartedAt() == null || c.getSlaDueAt() == null) continue;
            if (now.isBefore(warningAt(c))) continue;
            created += notifyManagers(c, CrmNotificationService.SLA_WARNING, "sla-warning:", c.getSlaDueAt());
        }
        return created;
    }

    /** Mốc cảnh báo = hạn trừ đi {@code warning-minutes} phút LÀM VIỆC (qua đêm/cuối tuần không tính). */
    LocalDateTime warningAt(CrmContact c) {
        Duration total = Duration.ofHours(markets.forCountry(c.getCountry()).slaHours());
        Duration untilWarning = total.minus(Duration.ofMinutes(Math.max(warningMinutes, 0)));
        if (untilWarning.isNegative()) untilWarning = Duration.ZERO;
        ZoneId server = ZoneId.systemDefault();
        Instant at = markets.calendarFor(c.getCountry()).plusWorkingTime(c.getSlaStartedAt().atZone(server).toInstant(), untilWarning);
        return LocalDateTime.ofInstant(at, server);
    }

    private int notifyManagers(CrmContact c, String type, String keyPrefix, LocalDateTime due) {
        int created = 0;
        String key = keyPrefix + c.getId() + ":" + due;
        for (Integer manager : managers.of(c.getCountry(), null)) {
            if (notificationService.notify(manager, type, c.getId(),
                    Map.of("country", String.valueOf(c.getCountry()), "dueAt", due.toString()), key + ":u" + manager) != null) {
                created++;
            }
        }
        return created;
    }
}
