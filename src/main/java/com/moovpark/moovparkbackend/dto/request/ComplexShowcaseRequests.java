package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Request DTOs cho Complex showcase module.
 *
 * WHY gộp signature program + event trong 1 file?
 * -> Cùng bounded context "showcase của Complex", cùng consumer (ComplexController).
 *    Tách file chỉ làm tăng noise mà không tăng rõ ràng.
 */
public class ComplexShowcaseRequests {

    // ─────────────── Signature Program ───────────────

    /**
     * partnerId KHÔNG nhận từ client — server tự resolve từ authenticated user
     * để tránh IDOR (user A gửi partnerId của B).
     */
    public record CreateSignatureProgramRequest(
            @NotBlank(message = "Program name is required")
            String name,
            String shortDesc,
            String icon,
            String image,
            String themeColor,       // "orange" | "blue" | "sky" | "pale"
            Integer displayOrder,
            Boolean isPublished,
            List<String> gallery
    ) {}

    public record UpdateSignatureProgramRequest(
            @NotBlank(message = "Program name is required")
            String name,
            String shortDesc,
            String icon,
            String image,
            String themeColor,
            Integer displayOrder,
            Boolean isPublished,
            List<String> gallery
    ) {}

    // ─────────────── Event ───────────────

    /**
     * startDate/endDate nullable → null = dịch vụ always-on (Birthday Party).
     * Không validate startDate < endDate ở đây — để service layer validate
     * vì có cả 2 kịch bản (null hoặc có giá trị).
     */
    public record CreateEventRequest(
            @NotBlank(message = "Event title is required")
            String title,
            String tag,
            String description,
            String coverImage,
            List<String> gallery,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String location,
            String ctaText,
            String ctaPhone,
            Boolean isPublished,
            Integer displayOrder
    ) {}

    public record UpdateEventRequest(
            @NotBlank(message = "Event title is required")
            String title,
            String tag,
            String description,
            String coverImage,
            List<String> gallery,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String location,
            String ctaText,
            String ctaPhone,
            Boolean isPublished,
            Integer displayOrder
    ) {}

    // ─────────────── Bulk reorder ───────────────

    /**
     * WHY endpoint reorder riêng?
     * -> FE drag-drop kéo thả để sắp xếp — cần atomic update nhiều record 1 lần.
     *    Nếu gọi PUT từng item, 10 item = 10 request → chậm + không atomic.
     */
    public record ReorderRequest(
            @NotNull List<Integer> orderedIds
    ) {}
}
