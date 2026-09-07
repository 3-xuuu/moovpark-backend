package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SavePayOsRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SaveStripeRequest;
import com.moovpark.moovparkbackend.dto.request.TuitionPaymentProviderRequests.SaveVnPayRequest;
import com.moovpark.moovparkbackend.dto.response.TuitionPaymentProviderResponses.ProviderStatus;

/**
 * Quản lý cấu hình vendor thu học phí của 1 center (xem TuitionPaymentGateway
 * javadoc — hoàn toàn tách biệt subscription).
 */
public interface TuitionPaymentProviderService {

    ProviderStatus getStatus(Integer partnerId);

    /** Upsert — center đã có cấu hình khác thì bị GHI ĐÈ (1 center = 1 vendor active tại 1 thời điểm). */
    void savePayOs(Integer partnerId, SavePayOsRequest request);

    /**
     * Upsert cấu hình VNPAY của center. Cùng quy tắc ghi đè như {@link #savePayOs}:
     * lưu VNPAY sẽ thay thế hoàn toàn cấu hình PayOS cũ (nếu có), vì bảng ràng buộc
     * mỗi partner chỉ một vendor.
     */
    void saveVnPay(Integer partnerId, SaveVnPayRequest request);

    /**
     * Upsert cấu hình Stripe của center — dành cho trung tâm ngoài Việt Nam (PayOS và
     * VNPAY chỉ thu VND). Cùng quy tắc ghi đè như {@link #savePayOs}.
     */
    void saveStripe(Integer partnerId, SaveStripeRequest request);

    void delete(Integer partnerId);
}
