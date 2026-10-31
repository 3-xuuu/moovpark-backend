package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Tốc độ gửi thư CHIẾN DỊCH: trần mỗi phút và trần mỗi ngày theo lịch làm nóng domain (warm-up).
 *
 * <p>WHY: {@code news.moovpark.com} là subdomain mới, chưa có uy tín gửi thư. Gmail/Yahoo thường đánh dấu spam khi một
 * domain lạ bất ngờ gửi hàng nghìn thư trong một ngày. Tăng dần khối lượng là cách chuẩn để domain có uy tín, và nếu
 * chiến dịch xấu thì thiệt hại dừng ở vài trăm thư thay vì cả danh sách. Thư 1-1 không đi qua class này.</p>
 *
 * <p>Đếm theo thư đã rời hệ thống ({@code sent_at}) chứ không theo thư đã giành: thư lỗi tạm không ăn vào hạn mức.</p>
 */
@Slf4j
@Component
public class CrmCampaignThrottle {

    private final CrmMessageRepository messageRepository;
    private final CrmBusinessCalendar calendar;
    private final int perMinute;
    private final LocalDate warmupStart;
    private final List<Integer> dailyCaps;

    public CrmCampaignThrottle(CrmMessageRepository messageRepository, CrmBusinessCalendar calendar, CrmProperties properties) {
        this.messageRepository = messageRepository;
        this.calendar = calendar;
        this.perMinute = properties.campaign().perMinute();
        String start = properties.campaign().warmupStart();
        this.warmupStart = start == null || start.isBlank() ? null : LocalDate.parse(start.trim());
        this.dailyCaps = List.copyOf(properties.campaign().dailyCaps());
        if (dailyCaps.isEmpty() || perMinute <= 0) {
            throw new IllegalStateException("app.crm.campaign cần per-minute > 0 và daily-caps không rỗng");
        }
        if (warmupStart == null) {
            // Chưa đặt ngày thì chạy mức thấp nhất: an toàn hơn là đoán ngày bắt đầu và gửi nhanh quá sớm.
            log.warn("[CRM-MAIL] app.crm.campaign.warmup-start chưa đặt: chiến dịch bị giới hạn {}/ngày (đặt APP_CRM_CAMPAIGN_WARMUP_START để tăng dần)",
                    dailyCaps.get(0));
        }
    }

    /** Số thư chiến dịch được phép gửi thêm ngay lúc {@code now} (giờ máy chủ). 0 = đợi tới lượt sau. */
    public int allowance(LocalDateTime now) {
        LocalDate today = calendar.dateOf(now);
        long sentLastMinute = messageRepository.countCampaignMailSince(now.minusMinutes(1), CrmDeliverabilityGuard.SENT_FAMILY);
        long sentToday = messageRepository.countCampaignMailSince(calendar.startOfDay(today), CrmDeliverabilityGuard.SENT_FAMILY);
        long left = Math.min(perMinute - sentLastMinute, dailyCap(today) - sentToday);
        return (int) Math.max(0, left);
    }

    /** Trần của ngày {@code day}: ngày thứ n kể từ warm-up, qua hết bảng thì giữ mức cuối, trước ngày bắt đầu thì mức đầu. */
    int dailyCap(LocalDate day) {
        if (warmupStart == null) return dailyCaps.get(0);
        long index = ChronoUnit.DAYS.between(warmupStart, day);
        return dailyCaps.get((int) Math.min(Math.max(index, 0), dailyCaps.size() - 1));
    }
}
