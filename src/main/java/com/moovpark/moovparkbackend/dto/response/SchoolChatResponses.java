package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class SchoolChatResponses {

    /** Một kênh nội bộ phòng ban. */
    @Builder
    public record DeptChannel(
            String room,
            /** StaffRole của phòng — client tự dịch sang tên hiển thị. */
            String role,
            Integer partnerId,
            String partnerName,
            String lastMessage,
            String lastAt,
            long unread
    ) {}

    /**
     * Một luồng trong hàng đợi "Nhà trường": phụ huynh hoặc giáo viên đang chờ trả lời.
     *
     * @param awaiting tin cuối KHÔNG do nhân viên gửi → chưa ai đáp. Đây là cờ mà lễ tân
     *                 nhìn đầu tiên; số tin chưa đọc chỉ nói riêng về mắt của họ.
     */
    @Builder
    public record DeskThread(
            String room,
            Integer askerUserId,
            String askerName,
            String lastMessage,
            String lastAt,
            long unread,
            boolean awaiting
    ) {}

    /**
     * Một phụ huynh trong danh bạ, kèm sẵn tên room 1-1.
     *
     * <p>Room do server tính: thứ tự hai id trong {@code teacher_<lo>_<hi>} là quy ước,
     * và mỗi client tự ghép là mỗi client có cơ hội ghép ngược.</p>
     *
     * @param userId null = phụ huynh có hồ sơ nhưng chưa có tài khoản đăng nhập → chưa
     *               nhắn tin được. Client phải ẩn nút chat thay vì mở room hỏng.
     */
    @Builder
    public record ParentContact(
            Integer parentId,
            Integer userId,
            String fullName,
            String phone,
            String email,
            String room
    ) {}
}
