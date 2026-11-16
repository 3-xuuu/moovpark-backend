package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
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

    boolean existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType sourceType,Integer sourceRefId);

    /** Đợt C hub Thu tiền: mọi link online của 1 scope — màn Giao dịch. */
    List<TuitionPaymentIntent> findByPartnerIdInOrderByCreatedAtDesc(java.util.Collection<Integer> partnerIds);

    /** Cờ "đang có link chưa hết hạn" cho nhiều khoản cùng lúc (tránh N+1 ở màn Khoản phải thu). */
    List<TuitionPaymentIntent> findBySourceTypeAndSourceRefIdInAndStatus(
            TuitionPaymentSourceType sourceType, java.util.Collection<Integer> sourceRefIds,
            TuitionPaymentIntentStatus status);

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

    /**
     * Đơn còn PENDING trong khoảng [from, to] — đầu vào của job đối soát.
     *
     * <p><b>WHY chặn HAI đầu thay vì chỉ "cũ hơn X phút"?</b><br>
     * Cận trên loại đơn vừa tạo: phụ huynh có thể đang trả dở, hỏi vendor lúc này
     * chỉ tốn lượt gọi và luôn ra "chưa thanh toán".<br>
     * Cận dưới loại đơn quá cũ: đơn nằm PENDING nhiều ngày gần như chắc chắn là
     * khách bỏ ngang. Không chặn thì mỗi lần chạy job lại quét lại toàn bộ lịch sử,
     * số lần gọi API vendor phình theo tuổi đời hệ thống.</p>
     *
     * <p>Sắp xếp theo createdAt để log đọc theo thứ tự thời gian khi cần truy vết.</p>
     */
    @Query("""
            SELECT i FROM TuitionPaymentIntent i
            WHERE i.status = com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus.PENDING
              AND i.createdAt BETWEEN :from AND :to
            ORDER BY i.createdAt ASC
            """)
    List<TuitionPaymentIntent> findStalePending(@Param("from") java.time.LocalDateTime from,
                                                 @Param("to") java.time.LocalDateTime to);

    /**
     * Intent PENDING của các registration thuộc 1 phụ huynh — nguồn cho màn
     * "Học phí" trên app family. Chỉ REGISTRATION (sourceRefId trỏ
     * registration_requests.id) — mirror đúng ranh giới hiện tại của
     * TuitionPaymentIntent, chưa có nguồn nào khác cần đọc theo parentId.
     */
    @Query("""
            SELECT i FROM TuitionPaymentIntent i
            WHERE i.sourceType = com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType.REGISTRATION
              AND i.status = com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus.PENDING
              AND i.sourceRefId IN (
                  SELECT r.id FROM RegistrationRequest r
                  WHERE r.parentId = :parentId
                    AND r.status = com.moovpark.moovparkbackend.models.enums.RegistrationStatus.PAID
              )
            ORDER BY i.createdAt DESC
            """)
    List<TuitionPaymentIntent> findPendingByParentId(@Param("parentId") Integer parentId);

    /** Có link PENDING nào của nguồn này mới tạo sau {@code since} không — phụ huynh đang trong lúc trả tiền. */
    boolean existsBySourceTypeAndSourceRefIdAndStatusAndCreatedAtAfter(
            TuitionPaymentSourceType sourceType, Integer sourceRefId,
            com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus status, java.time.LocalDateTime since);

    boolean existsBySourceTypeAndSourceRefIdInAndStatusAndCreatedAtAfter(
            TuitionPaymentSourceType sourceType, java.util.Collection<Integer> sourceRefIds,
            com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus status, java.time.LocalDateTime since);

    /** Intent mới nhất của một nguồn — app hiện kết cục lần trả gần nhất (đang chờ / thất bại / đã huỷ). */
    Optional<TuitionPaymentIntent> findFirstBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(
            TuitionPaymentSourceType sourceType, Integer sourceRefId);

    /**
     * Dedupe (Pha 2): intent PENDING còn "dùng được" của 1 nguồn cụ thể — PH
     * tự bấm trả nhiều lần không tạo link mới liên tục (mỗi lần tạo link mới
     * là 1 orderCode mới gửi vendor, spam không cần thiết). Mới nhất trước —
     * nếu nhiều dòng PENDING tồn tại (không nên xảy ra ở luồng bình thường),
     * lấy dòng gần nhất là lựa chọn an toàn nhất.
     */
    Optional<TuitionPaymentIntent> findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            TuitionPaymentSourceType sourceType, Integer sourceRefId,
            com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus status,
            java.time.LocalDateTime now);
}
