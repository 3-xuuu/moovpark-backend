package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.WinbackRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface WinbackRecipientRepository extends JpaRepository<WinbackRecipient, Integer> {

    List<WinbackRecipient> findByCampaignId(Integer campaignId);

    long countByCampaignIdAndReturnedAtIsNotNull(Integer campaignId);

    /** Lời mời đã gửi cho học viên này từ {@code since} mà chưa ghi nhận quay lại — để đánh dấu khi đơn của học viên được xác nhận. */
    @Query("SELECT r FROM WinbackRecipient r WHERE r.studentId = :studentId AND r.returnedAt IS NULL AND r.sentAt > :since")
    List<WinbackRecipient> findOpenForStudent(@Param("studentId") Integer studentId, @Param("since") LocalDateTime since);
}
