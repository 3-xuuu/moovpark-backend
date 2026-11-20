package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentClassToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TalentClassTokenRepository extends JpaRepository<TalentClassToken, Integer> {

    Optional<TalentClassToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from TalentClassToken t where t.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}
