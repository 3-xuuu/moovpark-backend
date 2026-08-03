package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentOtpCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface TalentOtpCodeRepository extends JpaRepository<TalentOtpCode, Integer> {

    Optional<TalentOtpCode> findTopByEmailOrderByCreatedAtDesc(String email);

    /** Dùng để cooldown chống spam gửi lại OTP quá nhanh. */
    Optional<TalentOtpCode> findTopByEmailAndCreatedAtAfterOrderByCreatedAtDesc(
            String email, LocalDateTime after);
}
