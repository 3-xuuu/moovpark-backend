package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Ngữ cảnh phụ huynh ĐÃ ĐĂNG NHẬP cho Moov AI (family-web) — plan AI_SERVICE §14 câu 8.
 *
 * <p>WHY record riêng, không tái dùng {@code KidsmoovResponses.ScheduleDto}: DTO đó kéo
 * theo lessons/attachments/cccd/dateOfBirth — thừa token cho LLM và lộ PII. Ở đây chỉ
 * giữ đúng thứ trợ lý cần để trả lời "lịch học của con tôi": tên (ai-service mask
 * thành {@code <CHILD_n>} trước khi đưa vào prompt), tuổi, lớp, buổi học 7 ngày tới.</p>
 */
public record AiParentContextResponse(
        Integer parentId,
        String parentName,
        /** SĐT PH trong hồ sơ — ai-service đưa vào vault thành <PHONE_n> để AI tạo lead mà không hỏi lại số. */
        String parentPhone,
        Integer partnerId,
        /** yyyy-MM-dd theo timezone của partner (country). */
        String today,
        List<Child> children,
        /** Buổi học của các con trong cửa sổ [today, today+7], sắp theo ngày/giờ. */
        List<Session> sessions,
        /**
         * Phụ huynh đã đồng ý AI_PROCESSING chưa. false → {@code children} và {@code sessions} luôn rỗng (dữ liệu của
         * trẻ không được đưa vào AI); ai-service dựa vào cờ này để nói rõ lý do thay vì "không có con nào".
         */
        boolean childDataConsent
) {
    public record Child(Integer studentId, String name, Integer age, String status, List<String> classes) {}

    public record Session(
            String date, String start, String end,
            String className, String teacherName, String status,
            /** studentId của các con dự buổi này (map ngược sang tên ở ai-service). */
            List<Integer> studentIds
    ) {}
}
