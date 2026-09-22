package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TuitionChargeRepository extends JpaRepository<TuitionCharge, Integer> {

    /**
     * Khoá row TRƯỚC khi webhook đọc/ghi — mirror
     * TuitionPaymentIntentRepository.findByIdForUpdate. PHẢI là lần chạm DB
     * đầu tiên tới row này trong transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM TuitionCharge c WHERE c.id = :id")
    Optional<TuitionCharge> findByIdForUpdate(@Param("id") Integer id);

    /**
     * Khoá charge DUE của 1 registration (nếu có) — dùng ở đầu
     * {@code RegistrationServiceImpl.confirmInvoice} (luồng tay) TRƯỚC khi
     * khoá registration, ĐÚNG THỨ TỰ với luồng cổng
     * (TuitionChargeServiceImpl.applyOnlinePayment: charge → registration).
     * Đảo thứ tự ở 1 trong 2 luồng sẽ deadlock khi cả 2 đụng cùng 1 cặp
     * (charge, registration) cùng lúc — 1 giữ charge chờ registration, 1 giữ
     * registration chờ charge. Trả Optional.empty() (không lock gì) khi
     * registration không có charge nào đang DUE — chi phí bằng 0 cho luồng
     * legacy (staff gõ tay, không qua TuitionPlan).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM TuitionCharge c WHERE c.registrationRequestId = :registrationRequestId AND c.status = :status")
    Optional<TuitionCharge> findByRegistrationRequestIdAndStatusForUpdate(
            @Param("registrationRequestId") Integer registrationRequestId,
            @Param("status") TuitionChargeStatus status);

    /**
     * Charge mới nhất của 1 registration, KHÔNG khoá row — chỉ để đọc currency lúc
     * dựng link thanh toán (xem RegistrationServiceImpl.resolvePaymentCurrency).
     * Cố ý tách khỏi bản ForUpdate ở trên: lấy khoá bi quan chỉ để đọc 3 ký tự currency
     * sẽ chặn oan luồng xác nhận tay đang chạy song song.
     */
    Optional<TuitionCharge> findFirstByRegistrationRequestIdOrderByCreatedAtDesc(Integer registrationRequestId);

    /**
     * Đọc KHÔNG khoá — dùng ở {@code RegistrationServiceImpl.createPaymentIntent}
     * (ROLE-AUDIT P0-11, Đợt D) chỉ để biết đơn đã có khoản thu DUE hay chưa (quyết
     * định staff có được tự gõ số tiền không), không mutate charge nên không cần
     * khoá bi quan như bản {@code ForUpdate} dùng ở confirmInvoice.
     */
    Optional<TuitionCharge> findByRegistrationRequestIdAndStatus(
            Integer registrationRequestId, TuitionChargeStatus status);

    /** Đợt C hub Thu tiền: khoản phải thu của 1 scope (partner + zone con hoặc 1 zone). */
    List<TuitionCharge> findByPartnerIdInOrderByCreatedAtDesc(java.util.Collection<Integer> partnerIds);

    List<TuitionCharge> findByPartnerIdInAndStatusOrderByCreatedAtDesc(
            java.util.Collection<Integer> partnerIds, TuitionChargeStatus status);

    /** Chặn tạo trùng khi staff bấm 2 lần — mirror DB partial unique index. */
    boolean existsByRegistrationRequestIdAndStatusNot(Integer registrationRequestId, TuitionChargeStatus status);

    /**
     * Batch cho danh sách đơn (trang registrations) — FE cần biết đơn nào ĐÃ có
     * khoản thu đang sống (khác CANCELLED) để ẩn/disable nút gõ tay số tiền (ROLE-AUDIT
     * P0-11, Đợt D). 1 query cho cả trang thay vì N truy vấn lặp theo từng dòng.
     */
    @Query("SELECT DISTINCT c.registrationRequestId FROM TuitionCharge c "
            + "WHERE c.registrationRequestId IN :registrationRequestIds AND c.status <> :excludedStatus")
    List<Integer> findRegistrationRequestIdsWithActiveCharge(
            @Param("registrationRequestIds") java.util.Collection<Integer> registrationRequestIds,
            @Param("excludedStatus") TuitionChargeStatus excludedStatus);

    /** Khoản DUE của các con thuộc 1 phụ huynh — màn "Học phí" trên app. */
    List<TuitionCharge> findByParentIdAndStatusOrderByCreatedAtDesc(Integer parentId, TuitionChargeStatus status);

    /** Khoan hoc phi DA THU trong mot khoang — nguon tinh hoa hong tai tuc theo ky luong. */
    List<TuitionCharge> findByPartnerIdInAndStatusAndPaidAtBetween(
            List<Integer> partnerIds, TuitionChargeStatus status,
            java.time.LocalDateTime from, java.time.LocalDateTime to);

    /**
     * Lan dong tien GAN NHAT TRUOC mot moc, cua cung hoc sinh trong cung cay tenant.
     *
     * <p>Dung de tra loi hai cau cung luc: "hoc sinh nay da tung hoc chua?" (co ket qua
     * = tai tuc, khong = tuyen sinh moi) va "lop cu la lop nao?" (de biet giao vien nao
     * duoc huong hoa hong).</p>
     */
    Optional<TuitionCharge> findFirstByStudentIdAndPartnerIdInAndStatusAndPaidAtBeforeOrderByPaidAtDesc(
            Integer studentId, List<Integer> partnerIds, TuitionChargeStatus status,
            java.time.LocalDateTime before);
}
