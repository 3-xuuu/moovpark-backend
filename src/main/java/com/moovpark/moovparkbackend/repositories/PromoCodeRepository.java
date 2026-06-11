package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PromoCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PromoCodeRepository extends JpaRepository<PromoCode, Long> {

    /** Tra cứu theo code (đã normalize UPPERCASE bởi service). */
    Optional<PromoCode> findByCode(String code);

    boolean existsByCode(String code);

    /**
     * Tăng lượt dùng ATOMIC khi đơn PAID — chống race "lượt cuối".
     *
     * WHY UPDATE ... WHERE redeemed_count < max_redemptions thay vì load-rồi-set?
     * -> 2 đơn cùng dùng mã còn 1 lượt có thể PAID gần như đồng thời. Check-then-write
     *    ở tầng app sẽ cho cả 2 qua. Đẩy điều kiện vào WHERE → DB enforce atomic,
     *    chỉ 1 row update thành công (trả 1), row kia trả 0.
     *
     * @return số row updated (1 = tăng thành công, 0 = đã hết lượt / không tồn tại)
     */
    @Modifying
    @Query("""
        UPDATE PromoCode p
        SET p.redeemedCount = p.redeemedCount + 1
        WHERE p.id = :id
          AND (p.maxRedemptions IS NULL OR p.redeemedCount < p.maxRedemptions)
        """)
    int incrementRedeemed(@Param("id") Long id);
}
