package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentBanner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TalentBannerRepository extends JpaRepository<TalentBanner, Integer> {

    /** Banner đang chạy: bật và nằm trong khung giờ. Thứ tự hiển thị: sort_order tăng dần, banner mới hơn trước. */
    @Query("""
            SELECT b FROM TalentBanner b
            WHERE b.active = true
              AND (b.startsAt IS NULL OR b.startsAt <= :now)
              AND (b.endsAt IS NULL OR b.endsAt > :now)
            ORDER BY b.sortOrder ASC, b.id DESC
            """)
    List<TalentBanner> findLive(@Param("now") LocalDateTime now);

    List<TalentBanner> findAllByOrderBySortOrderAscIdDesc();
}
