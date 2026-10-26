package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.ApproveRequest;
import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.RejectRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpQuote;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpRequestSummary;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.models.User;

import java.util.List;

/**
 * Phụ huynh XIN nạp thêm buổi vào thẻ Session Pass, staff DUYỆT mới cho trả
 * tiền (docs/TUITION_PLAN.md Pha 3). Xem javadoc {@code MoovPassTopUpServiceImpl}
 * để biết vì sao tách khỏi MoovPassKeyService (đó là thao tác của STAFF).
 */
public interface MoovPassTopUpService {

    /** Báo giá THAM KHẢO — không nhất thiết khớp giá staff chốt lúc duyệt. */
    TopUpQuote quote(Integer keyId, Integer parentId);

    /** Phụ huynh tạo yêu cầu — vào PENDING, chưa có giá nào chốt. */
    TopUpRequestSummary requestTopUp(Integer keyId, Integer parentId, int requestedSessions);

    /** Lịch sử yêu cầu của 1 phụ huynh — màn app. */
    List<TopUpRequestSummary> listForParent(Integer parentId);

    /**
     * Sinh link thanh toán cho request ĐÃ APPROVED.
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException khi request
     *         chưa được duyệt hoặc đã ở trạng thái khác
     */
    PaymentIntentResponse createPaymentIntent(Integer requestId, Integer parentId);

    /** Hàng chờ duyệt của 1 center — tab admin. */
    List<TopUpRequestSummary> listPendingForPartner(Integer partnerId);

    /** Yêu cầu đã duyệt, còn chờ thanh toán trong phạm vi node. */
    List<TopUpRequestSummary> listApprovedForPartner(Integer partnerId);

    /**
     * Staff chốt số buổi + giá, mở đường cho phụ huynh trả tiền.
     * PENDING → APPROVED. Không cộng buổi ngay — chỉ cộng sau khi cổng xác
     * nhận đã thu tiền (xem {@code applyOnlinePayment}).
     *
     * @param caller ROLE-AUDIT P0-11 (Đợt D): nhân viên giảm giá tối đa
     *               {@link com.moovpark.moovparkbackend.models.FinanceSettings
     *               #effectiveMaxDiscountPercentForStaff()}% so với giá gốc, bắt buộc lý
     *               do; vượt trần chỉ chủ trường làm được (không giới hạn). Đổi từ
     *               {@code Integer staffUserId} vì cần resolve caller có phải chủ
     *               trường không.
     */
    TopUpRequestSummary approve(Integer requestId, Integer partnerId, User caller, ApproveRequest request);

    /** PENDING → REJECTED. Phụ huynh xin lại được (tạo request mới). */
    TopUpRequestSummary reject(Integer requestId, Integer partnerId, RejectRequest request);
}
