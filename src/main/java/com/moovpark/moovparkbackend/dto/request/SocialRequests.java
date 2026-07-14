package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request cho luồng kết nối mạng xã hội (Facebook / Instagram) của trung tâm.
 */
public class SocialRequests {

    /** FE gửi {@code code} nhận được sau khi Meta redirect về từ hộp thoại OAuth. */
    public record CallbackRequest(
            @NotBlank(message = "code is required")
            String code
    ) {}

    /**
     * Chốt kết nối một Page cụ thể mà người dùng đã chọn từ danh sách trả về ở
     * bước callback.
     *
     * <p>{@code encryptedToken} là Page Access Token đã MÃ HOÁ server-side ở bước
     * callback — FE giữ tạm rồi gửi lại, không giải mã được. Nhờ vậy luồng kết nối
     * không cần lưu trạng thái phiên ở server giữa hai bước.</p>
     *
     * <p>{@code branchId} (tuỳ chọn) cho phép chủ trung tâm gắn Page vào một chi nhánh
     * — lead từ Page đó sẽ về thẳng chi nhánh. Null → về node gốc.</p>
     */
    public record ConnectRequest(
            @NotBlank(message = "pageId is required")
            String pageId,
            String pageName,
            String igAccountId,
            String igUsername,
            @NotBlank(message = "token is required")
            String encryptedToken,
            Integer branchId
    ) {}
}
