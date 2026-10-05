package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointCardSetting;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PointCardSettingRepository extends JpaRepository<PointCardSetting, Integer> {

    Optional<PointCardSetting> findByMoovPassKeyId(Integer moovPassKeyId);

    List<PointCardSetting> findByMoovPassKeyIdIn(Collection<Integer> keyIds);

    /**
     * Khoá cài đặt thẻ trước khi trừ: hai quầy quét cùng một thẻ cùng lúc không vượt hạn mức ngày. Thứ tự khoá:
     * thẻ → ví (lõi), giống QR động: QR → ví.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PointCardSetting s WHERE s.moovPassKeyId = :keyId")
    Optional<PointCardSetting> findByMoovPassKeyIdForUpdate(@Param("keyId") Integer keyId);
}
