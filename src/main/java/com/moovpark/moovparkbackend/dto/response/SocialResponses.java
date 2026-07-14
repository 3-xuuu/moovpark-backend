package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

import java.time.LocalDateTime;

/**
 * Response cho luồng kết nối mạng xã hội.
 */
public class SocialResponses {

    /** URL mở hộp thoại đăng nhập Facebook. Rỗng {@code configured=false} → server chưa bật tích hợp. */
    @Builder
    public record ConnectUrlResponse(
            boolean configured,
            String url
    ) {}

    /**
     * Một Page ứng viên để trung tâm chọn kết nối (trả về ở bước callback OAuth).
     *
     * <p>{@code encryptedToken} = Page Access Token đã mã hoá server-side; FE giữ tạm
     * và gửi lại khi chốt kết nối. Không lộ token thật ra client.</p>
     */
    @Builder
    public record PageOption(
            String pageId,
            String pageName,
            boolean igLinked,
            String igAccountId,
            String igUsername,
            String encryptedToken
    ) {}

    /** Một Page đã kết nối. KHÔNG kèm token. */
    @Builder
    public record ConnectionResponse(
            Integer id,
            String pageId,
            String pageName,
            boolean igLinked,
            String igUsername,
            String status,
            String lastError,
            /** partnerId sở hữu lead từ Page này (root hoặc chi nhánh). */
            Integer partnerId,
            LocalDateTime createdAt
    ) {}
}
