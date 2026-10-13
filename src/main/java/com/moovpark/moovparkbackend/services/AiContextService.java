package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.dto.response.AiContextSlice;

import java.time.LocalDate;
import java.util.List;

/**
 * AiContextService — cung cấp gói kiến thức public theo partnerId cho Moov AI.
 *
 * <p>Ngoài gói gộp {@link #getContext} (deprecated), mỗi nhóm dữ liệu có 1 method
 * "slice" riêng để AI nạp đúng phần cần → tiết kiệm token LLM.</p>
 */
public interface AiContextService {

    /**
     * Lấy TOÀN BỘ context AI cho 1 partner (gộp mọi slice).
     *
     * @param partnerId id trung tâm (widget FE gửi kèm câu hỏi).
     * @param lang      ngôn ngữ mong muốn; null/blank → suy theo country partner.
     * @return gói dữ liệu public đã localize.
     * @deprecated ưu tiên các slice endpoint (programs/teachers/…) để giảm token.
     *             Giữ lại cho backward-compat với consumer cũ.
     */
    @Deprecated
    AiContextResponse getContext(Integer partnerId, String lang);

    /** Thông tin liên hệ + giới thiệu trung tâm. */
    AiContextSlice<AiContextResponse.Profile> getProfile(Integer partnerId, String lang);

    /** Chương trình học (kèm course + lesson đã localize). */
    AiContextSlice<List<AiContextResponse.Program>> getPrograms(Integer partnerId, String lang);

    /** Đội ngũ giáo viên. */
    AiContextSlice<List<AiContextResponse.Teacher>> getTeachers(Integer partnerId, String lang);

    /** Câu hỏi thường gặp (FAQ). */
    AiContextSlice<List<AiContextResponse.Faq>> getFaqs(Integer partnerId, String lang);

    /** Gói MoovPass (Entry/Day/Session pass) đang áp dụng — KHÔNG phải học phí lớp. */
    AiContextSlice<List<AiContextResponse.Pricing>> getPricing(Integer partnerId, String lang);
    /** Gói học phí đang áp dụng của center (`tuition_plans`). */
    AiContextSlice<List<AiContextResponse.TuitionPlanItem>> getTuitionPlans(Integer partnerId, String lang);

    /** Đánh giá phụ huynh (tên đã mask PII). */
    AiContextSlice<AiContextResponse.Reviews> getReviews(Integer partnerId, String lang);

    /** Sự kiện public đang hiển thị (workshop/camp…). */
    AiContextSlice<List<AiContextResponse.Event>> getEvents(Integer partnerId, String lang);

    /** Lớp đang mở nhận HS. */
    AiContextSlice<List<AiContextResponse.ClassInfo>> getClasses(Integer partnerId, String lang);

    /** Các buổi còn nhận học thử trong 30 ngày tới (lớp bật học thử, còn chỗ); chi nhánh chỉ thấy lớp của mình. */
    AiContextSlice<List<AiContextResponse.TrialSlotItem>> getTrialSlots(Integer partnerId, String lang);

    /**
     * Lịch học public (không PII) trong khoảng ngày.
     *
     * @param from null → mặc định hôm nay (theo TZ partner).
     * @param to   null → mặc định from + 30 ngày.
     */
    AiContextSlice<List<AiContextResponse.ScheduleItem>> getSchedule(
            Integer partnerId, String lang, LocalDate from, LocalDate to);

    /** Câu hỏi gợi ý center tự thiết lập (đã localize) — AI show cho visitor bấm nhanh. */
    AiContextSlice<List<String>> getSuggestedQuestions(Integer partnerId, String lang);
}
