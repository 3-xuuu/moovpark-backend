package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AffiliateClickDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

public interface AffiliateClickDailyRepository extends JpaRepository<AffiliateClickDaily, Long> {

    /**
     * Atomic upsert +1 — dùng Postgres ON CONFLICT thay vì find-then-save vì 2
     * click gần như đồng thời cùng (code, landing, ngày) sẽ race trên
     * find-then-save (mất 1 lượt đếm). UNIQUE(code, landing, click_date) ở
     * migration là điều kiện conflict target.
     */
    @Modifying
    @Transactional
    @Query(value = """
        INSERT INTO affiliate_clicks_daily (code, landing, click_date, click_count)
        VALUES (:code, :landing, :clickDate, 1)
        ON CONFLICT (code, landing, click_date)
        DO UPDATE SET click_count = affiliate_clicks_daily.click_count + 1
        """, nativeQuery = true)
    void incrementClick(@Param("code") String code, @Param("landing") String landing,
                        @Param("clickDate") LocalDate clickDate);

    List<AffiliateClickDaily> findAllByCodeAndClickDateGreaterThanEqualOrderByClickDateAsc(
            String code, LocalDate since);
}
