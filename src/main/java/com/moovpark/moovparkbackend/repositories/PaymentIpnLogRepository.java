package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PaymentIpnLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PaymentIpnLogRepository extends JpaRepository<PaymentIpnLog, Long> {

    /** Tra cứu lịch sử log theo đơn — phục vụ đối soát 1 giao dịch. */
    List<PaymentIpnLog> findByOrderIdOrderByCreatedAtAsc(String orderId);

    /**
     * Xóa bản ghi quá tuổi retention (cleanup job gọi).
     *
     * WHY @Modifying + bulk DELETE thay vì findAll rồi deleteAll?
     * -> Bulk DELETE chạy 1 câu SQL, không load entity vào memory. Với log có thể
     *    hàng chục nghìn dòng/tháng, load hết lên heap để xóa là lãng phí + nguy cơ OOM.
     */
    @Modifying
    @Query("DELETE FROM PaymentIpnLog l WHERE l.createdAt < :threshold")
    int deleteByCreatedAtBefore(@Param("threshold") LocalDateTime threshold);
}
