package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmSlaStatus;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * SLA phản hồi 6 giờ làm việc (Phase C).
 *
 * <p>Một lần đo bắt đầu khi khách được gán người phụ trách, hoặc khi khách gửi thư/tin mới (trừ trả lời tự động — việc
 * lọc nằm ở {@code CrmInboundService}). Hạn tính bằng {@link CrmBusinessCalendar#plusWorkingTime} của nước khách, nên
 * lead giao 16:00 thứ 6 ở VN có hạn 12:30 thứ 2 theo lịch 08:00-17:30 hiện có.</p>
 *
 * <p>Phản hồi hợp lệ: thư 1-1 của người phụ trách, hoặc log nhanh CALL / ZALO / MEETING của chính người phụ trách.
 * Gán lại người khác là lần đo mới (xoá phản hồi cũ).</p>
 */
@Service
@RequiredArgsConstructor
public class CrmSlaService {

    /** Mỗi lần job quét tối đa chừng này dòng mỗi loại; lần chạy sau xử lý phần còn lại. */
    static final int BATCH = 200;
    private static final int WARNING_HORIZON_DAYS = 7;

    private final CrmContactRepository contactRepository;
    private final CrmMarkets markets;
    private final CrmNotificationService notificationService;
    private final CrmManagers managers;

    /** Cảnh báo trước hạn bao nhiêu phút LÀM VIỆC; 0 = tắt cảnh báo. */
    @Value("${app.crm.sla.warning-minutes:60}")
    private int warningMinutes;

    /** Cùng cờ với job: tắt thì không bắt đầu lần đo mới và web ẩn mọi nhãn SLA. */
    @Value("${app.crm.sla.enabled:true}")
    private boolean enabled;

    /** Hạn phản hồi của một khách, tính từ {@code start} theo giờ làm việc của nước khách. */
    public LocalDateTime dueFor(String country, LocalDateTime start) {
        ZoneId server = ZoneId.systemDefault();
        Instant due = markets.calendarFor(country).plusWorkingTime(start.atZone(server).toInstant(),
                Duration.ofHours(markets.forCountry(country).slaHours()));
        return LocalDateTime.ofInstant(due, server);
    }

    /** Bắt đầu lần đo mới trên entity đang được quản lý (đường gán lead). */
    public void startOn(CrmContact contact, LocalDateTime now) {
        if (!enabled) {
            clearOn(contact);
            return;
        }
        contact.setSlaStatus(CrmSlaStatus.RUNNING);
        contact.setSlaStartedAt(now);
        contact.setSlaDueAt(dueFor(contact.getCountry(), now));
        contact.setFirstResponseAt(null);
        contact.setSlaBreachedAt(null);
    }

    /** Bắt đầu lần đo mới bằng UPDATE có mục tiêu (đường thư đến, không sở hữu toàn bộ hồ sơ). */
    @Transactional
    public void startById(Integer contactId, String country, LocalDateTime at) {
        if (!enabled) {
            contactRepository.clearSla(contactId, LocalDateTime.now());
            return;
        }
        contactRepository.startSla(contactId, at, dueFor(country, at), LocalDateTime.now());
    }

    /**
     * Khách gửi thêm thư/tin trong lúc lần đo đang chạy: giữ nguyên hạn cũ, không đẩy hạn ra. Chỉ mở lần đo mới khi lần
     * trước đã MET/BREACHED/NONE.
     */
    @Transactional
    public void onCustomerMessage(Integer contactId, String country, Integer ownerUserId, LocalDateTime at) {
        if (!enabled || ownerUserId == null) return;
        contactRepository.startSlaIfNotRunning(contactId, at, dueFor(country, at), LocalDateTime.now());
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

    /** Đổi nước của khách đang chạy SLA: giữ mốc bắt đầu, tính lại hạn theo lịch nước mới. */
    public void recalcDueOn(CrmContact contact) {
        if (contact.getSlaStatus() != CrmSlaStatus.RUNNING || contact.getSlaStartedAt() == null) return;
        contact.setSlaDueAt(dueFor(contact.getCountry(), contact.getSlaStartedAt()));
    }

    /**
     * Ghi nhận phản hồi đầu tiên. Trả về true nếu có thay đổi. Phản hồi sau hạn vẫn ghi {@code firstResponseAt} nhưng
     * trạng thái là BREACHED, và báo giám đốc ngay vì job chỉ quét các dòng còn RUNNING.
     */
    @Transactional
    public boolean recordResponse(CrmContact contact, LocalDateTime at) {
        if (contact.getSlaStatus() != CrmSlaStatus.RUNNING) return false;
        // Log bù một cuộc gọi trước lúc gán không được tính là phản hồi sớm hơn hạn.
        LocalDateTime responseAt = contact.getSlaStartedAt() != null && at.isBefore(contact.getSlaStartedAt())
                ? contact.getSlaStartedAt() : at;
        contact.setFirstResponseAt(responseAt);
        LocalDateTime due = contact.getSlaDueAt();
        if (due != null && responseAt.isAfter(due)) {
            contact.setSlaStatus(CrmSlaStatus.BREACHED);
            contact.setSlaBreachedAt(due);
            notifyGrouped(List.of(new SlaEvent(contact, due)), CrmNotificationService.SLA_BREACHED, "sla-breached:");
        } else {
            contact.setSlaStatus(CrmSlaStatus.MET);
        }
        return true;
    }

    /**
     * Job 5 phút: chuyển RUNNING quá hạn sang BREACHED, và báo trước cho giám đốc nước khi còn {@code warning-minutes}
     * phút làm việc. Thông báo có khoá chống trùng theo (khách, hạn) nên chạy lại không báo hai lần. Mỗi giám đốc nhận
     * MỘT thông báo/email cho cả nhóm khách cùng nước trong lần quét, không phải một email mỗi khách.
     *
     * @return số thông báo mới
     */
    @Transactional
    public int sweep(LocalDateTime now) {
        if (!enabled) return 0;
        int created = 0;
        List<SlaEvent> breaches = new ArrayList<>();
        for (CrmContact c : contactRepository.findSlaBreaches(now, PageRequest.of(0, BATCH))) {
            if (c.getSlaDueAt() == null) continue;
            if (contactRepository.markSlaBreached(c.getId(), c.getSlaDueAt(), now) == 0) continue;
            breaches.add(new SlaEvent(c, c.getSlaDueAt()));
        }
        created += notifyGrouped(breaches, CrmNotificationService.SLA_BREACHED, "sla-breached:");

        // Cửa sổ đủ rộng cho cảnh báo cấu hình dài và kỳ nghỉ cuối tuần/ngày lễ.
        LocalDateTime horizon = now.plusMinutes(Math.max(warningMinutes, 0)).plusDays(WARNING_HORIZON_DAYS);
        List<SlaEvent> warnings = new ArrayList<>();
        for (CrmContact c : contactRepository.findSlaWarnings(now, horizon, PageRequest.of(0, BATCH))) {
            if (warningMinutes <= 0 || c.getSlaStartedAt() == null || c.getSlaDueAt() == null) continue;
            if (now.isBefore(warningAt(c))) continue;
            warnings.add(new SlaEvent(c, c.getSlaDueAt()));
        }
        created += notifyGrouped(warnings, CrmNotificationService.SLA_WARNING, "sla-warning:");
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

    /**
     * Một thông báo cho mỗi (giám đốc, nước) thay vì mỗi khách. Khoá chống trùng băm danh sách khách+hạn, nên lần quét
     * sau cùng nhóm không báo lại; thêm khách mới hoặc hạn đổi thì báo nhóm mới.
     */
    private int notifyGrouped(List<SlaEvent> events, String type, String keyPrefix) {
        if (events.isEmpty()) return 0;
        Map<String, List<SlaEvent>> byCountry = new LinkedHashMap<>();
        for (SlaEvent e : events) {
            byCountry.computeIfAbsent(String.valueOf(e.contact().getCountry()), k -> new ArrayList<>()).add(e);
        }
        int created = 0;
        for (Map.Entry<String, List<SlaEvent>> entry : byCountry.entrySet()) {
            List<SlaEvent> group = entry.getValue().stream()
                    .sorted(Comparator.comparing((SlaEvent e) -> e.contact().getId()).thenComparing(SlaEvent::due))
                    .toList();
            Integer firstContact = group.get(0).contact().getId();
            String key = keyPrefix + entry.getKey() + ":" + groupHash(group);
            for (Integer manager : managers.of(entry.getKey(), null)) {
                if (notificationService.notify(manager, type, firstContact,
                        Map.of("country", entry.getKey(), "count", group.size()), key + ":u" + manager) != null) {
                    created++;
                }
            }
        }
        return created;
    }

    private static String groupHash(List<SlaEvent> group) {
        String raw = group.stream().map(e -> e.contact().getId() + ":" + e.due()).collect(Collectors.joining(","));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 32);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Thiếu SHA-256", e);
        }
    }

    private record SlaEvent(CrmContact contact, LocalDateTime due) {
    }
}
