package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.dto.response.RegistrationResponse;
import com.moovpark.moovparkbackend.models.Attendance;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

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

    void approve(Integer requestId, Integer partnerId);

    void reject(Integer requestId, Integer partnerId, String reason);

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

    /** THE critical workflow: upload proof → create invoice → confirm registration → create StudentClass. */
    void confirmInvoice(ConfirmInvoiceRequest request, MultipartFile proof, Integer partnerId);

    // ──── Queries ────
    List<RegistrationRequest> getByPartner(Integer partnerId);

    List<RegistrationRequest> getByStudent(Integer studentId);

    List<Attendance> getSessionsByStudentId(Integer studentId);
}
