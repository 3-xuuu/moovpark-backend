package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.PaymentBankOption;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofPage;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofSummary;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Chuyển khoản tay + upload ảnh khi trung tâm CHƯA connect cổng thanh toán
 * (docs/TUITION_PLAN.md — fallback cho TUITION_CHARGE và MOOVPASS_TOPUP).
 */
public interface ManualPaymentProofService {

    /**
     * STK trung tâm hiện cho phụ huynh chuyển khoản — resolve theo center sở hữu nguồn.
     * Đợt D: kèm mã đối chiếu + VietQR động (VND + có bankBin) đã khoá số tiền/nội dung.
     */
    List<PaymentBankOption> listBankAccounts(TuitionPaymentSourceType sourceType, Integer sourceRefId, Integer parentId);

    /**
     * Phụ huynh nộp ảnh chuyển khoản — vào PENDING chờ staff duyệt.
     * Số tiền luôn ĐỌC TỪ NGUỒN (charge/request), KHÔNG nhận từ client.
     *
     * <p>Đợt A (COLLECTION_HUB_PLAN): STK nhận BẮT BUỘC khi trung tâm có danh sách;
     * {@code sender.senderName} bắt buộc (tên chủ TK gửi — staff đối chiếu sao kê
     * bằng cái này, không phải tên PH trong app).</p>
     */
    ProofSummary submit(TuitionPaymentSourceType sourceType, Integer sourceRefId, Integer parentId,
                        Integer bankAccountIndex, String note, PaymentSenderInfo sender,
                        MultipartFile proofImage);

    /** Lịch sử nộp của 1 phụ huynh — màn app. */
    List<ProofSummary> listForParent(Integer parentId);

    /** Hàng chờ duyệt của 1 center — tab admin (chỉ PENDING, không phân trang; giữ cho FE cũ). */
    List<ProofSummary> listPendingForPartner(Integer partnerId);

    /**
     * Đợt B: hàng chờ + lịch sử có tab/tìm/phân trang. Scope = chủ STK ∈ (partner + zone
     * con). {@code status} null = tất cả. {@code q} khớp không phân biệt hoa thường trên
     * tên PH/HV/lớp/chi nhánh, số tiền, mã GD, tên người gửi, STK nhận.
     */
    ProofPage listForStaff(Integer partnerId, ManualPaymentProofStatus status, String q, int page, int size);

    /** Staff xác nhận đã nhận tiền — áp side-effect (settle charge / cộng buổi). */
    ProofSummary confirm(Integer proofId, Integer partnerId, Integer staffUserId);

    /** Staff từ chối — phụ huynh nộp lại được. */
    ProofSummary reject(Integer proofId, Integer partnerId, Integer staffUserId, String reason);
}
