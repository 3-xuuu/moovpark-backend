package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BankAccountResponses.BankAccountDetail;
import com.moovpark.moovparkbackend.dto.response.ManualPaymentProofResponses.ProofSummary;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Chuyển khoản tay + upload ảnh khi trung tâm CHƯA connect cổng thanh toán
 * (docs/TUITION_PLAN.md — fallback cho TUITION_CHARGE và MOOVPASS_TOPUP).
 */
public interface ManualPaymentProofService {

    /** STK trung tâm hiện cho phụ huynh chuyển khoản — resolve theo center sở hữu nguồn. */
    List<BankAccountDetail> listBankAccounts(TuitionPaymentSourceType sourceType, Integer sourceRefId, Integer parentId);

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

    /** Hàng chờ duyệt của 1 center — tab admin. */
    List<ProofSummary> listPendingForPartner(Integer partnerId);

    /** Staff xác nhận đã nhận tiền — áp side-effect (settle charge / cộng buổi). */
    ProofSummary confirm(Integer proofId, Integer partnerId, Integer staffUserId);

    /** Staff từ chối — phụ huynh nộp lại được. */
    ProofSummary reject(Integer proofId, Integer partnerId, Integer staffUserId, String reason);
}
