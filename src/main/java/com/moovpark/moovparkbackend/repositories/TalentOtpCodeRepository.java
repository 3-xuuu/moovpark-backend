package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentOtpCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface TalentOtpCodeRepository extends JpaRepository<TalentOtpCode, Integer> {

    // Email da MA HOA (random IV) -> khong so sanh thang cot duoc. Giu NGUYEN ten
    // method cu (default method tu hash) de call site khong doi; dual-path
    // "hash = :h OR cot = :plain" cho row cu chua backfill (xem UserRepository).
    @org.springframework.data.jpa.repository.Query("SELECT c FROM TalentOtpCode c WHERE (c.emailHash = :hash OR c.email = :plain) ORDER BY c.createdAt DESC LIMIT 1")
    Optional<TalentOtpCode> findLatestByEmailHashOrPlain(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain);

    @org.springframework.data.jpa.repository.Query("SELECT c FROM TalentOtpCode c WHERE (c.emailHash = :hash OR c.email = :plain) AND c.createdAt > :after ORDER BY c.createdAt DESC LIMIT 1")
    Optional<TalentOtpCode> findLatestByEmailHashOrPlainAfter(@org.springframework.data.repository.query.Param("hash") String hash, @org.springframework.data.repository.query.Param("plain") String plain,
                                                             @org.springframework.data.repository.query.Param("after") LocalDateTime after);

    default Optional<TalentOtpCode> findTopByEmailOrderByCreatedAtDesc(String email) {
        if (email == null) return Optional.empty();
        return findLatestByEmailHashOrPlain(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email);
    }

    /** Dùng để cooldown chống spam gửi lại OTP quá nhanh. */
    default Optional<TalentOtpCode> findTopByEmailAndCreatedAtAfterOrderByCreatedAtDesc(String email, LocalDateTime after) {
        if (email == null) return Optional.empty();
        return findLatestByEmailHashOrPlainAfter(com.moovpark.moovparkbackend.utils.IdentityBlindIndex.hashOf(email), email, after);
    }
}
