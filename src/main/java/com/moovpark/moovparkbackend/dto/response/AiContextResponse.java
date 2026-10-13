package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
        Reviews reviews,
        /** Câu hỏi gợi ý center tự thiết lập (đã localize) — AI show cho visitor bấm nhanh. */
        List<String> suggestedQuestions
) {
    /**
     * Thông tin liên hệ + giới thiệu trung tâm — slice độc lập cho AI.
     * `slug` = định danh trang public. `subdomain` = host đầy đủ {slug}.{base-domain}
     * (luôn có khi đã mở trang). `customDomain` = domain riêng đã verify (ACTIVE),
     * null nếu chưa gắn / chưa xác thực → AI chỉ dẫn link khi thật sự phục vụ.
     */
    public record Profile(Integer partnerId, String name, String introduction,
                          String phone, String email, String address, String lang,
                          String slug, String subdomain, String customDomain,
                          /** Root của cây (zone → root). ai-service khoá KB/settings/quota theo root. */
                          Integer rootTenantId,
                          /** IANA timezone theo country partner — "hôm nay" cho AI. */
                          String timezone,
                          /**
                           * Center có được dùng AI không — suy ra từ {@code aiMonthlyCredits > 0},
                           * không phải cờ riêng. 0 credit = tắt AI với tenant này.
                           */
                          boolean aiEnabled,
                          /**
                           * DEPRECATED — thay bằng {@link #aiMonthlyCredits}. Giữ để ai-service bản
                           * đang chạy không vỡ khi BE deploy trước (contract chỉ được THÊM field,
                           * xem CLAUDE.md của ai-service). Luôn trả -1; ai-service mới bỏ qua nó.
                           * Sẽ xoá khi ai-service chuyển xong sang aiMonthlyCredits.
                           */
                          int aiMonthlyTurns,
                          /**
                           * Trần credit/tháng cho ví ROOT (AI_ADDON_PRICING_PLAN §4.1).
                           * -1 = không giới hạn · 0 = tắt AI · >0 = trần cụ thể.
                           *
                           * Đây là số ĐƯỢC CẤP. Số ĐÃ TIÊU do ai-service tự đếm trong
                           * {@code ai_credit_events} — BE không giữ sổ tiêu.
                           */
                          int aiMonthlyCredits,
                          /**
                           * Mốc cộng usage cho bucket hiện tại (ISO date). Trial dùng ngày bắt đầu
                           * trial để 200 credit là one-time; gói trả phí dùng ngày đầu tháng.
                           */
                          String aiCreditPeriodStart) {}

    public record Program(Integer id, String name, String description, List<Course> courses) {}

    public record Course(Integer courseId, String title, String level, Integer totalLessons, String introduction,
                         /** Các buổi học (lesson) trong course, kèm nội dung/hoạt động. */
                         List<Lesson> lessons,
                         /** AI Insights metadata (A1) — null khi trung tâm chưa nhập; AI không được tự đoán. */
                         Integer minAge, Integer maxAge, Integer levelOrder, List<Integer> nextCourseIds) {}

    /** 1 buổi học. `activities` = nội dung/hoạt động (content, fallback description). */
    public record Lesson(Integer lessonId, String title, String activities) {}

    public record Teacher(String fullName, String degree, String areaOfExpertise, String yearsOfExperience) {}

    public record Faq(String question, String answer) {}

    /**
     * 1 gói MoovPass (Entry/Day/Session pass — catalog `center_key_configs`). ĐÂY KHÔNG PHẢI
     * học phí lớp (xem {@link TuitionPlanItem}). `unit` giữ chuỗi tiếng Việt cũ cho consumer
     * cũ; `unitType`/`unitCount` là dạng cấu trúc để ai-service tự format theo ngôn ngữ
     * (trước đây "12 buổi" đi thẳng vào prompt EN).
     */
    public record Pricing(String name, BigDecimal price, String currency, String unit,
                          String unitType, Integer unitCount) {}

    /**
     * 1 gói học phí đang áp dụng (`tuition_plans`, docs/TUITION_PLAN.md). `amount` = giá trọn
     * gói khi ONE_TIME, hoặc pricePerSession × sessions khi PER_SESSION và plan tự khai số buổi;
     * null khi số buổi ăn theo lớp (xem {@link ClassTuition} cho giá đã resolve theo lớp).
     */
    public record TuitionPlanItem(String name, String chargeType, Integer sessions,
                                  BigDecimal amount, BigDecimal pricePerSession, String currency,
                                  /** Được báo cho khách CHƯA đăng nhập (chatbot website) — xem ClassTuition. */
                                  boolean publicListed) {}

    /** Gói học phí đã gắn vào 1 lớp — `amount` đã tính override + số buổi thật của lớp. */
    public record ClassTuition(String planName, String chargeType, Integer sessions,
                               BigDecimal amount, String currency,
                               /**
                                * Chốt 2026-10-01 (§11.22): chatbot trên WEBSITE chỉ báo giá trung tâm đã
                                * công khai ("Hiện trên website", V17); phụ huynh đã đăng nhập (app) thấy đủ.
                                * Cây COMPLEX không có công tắc này → luôn true.
                                */
                               boolean publicListed) {}

    /**
     * `average`/`count` CHỈ tính từ review thật (customer submit). Testimonial
     * (partner tự curate, thường 5★) tách riêng để không thổi phồng điểm.
     */
    public record Reviews(double average, long count,
                          List<Review> items, List<Testimonial> testimonials) {}

    /** targetLabel = đối tượng được đánh giá (lớp/buổi/giáo viên). */
    public record Review(int rating, String comment, String author, String targetLabel) {}

    /**
     * Testimonial marketing (đã localize). `pending` = true khi CHƯA admin duyệt
     * (isActive=false) → nội dung khách gửi chưa moderate, consumer nên thận trọng.
     */
    public record Testimonial(String customerName, String customerRole,
                              int rating, String content, String program, boolean pending) {}

    /**
     * 1 sự kiện public (workshop/summer camp…). Chỉ event đang hiển thị (isVisible).
     * `full` = đã hết chỗ → AI biết không mời khách đăng ký nữa.
     */
    public record Event(String title, String description, String tag,
                        LocalDateTime startDate, LocalDateTime endDate,
                        String location, BigDecimal price, boolean full) {}

    /**
     * 1 lớp đang mở nhận HS (đã lọc lớp đóng). `enrolledCount` = sĩ số hiện tại;
     * `open` = còn chỗ (capacity null → coi như còn). AI CHỈ được nói "còn N chỗ" từ số này.
     */
    public record ClassInfo(String className, String teacherName,
                            Integer capacity, Integer numberOfSessions, boolean open,
                            Integer enrolledCount,
                            /** Gói học phí gắn vào lớp (rỗng = center chưa cấu hình → AI không được đoán giá). */
                            List<ClassTuition> tuition) {}

    /** 1 buổi trong lịch học (không kèm PII học sinh). */
    public record ScheduleItem(LocalDate date, LocalTime startTime, LocalTime endTime,
                               String className, String courseTitle,
                               String teacherName, String status) {}

    /**
     * 1 buổi còn nhận học thử (V58). {@code seatsLeft} null = lớp không giới hạn sĩ số. Không kèm tên học viên hay giáo viên;
     * {@code scheduleId} là khoá để đặt qua tool {@code book_trial}.
     */
    public record TrialSlotItem(Integer scheduleId, String className, String courseTitle, String branchName,
                                LocalDate date, LocalTime startTime, LocalTime endTime, Integer seatsLeft) {}
}
