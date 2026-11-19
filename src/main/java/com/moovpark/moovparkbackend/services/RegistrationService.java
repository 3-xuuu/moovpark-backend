package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.dto.request.CreatePaymentIntentRequest;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentForParentResponse;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.RegistrationResponse;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.RegistrationTerms;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

public interface RegistrationService {

    // ──── CRUD ────
    /**
     * @deprecated Tra ve TOAN BO requests cung 3 dropdown — FE migrate sang
     *             {@link #pageRequests(Integer, String, Pageable)} + endpoint
     *             rieng cho dropdown data de tan dung pagination.
     */
    @Deprecated
    RegistrationResponse.RegisterFormPage listRegisterForm(Integer partnerId);

    /**
     * Paginated registration requests. 2-query pattern.
     */
    Page<RegistrationResponse.RegistrationSummary> pageRequests(
            Integer partnerId, String search, Pageable pageable);

    RegistrationResponse.RegistrationSummary getRequest(Integer requestId, Integer partnerId);

    /** Chi tiết đơn + thông tin thanh toán/hóa đơn (modal "Xem chi tiết"). */
    RegistrationResponse.RegistrationDetail getRegistrationDetail(Integer requestId, Integer partnerId);

    void saveRequest(com.moovpark.moovparkbackend.dto.request.RegistrationRequest request, Integer partnerId);

    void deleteRequest(Integer requestId, Integer partnerId);

    // ──── Workflow ────
    RegistrationRequest registerClass(Integer studentId, Integer classId, Integer parentId);

    RegistrationTerms registrationTerms(Integer studentId, Integer classId);

    RegistrationRequest registerClassAccepted(Integer studentId, Integer classId, Integer parentId,
                                              boolean termsAccepted, String termsVersion);

    void approve(Integer requestId, Integer partnerId);

    /**
     * Duyệt đơn. Duyệt = giữ chỗ chờ tiền, nên kiểm sĩ số lớp: lớp đã đủ (học viên đang học + đơn đang giữ chỗ)
     * thì chặn, trừ khi {@code capacityOverrideReason} có giá trị — caller (controller) chỉ truyền khi người bấm là
     * chủ trung tâm; lý do được ghi vào ghi chú đơn để dấu vết kiểm toán còn lại.
     */
    void approve(Integer requestId, Integer partnerId, String capacityOverrideReason);

    void reject(Integer requestId, Integer partnerId, String reason);

    /**
     * Huỷ đơn đã duyệt mà chưa thu tiền (PAID → CANCELLED): huỷ phiếu thu chưa thu + link thanh toán đang chờ,
     * báo phụ huynh. Đơn đã thu tiền (CONFIRMED) dùng {@link #cancelConfirmed}.
     */
    void cancelAwaitingPayment(Integer requestId, Integer partnerId, String reason);

    /**
     * Nhả chỗ của đơn đã duyệt quá hạn giữ chỗ (PAID → EXPIRED): huỷ phiếu thu + link, báo phụ huynh, lead quay lại
     * "đã tư vấn". Idempotent và an toàn khi chạy đồng thời với thanh toán.
     *
     * @return true nếu đã nhả chỗ
     */
    boolean expireAwaitingPayment(Integer requestId);

    /**
     * Xếp học viên vào lớp KHÔNG thu tiền (quyền học lại của cam kết đầu ra): tạo đơn, duyệt (kiểm sĩ số và quota như mọi đơn),
     * ghi hoá đơn 0 đồng, vào lớp, cấp thẻ và báo phụ huynh. Không qua phiếu thu hay cổng thanh toán. Lỗi sĩ số / lớp đóng /
     * đã đăng ký rồi → {@link com.moovpark.moovparkbackend.exceptions.BusinessException}, cả giao dịch rollback.
     *
     * @return id đơn đăng ký vừa tạo (đã CONFIRMED)
     */
    Integer enrollWithoutPayment(Integer studentId, Integer classId, String reason, Integer actorUserId);

    /** Phụ huynh nhận chỗ được mời từ hàng chờ (WAITLISTED → PAID). 404 nếu đơn không phải của phụ huynh này. */
    void acceptSeatOffer(Integer requestId, Integer parentId);

    /** Phụ huynh từ chối chỗ được mời / rút khỏi hàng chờ; chỗ chuyển cho người kế. */
    void declineSeatOffer(Integer requestId, Integer parentId);

    /** Gia hạn giữ chỗ thêm {@code hours} giờ cho đơn đang chờ tiền. */
    void extendSeatHold(Integer requestId, Integer partnerId, int hours);

    /**
     * Huỷ registration đã CONFIRMED (student nghỉ học giữa chừng).
     * <p>
     * Side-effects:
     *  - Transition CONFIRMED → CANCELLED.
     *  - Revoke toàn bộ bundled pass chưa scan.
     *  - Mark StudentClass withdrawn (caller giữ học sinh trong roster để
     *    audit, không xoá hard).
     * <p>
     * Hoàn tiền KHÔNG xử lý ở đây — chính sách refund khác nhau theo Partner,
     * sẽ là 1 endpoint kế toán riêng tham chiếu Invoice + Wallet.
     */
    void cancelConfirmed(Integer requestId, Integer partnerId, String reason);

    /**
     * Như {@link #cancelConfirmed} nhưng KHÔNG đảo doanh thu: dùng khi rút lớp theo luật §12.6, nơi doanh thu chỉ đảo đúng
     * số tiền thực trả lại và do {@code EnrollmentExitService} ghi.
     */
    void cancelConfirmedKeepingRevenue(Integer requestId, Integer partnerId, String reason);

    /**
     * THE critical workflow: upload proof → create invoice → confirm registration → create StudentClass.
     *
     * @param caller người bấm xác nhận — {@code caller.getId()} ghi vào
     *               Invoice.confirmedBy (đợt A). ROLE-AUDIT P0-11 (Đợt D): đổi từ
     *               {@code Integer staffUserId} vì cần resolve caller có phải chủ
     *               trường không (staff chỉ gõ tay số tiền được khi đơn ĐÃ có khoản
     *               thu, xem {@code RegistrationServiceImpl
     *               .assertAmountAllowedForRegistration}).
     */
    void confirmInvoice(ConfirmInvoiceRequest request, MultipartFile proof, Integer partnerId, User caller);

    /**
     * TC-E-09: the final installment settled the charge. Move the registration PAID → CONFIRMED
     * and enroll the student without creating a second, full-amount invoice.
     */
    void finalizeInstallmentPayoff(Integer chargeId, Integer lastInvoiceId);

    // ──── Thanh toán online (PayOS...) ────

    /**
     * Staff chốt số tiền (bằng tay — chưa có giá học phí lưu sẵn, xem
     * TuitionPaymentIntent javadoc) → tạo link thanh toán cho registration đã
     * PAID (đã duyệt). Gửi link trả về cho phụ huynh tự trả.
     *
     * @param caller ROLE-AUDIT P0-11 (Đợt D): staff chỉ gõ tay số tiền được khi đơn
     *               ĐÃ có khoản thu (xem {@code RegistrationServiceImpl
     *               .assertAmountAllowedForRegistration}); chủ trường không giới hạn.
     */
    PaymentIntentResponse createPaymentIntent(Integer registrationRequestId,
                                               CreatePaymentIntentRequest request, Integer partnerId, User caller);

    /**
     * Áp dụng 1 giao dịch cổng thanh toán ĐÃ VERIFY CHỮ KÝ (caller — webhook
     * handler — chịu trách nhiệm verify TRƯỚC khi gọi vào đây) vào đúng
     * intent. Idempotent: gọi lại (webhook retry) không cấp MoovPass 2 lần.
     * Amount không khớp → KHÔNG áp dụng, giữ nguyên PENDING (không đoán).
     *
     * @param intentId      TuitionPaymentIntent.id (= orderCode phía cổng)
     * @param paidAmount    số tiền cổng báo đã nhận (đơn vị VND nguyên)
     * @param transactionId mã giao dịch phía cổng — lưu vào Invoice.paymentReference
     * @param provider      tên cổng (vd "PAYOS") — lưu vào Invoice.paymentProvider
     * @return true nếu đã áp dụng thành công (hoặc đã PAID từ trước — idempotent);
     *         false nếu intent không tồn tại / registration không còn PAID /
     *         amount không khớp — caller tự quyết log mức nào.
     */
    boolean applyOnlinePayment(Long intentId, long paidAmount, String transactionId, String provider);

    /**
     * Intent PENDING của các con thuộc 1 phụ huynh — màn "Học phí" trên app.
     * Chỉ trả khoản CÒN CHỜ trả (PAID/CANCELLED không hiện — đã xong hoặc đã huỷ).
     */
    List<PaymentIntentForParentResponse> getPendingPaymentIntentsForParent(Integer parentId);

    /**
     * Đơn đăng ký đã duyệt, đọc theo scope của caller (mirror
     * {@code findOwnedRequest} — root quản được cả zone con). Dùng bởi
     * {@code TuitionChargeService.generateForRegistration} (Pha 2) để verify
     * ownership trước khi sinh charge, tránh 2 service tự viết lại cùng 1
     * đoạn check "root hay đúng chủ zone".
     */
    RegistrationRequest getOwnedRequest(Integer requestId, Integer partnerId);

    /**
     * Xác nhận thanh toán học phí đến từ 1 {@code TuitionCharge} đã verify
     * (Pha 2) — mirror {@link #applyOnlinePayment} nhưng nguồn evidence là
     * charge thay vì gõ tay lúc tạo intent. Khoá + transition registration
     * TRONG method này (không phải trách nhiệm của
     * {@code TuitionChargeServiceImpl}) — giữ đúng nguyên tắc CHỈ 1 chỗ tạo
     * Invoice/enroll/ledger/MoovPass.
     *
     * @param custodianNodeId merchant đã nhận tiền ({@code intent.gatewayPartnerId}, L5) —
     *                        ghi vào {@code Invoice.custodianNodeId}; null với intent cũ.
     * @return Invoice vừa tạo nếu áp dụng thành công; {@code Optional.empty()}
     *         nếu registration không tồn tại hoặc không còn PAID (đã
     *         CONFIRMED/CANCELLED qua luồng khác) — caller (TuitionChargeServiceImpl)
     *         tự quyết không settle charge trong trường hợp đó.
     */
    Optional<Invoice> confirmChargePayment(TuitionCharge charge, String provider, String transactionId,
                                           Integer custodianNodeId);

    /** Settle from credit applications already written atomically by TuitionCreditPaymentService. */
    Optional<Invoice> confirmChargePaymentCredit(TuitionCharge charge, Integer actorUserId);

    record MixedCreditEvidence(java.math.BigDecimal creditAmount, String requestHash,
            com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod method,
            Integer custodianNodeId, com.moovpark.moovparkbackend.models.BankAccount bankSnapshot,
            String paymentReference, String paymentProvider) {}

    /** Credit applications and manual collection belong to the caller's settlement transaction. */
    Optional<Invoice> confirmChargePaymentMixed(TuitionCharge charge, Integer actorUserId, MixedCreditEvidence evidence);

    /**
     * Mirror {@link #confirmChargePayment} cho luồng chuyển khoản tay — nhận cả proof để
     * chép ảnh + STK snapshot + người gửi + reviewedBy sang Invoice (đợt A), xem impl.
     */
    Optional<Invoice> confirmChargePaymentManual(TuitionCharge charge, ManualPaymentProof proof);

    // ──── Queries ────
    List<RegistrationRequest> getByPartner(Integer partnerId);

    List<RegistrationRequest> getByStudent(Integer studentId);

    List<Attendance> getSessionsByStudentId(Integer studentId);
}
