package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AccountActivation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AccountActivationRepository extends JpaRepository<AccountActivation, Long> {

    Optional<AccountActivation> findFirstByCodeHashAndUsedAtIsNullOrderByCreatedAtDesc(String codeHash);

    List<AccountActivation> findByUserIdAndUsedAtIsNull(Integer userId);

    List<AccountActivation> findByUserIdInAndUsedAtIsNull(java.util.Collection<Integer> userIds);

    /** Vô hiệu mọi mã còn sống của user (trước khi phát mã mới / sau khi kích hoạt). */
    @Modifying
    @Query("UPDATE AccountActivation a SET a.usedAt = :now WHERE a.userId = :userId AND a.usedAt IS NULL")
    int invalidateAllForUser(@Param("userId") Integer userId, @Param("now") LocalDateTime now);
}
