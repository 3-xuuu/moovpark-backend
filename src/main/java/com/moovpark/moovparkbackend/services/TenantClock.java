package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Giờ địa phương của trung tâm. Server chạy UTC còn buổi học lưu giờ treo tường của trung tâm (08:00 là 08:00 tại lớp),
 * nên mọi phép so "buổi này đã bắt đầu chưa", "báo nghỉ trước 24 giờ", "hôm nay" phải dùng giờ của trung tâm, không dùng
 * {@code LocalDateTime.now()} của máy chủ — lệch 7 giờ ở Việt Nam, và sai ngày ở các nước UTC−.
 *
 * <p>Múi giờ suy từ quốc gia của trung tâm mẹ ({@link TimeZoneResolver}); chưa khai quốc gia thì dùng mặc định của resolver.
 * Thời điểm lưu bằng {@code @CreatedDate} (giờ máy chủ) đổi sang giờ trung tâm bằng {@link #toLocal}.</p>
 */
@Component
@RequiredArgsConstructor
public class TenantClock {

    private final PartnerRepository partnerRepository;

    /** Múi giờ của trung tâm chứa node {@code partnerId} (chi nhánh dùng quốc gia của trung tâm mẹ nếu chi nhánh chưa khai). */
    public ZoneId zoneOf(Integer partnerId) {
        if (partnerId == null) return TimeZoneResolver.fromCountry(null);
        Partner node = partnerRepository.findById(partnerId).orElse(null);
        if (node == null) return TimeZoneResolver.fromCountry(null);
        String country = node.getCountry();
        if ((country == null || country.isBlank()) && node.getParentId() != null) {
            country = partnerRepository.findById(node.getParentId()).map(Partner::getCountry).orElse(null);
        }
        return TimeZoneResolver.fromCountry(country);
    }

    public LocalDateTime now(Integer partnerId) {
        return LocalDateTime.now(zoneOf(partnerId));
    }

    public LocalDate today(Integer partnerId) {
        return LocalDate.now(zoneOf(partnerId));
    }

    /** Thời điểm máy chủ ghi (giờ máy chủ, không kèm múi giờ) → giờ treo tường của trung tâm. */
    public LocalDateTime toLocal(Integer partnerId, LocalDateTime serverTime) {
        if (serverTime == null) return null;
        return serverTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(zoneOf(partnerId)).toLocalDateTime();
    }

    /** Giờ treo tường của trung tâm → thời điểm lưu theo múi giờ máy chủ. */
    public LocalDateTime toServer(Integer partnerId, LocalDateTime tenantTime) {
        if (tenantTime == null) return null;
        return tenantTime.atZone(zoneOf(partnerId)).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
