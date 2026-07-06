package com.moovpark.moovparkbackend.dto.response;

/**
 * AiContextSlice — wrapper chung cho từng "lát" dữ liệu AI context.
 *
 * WHY tách endpoint theo slice (programs/teachers/faqs/…) thay vì 1 gói gộp?
 *   → Moov AI thường chỉ cần 1 nhóm dữ liệu cho 1 câu hỏi (vd hỏi học phí → chỉ
 *     cần pricing). Nạp cả gói vào LLM = phí token vô ích. Slice cho phép AI gọi
 *     đúng phần cần → prompt gọn, rẻ hơn.
 *
 * WHY generic {@code <T>}?
 *   → Mọi slice chia sẻ đúng metadata (partnerId + lang đã localize). Generic
 *     tránh đẻ 6 record wrapper gần trùng nhau (DRY). Jackson serialize record
 *     generic bình thường.
 *
 * @param partnerId id trung tâm.
 * @param lang      ngôn ngữ đã dùng để localize (vi/en/…).
 * @param data      payload của slice (list hoặc object tuỳ endpoint).
 */
public record AiContextSlice<T>(Integer partnerId, String lang, T data) {
}
