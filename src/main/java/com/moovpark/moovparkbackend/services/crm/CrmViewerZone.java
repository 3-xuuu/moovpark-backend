package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Múi giờ của người xem CRM, để "hôm nay", "quá hạn" và giờ gửi tóm tắt tính theo NƠI NGƯỜI ĐÓ LÀM VIỆC chứ không theo máy
 * chủ. Thứ tự: múi giờ người đó tự đặt trong cài đặt; nước đầu tiên (theo mã) trong vùng của họ; múi giờ gốc của CRM.
 *
 * <p>WHY lấy theo vùng chứ không theo trình duyệt: sales ở Singapore mở máy bằng giờ Việt Nam khi đi công tác vẫn muốn
 * "hôm nay" là ngày làm việc của thị trường mình. Cài đặt cho phép đổi khi thật sự khác.</p>
 */
@Component
@RequiredArgsConstructor
public class CrmViewerZone {

    private final CrmUserSettingsRepository settingsRepository;
    private final StaffTerritoryRepository territoryRepository;
    private final CrmMarkets markets;

    public ZoneId zoneOf(User user) {
        return zoneOf(user.getId());
    }

    public ZoneId zoneOf(Integer userId) {
        var explicit = settingsRepository.findById(userId).map(s -> s.getZone()).filter(z -> z != null && !z.isBlank());
        if (explicit.isPresent()) {
            try {
                return ZoneId.of(explicit.get().trim());
            } catch (DateTimeException bad) {
                // Giá trị cũ không còn hợp lệ: rơi xuống vùng thay vì làm hỏng mọi màn của người đó.
            }
        }
        return territoryRepository.findByUserId(userId.longValue()).stream().map(StaffTerritory::getCountry).sorted().findFirst()
                .map(country -> markets.calendarFor(country).zone())
                .orElseGet(() -> markets.defaultCalendar().zone());
    }

    /** Lịch làm việc (giờ làm, ngày lễ) của nước đầu tiên trong vùng của người này; không có vùng thì lịch gốc. */
    public CrmBusinessCalendar calendarOf(Integer userId) {
        return territoryRepository.findByUserId(userId.longValue()).stream().map(StaffTerritory::getCountry).sorted().findFirst()
                .map(markets::calendarFor).orElseGet(markets::defaultCalendar);
    }

    /**
     * Người này có đang trong giờ làm việc ngay lúc {@code now} không: giờ địa phương của họ nằm trong giờ làm của lịch
     * nước họ, và hôm đó là ngày làm việc (không phải cuối tuần hay ngày lễ của nước đó).
     *
     * <p>WHY giờ địa phương của NGƯỜI NHẬN chứ không phải giờ máy chủ hay giờ khách: email thông báo đánh thức người đọc,
     * nên "đêm" là đêm của họ. Múi giờ tự chọn trong cài đặt thắng múi giờ của nước, giống mọi nơi khác của CRM.</p>
     */
    public boolean isWorkingNow(Integer userId, java.time.Instant now) {
        var local = now.atZone(zoneOf(userId));
        CrmBusinessCalendar calendar = calendarOf(userId);
        var time = local.toLocalTime();
        return calendar.isWorkday(local.toLocalDate()) && !time.isBefore(calendar.workStart()) && time.isBefore(calendar.workEnd());
    }

    /** 00:00 của {@code day} theo {@code zone}, đổi sang giờ máy chủ để so với cột thời gian trong DB. */
    public static LocalDateTime startOfDay(LocalDate day, ZoneId zone) {
        return day.atStartOfDay(zone).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** Ngày hiện tại theo {@code zone} của một mốc lưu theo giờ máy chủ. */
    public static LocalDate dateOf(LocalDateTime serverTime, ZoneId zone) {
        return serverTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(zone).toLocalDate();
    }
}
