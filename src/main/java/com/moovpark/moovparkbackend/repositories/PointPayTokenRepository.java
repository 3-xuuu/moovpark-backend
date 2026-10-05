package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointPayToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PointPayTokenRepository extends JpaRepository<PointPayToken, Integer> {

    /** Khoá QR khi trừ điểm: hai quầy quét cùng một QR thì chỉ một bên dùng được. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PointPayToken t WHERE t.tokenHash = :hash")
    Optional<PointPayToken> findByTokenHashForUpdate(@Param("hash") String hash);

    Optional<PointPayToken> findByTokenHash(String tokenHash);
}
