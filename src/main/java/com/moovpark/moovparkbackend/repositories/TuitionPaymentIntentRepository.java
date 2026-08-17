package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TuitionPaymentIntentRepository extends JpaRepository<TuitionPaymentIntent, Long> {

    List<TuitionPaymentIntent> findBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(
            TuitionPaymentSourceType sourceType, Integer sourceRefId);

    /**
     * Khoá row TRƯỚC khi webhook đọc/ghi — chống double-fire cấp MoovPass 2
     * lần. Mirror InvoiceSubscriptionRepository.findByOrderIdForUpdate: PHẢI
     * là lần chạm DB ĐẦU TIÊN tới row này trong transaction (xem javadoc bên
     * đó — L1 cache trả bản cũ nếu có 1 read không-lock chạy trước).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM TuitionPaymentIntent i WHERE i.id = :id")
    Optional<TuitionPaymentIntent> findByIdForUpdate(@Param("id") Long id);
}
