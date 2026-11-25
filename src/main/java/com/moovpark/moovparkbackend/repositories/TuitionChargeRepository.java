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
import java.time.LocalDate;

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
     * Khoản thu còn nợ (DUE) của 1 học sinh, gom theo tiền tệ: [currencyCode, count, sum(totalAmount)].
     * Dùng để cảnh báo trước khi duyệt xoá dữ liệu (TC-C-17).
     */
    @Query("SELECT c.currencyCode, COUNT(c), SUM(c.totalAmount) FROM TuitionCharge c "
            + "WHERE c.studentId = :studentId AND c.status = com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus.DUE "
            + "GROUP BY c.currencyCode ORDER BY c.currencyCode")
    List<Object[]> summarizeDueByStudent(@Param("studentId") Integer studentId);

    /**
     * Claims the right to remind a charge: stamps {@code lastRemindedAt} only when no reminder was sent after
     * {@code threshold}. One atomic statement, so two staff clicking at once cannot both deliver (TC-E-04).
     *
     * @return 1 when this caller may send, 0 when a recent reminder already went out
     */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @Query("UPDATE TuitionCharge c SET c.lastRemindedAt = :now "
            + "WHERE c.id = :id AND (c.lastRemindedAt IS NULL OR c.lastRemindedAt < :threshold)")
    int markReminded(@Param("id") Integer id, @Param("now") java.time.LocalDateTime now,
                     @Param("threshold") java.time.LocalDateTime threshold);

    /**
     * Scope read before taking a row lock: the caller must reject another tenant's charge before
     * locking it, otherwise a 403/404 probe also locks a foreign row (P2-7). Deliberately a projection,
     * so it does not populate the entity cache that {@link #findByIdForUpdate} must refresh.
     */
    @Query("SELECT c.partnerId, c.studentId FROM TuitionCharge c WHERE c.id = :id")
    List<Object[]> findScopeById(@Param("id") Integer id);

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

    /** Mọi phiếu thu của 1 đơn (mọi trạng thái) — dọn link/phiếu khi đơn đổi trạng thái. */
    List<TuitionCharge> findByRegistrationRequestId(Integer registrationRequestId);

    /** Phiếu thu đã được thanh toán bằng các hoá đơn này — để biết hoá đơn nào đã đi qua phiếu thu. */
    List<TuitionCharge> findByInvoiceIdIn(java.util.Collection<Integer> invoiceIds);

    /** Đợt C hub Thu tiền: khoản phải thu của 1 scope (partner + zone con hoặc 1 zone). */
    List<TuitionCharge> findByPartnerIdInOrderByCreatedAtDesc(java.util.Collection<Integer> partnerIds);

    List<TuitionCharge> findByPartnerIdInAndStatusOrderByCreatedAtDesc(
            java.util.Collection<Integer> partnerIds, TuitionChargeStatus status);

    List<TuitionCharge> findByStudentIdInAndPartnerIdInAndStatusAndDueDateBefore(
            java.util.Collection<Integer> studentIds,
            java.util.Collection<Integer> partnerIds,
            TuitionChargeStatus status,
            LocalDate asOf);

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

    /** Khoản thu của một nhóm học viên — dùng khi người giám hộ phụ có quyền đóng tiền (A9-02). */
    List<TuitionCharge> findByStudentIdInAndStatusOrderByCreatedAtDesc(java.util.Collection<Integer> studentIds, TuitionChargeStatus status);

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

    /** Phiếu thu đã trả gần nhất của học viên ở một lớp có gắn gói học phí — để nạp thêm buổi theo đúng gói đã mua. */
    Optional<TuitionCharge> findFirstByStudentIdAndClassIdAndStatusAndTuitionPlanIdIsNotNullOrderByPaidAtDesc(
            Integer studentId, Integer classId, TuitionChargeStatus status);

    // ──────────────────── Executive Dashboard (docs/EXECUTIVE_DASHBOARD_PLAN.md) ────────────────────

    /**
     * Cong no qua han theo branch — SNAPSHOT tai 2 moc (asOfFrom/asOfTo), nguon cua
     * ReceivableMetricProvider.
     * <p>
     * WHY snapshot bang due_date thay vi trang thai OVERDUE luu san: xem
     * {@link TuitionChargeStatus} doc comment — "qua han" la ham dan xuat
     * (dueDate < moc && status = DUE), khong phai trang thai luu.
     * <p>
     * WHY day KHONG phai 1 chi so "flow" nhu Revenue (khong FILTER theo occurred_at
     * trong khoang [from,to]): cong no la SO DU (stock), khong phai dong tien phat
     * sinh trong ky. curValue = tong dang qua han TINH DEN THOI DIEM :asOfTo.
     * prevValue = tong qua han TINH DEN THOI DIEM :asOfFrom — dung de FE ve delta,
     * NHUNG ca 2 deu loc theo status HIEN TAI (khong co lich su trang thai). Charge
     * qua han o :asOfFrom nhung da duoc thu tien sau do se KHONG con tinh vao
     * prevValue nua (status da chuyen PAID) → delta thien ve "cai thien" nhieu hon
     * thuc te thu hoi duoc trong ky. Chap nhan duoc cho muc dich xep hang chi nhanh,
     * KHONG dung con so nay cho bao cao ke toan chinh xac tuyet doi.
     */
    @Query(value = """
            SELECT c.partner_id                                                                            AS branchId,
                   COALESCE(SUM(c.total_amount) FILTER (WHERE c.status = 'DUE' AND c.due_date < :asOfTo), 0)   AS curValue,
                   COALESCE(SUM(c.total_amount) FILTER (WHERE c.status = 'DUE' AND c.due_date < :asOfFrom), 0) AS prevValue
            FROM tuition_charges c
            WHERE c.partner_id IN (:branchIds)
            GROUP BY c.partner_id
            """, nativeQuery = true)
    List<BranchAmountRow> aggregateOverdueSnapshotByBranch(
            @Param("branchIds") List<Integer> branchIds,
            @Param("asOfFrom") java.time.LocalDate asOfFrom,
            @Param("asOfTo") java.time.LocalDate asOfTo
    );

    /** TC-E-18: overdue snapshot restricted to one currency (no conversion). */
    @Query(value = """
            SELECT c.partner_id                                                                            AS branchId,
                   COALESCE(SUM(c.total_amount) FILTER (WHERE c.status = 'DUE' AND c.due_date < :asOfTo), 0)   AS curValue,
                   COALESCE(SUM(c.total_amount) FILTER (WHERE c.status = 'DUE' AND c.due_date < :asOfFrom), 0) AS prevValue
            FROM tuition_charges c
            WHERE c.partner_id IN (:branchIds)
              AND c.currency_code = :currency
            GROUP BY c.partner_id
            """, nativeQuery = true)
    List<BranchAmountRow> aggregateOverdueSnapshotByBranch(
            @Param("branchIds") List<Integer> branchIds,
            @Param("asOfFrom") java.time.LocalDate asOfFrom,
            @Param("asOfTo") java.time.LocalDate asOfTo,
            @Param("currency") String currency
    );

    /** Currency evidence for amounts contributing to the current overdue stock. */
    @Query(value = """
            SELECT c.currency_code, COUNT(*)
            FROM tuition_charges c
            WHERE c.partner_id IN (:branchIds)
              AND c.status = 'DUE' AND c.due_date < :asOfTo
            GROUP BY c.currency_code
            """, nativeQuery = true)
    List<Object[]> currencyGroupsForOverdueSnapshot(
            @Param("branchIds") List<Integer> branchIds,
            @Param("asOfTo") java.time.LocalDate asOfTo);

    /** Projection tien te: [branchId, curValue, prevValue]. */
    interface BranchAmountRow {
        Integer getBranchId();
        java.math.BigDecimal getCurValue();
        java.math.BigDecimal getPrevValue();
    }
}
