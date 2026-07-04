package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * AiContextResponse — gói kiến thức public của 1 trung tâm cho Moov AI service.
 *
 * WHY tồn tại (thay vì AI đọc DB trực tiếp)?
 *   → AI service (ai.moovpark.asia) cần dữ liệu theo partnerId để trả lời visitor
 *     trên trang landing. Cho AI truy cập DB trực tiếp = ôm credential DB + ghép
 *     cứng schema + rủi ro rò rỉ chéo tenant. Thay vào đó BE mở 1 endpoint đọc-
 *     only, chỉ trả dữ liệu PUBLIC (đúng như landing đã hiển thị) theo partnerId.
 *   → Trung tâm mới tạo → AI hỏi được ngay, không cần cấp token tay: AI chỉ cần
 *     partnerId (widget FE gửi kèm mỗi câu hỏi) rồi gọi endpoint này.
 *
 * WHY slim (bỏ ảnh/URL/id lồng)?
 *   → Đây là context nạp vào LLM. Ảnh/URL vô nghĩa với text model + tốn token.
 *     Chỉ giữ trường ngữ nghĩa (tên, mô tả, cấp độ, câu hỏi/đáp).
 */
public record AiContextResponse(
        Integer partnerId,
        String name,
        String introduction,
        String phone,
        String email,
        String address,
        /** Ngôn ngữ đã dùng để localize nội dung (vi/en/…). */
        String lang,
        List<Program> programs,
        List<Teacher> teachers,
        List<Faq> faqs,
        /** Học phí / gói MoovPass đang áp dụng (active). */
        List<Pricing> pricing,
        /** Đánh giá của phụ huynh — tên đã mask (chống lộ PII qua bot public). */
        Reviews reviews
) {
    public record Program(String name, String description, List<Course> courses) {}

    public record Course(String title, String level, Integer totalLessons, String introduction,
                         /** Các buổi học (lesson) trong course, kèm nội dung/hoạt động. */
                         List<Lesson> lessons) {}

    /** 1 buổi học. `activities` = nội dung/hoạt động (content, fallback description). */
    public record Lesson(String title, String activities) {}

    public record Teacher(String fullName, String degree, String areaOfExpertise, String yearsOfExperience) {}

    public record Faq(String question, String answer) {}

    /** 1 mức học phí. `unit` = đơn vị (vd "12 buổi", "30 ngày", "1 lượt"). */
    public record Pricing(String name, BigDecimal price, String currency, String unit) {}

    public record Reviews(double average, long count, List<Review> items) {}

    /** targetLabel = đối tượng được đánh giá (lớp/buổi/giáo viên). */
    public record Review(int rating, String comment, String author, String targetLabel) {}
}
