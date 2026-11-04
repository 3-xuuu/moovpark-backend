package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmQuote;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CrmQuoteRepository extends JpaRepository<CrmQuote, Integer>, JpaSpecificationExecutor<CrmQuote> {

    /**
     * Khoá dòng báo giá cho tới hết transaction. Mọi thao tác đổi trạng thái (sửa, submit, duyệt, gửi, khách quyết
     * định) phải đi qua đây: entity load ngoài transaction rồi save sẽ ghi đè trạng thái người khác vừa đổi.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM CrmQuote q WHERE q.id = :id")
    Optional<CrmQuote> findForUpdate(@Param("id") Integer id);

    Optional<CrmQuote> findByClientRequestId(String clientRequestId);

    /** Danh sách kèm deal/account/contact trong một câu, tránh N+1 khi map QuoteView. */
    @Override
    @EntityGraph(attributePaths = {"deal", "deal.account", "deal.primaryContact"})
    Page<CrmQuote> findAll(Specification<CrmQuote> spec, Pageable pageable);

    /** Detail kèm tên hiển thị; entity từ guard đã detach nên phải nạp lại trong transaction. */
    @EntityGraph(attributePaths = {"deal", "deal.account", "deal.primaryContact"})
    @Query("SELECT q FROM CrmQuote q WHERE q.id = :id")
    Optional<CrmQuote> findWithNamesById(@Param("id") Integer id);

    /** Báo giá đã được khách chấp nhận của một deal; dùng để chặn hai báo giá cùng ghi đè giá trị deal. */
    Optional<CrmQuote> findFirstByDealIdAndStatusOrderByAcceptedAtDescIdDesc(Integer dealId, CrmQuoteStatus status);

    /**
     * Báo giá đã gửi nhưng quá hạn, cũ nhất trước. Giới hạn bằng {@link Pageable} để job chạy theo lô, không giữ
     * transaction lâu khi tồn đọng nhiều.
     */
    @Query("""
            SELECT q FROM CrmQuote q
            WHERE q.status = :status AND q.validUntil < :today
            ORDER BY q.validUntil, q.id
            """)
    List<CrmQuote> findDueForExpiry(@Param("status") CrmQuoteStatus status, @Param("today") LocalDate today,
                                    Pageable pageable);

    /** UPDATE có điều kiện: hai job/node cùng thấy một dòng thì chỉ một bên thắng, không đọc-rồi-ghi đè. */
    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE CrmQuote q SET q.status = :expired, q.expiredAt = :now, q.updatedAt = :now
            WHERE q.id = :id AND q.status = :sent
            """)
    int expireIfSent(@Param("id") Integer id, @Param("sent") CrmQuoteStatus sent,
                     @Param("expired") CrmQuoteStatus expired, @Param("now") LocalDateTime now);
}
