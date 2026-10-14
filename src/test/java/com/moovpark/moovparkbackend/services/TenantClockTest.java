package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TenantClockTest {

    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final TenantClock clock = new TenantClock(partners);

    private Partner partner(Integer id, Integer parentId, String country) {
        Partner p = new Partner();
        p.setId(id);
        p.setParentId(parentId);
        p.setCountry(country);
        when(partners.findById(id)).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    @DisplayName("Múi giờ theo quốc gia của trung tâm; chi nhánh chưa khai quốc gia dùng quốc gia của trung tâm mẹ")
    void zoneFollowsTheCountry() {
        partner(1, null, "VN");
        partner(2, 1, null);
        partner(3, null, "US");
        assertThat(clock.zoneOf(1)).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
        assertThat(clock.zoneOf(2)).as("chi nhánh kế thừa").isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
        assertThat(clock.zoneOf(3)).isEqualTo(ZoneId.of("America/New_York"));
        assertThat(clock.zoneOf(null)).as("không rõ thì dùng mặc định của resolver").isNotNull();
    }

    @Test
    @DisplayName("Giờ máy chủ đổi sang giờ treo tường của trung tâm đúng chênh lệch múi giờ")
    void serverTimeConvertsToTheTenantWallClock() {
        partner(1, null, "VN");
        LocalDateTime server = LocalDateTime.of(2026, 10, 13, 12, 0);
        LocalDateTime local = clock.toLocal(1, server);
        // Cùng một thời điểm tuyệt đối ở hai múi giờ: chênh đúng bằng độ lệch offset giữa máy chủ và Việt Nam.
        Duration shown = Duration.between(server.atZone(ZoneId.systemDefault()), local.atZone(ZoneId.of("Asia/Ho_Chi_Minh")));
        assertThat(shown).isZero();
        assertThat(clock.toLocal(1, null)).isNull();
        assertThat(clock.toServer(1, local)).isEqualTo(server);
        assertThat(clock.toServer(1, null)).isNull();
    }

    @Test
    @DisplayName("now() và today() theo múi giờ của trung tâm, không theo máy chủ")
    void nowUsesTheTenantZone() {
        partner(1, null, "VN");
        LocalDateTime now = clock.now(1);
        Duration drift = Duration.between(now.atZone(ZoneId.of("Asia/Ho_Chi_Minh")), java.time.ZonedDateTime.now());
        assertThat(drift.abs()).isLessThan(Duration.ofSeconds(5));
        assertThat(clock.today(1)).isEqualTo(java.time.LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    }
}
