package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại nội dung của 1 bài học Academy — quyết định FE render bằng player nào.
 *
 * <p>WHY enum ở Java nhưng cột DB là VARCHAR không CHECK constraint:
 * gotcha hệ thống — {@code ddl-auto=update} KHÔNG tự sửa CHECK cũ, nên mỗi lần
 * thêm giá trị mới lại phải nhớ viết migration DROP/ADD constraint. Ràng buộc
 * tập giá trị giữ ở tầng Java là đủ và không vỡ runtime khi tiến hoá.</p>
 */
public enum AcademyLessonType {
    /** Video nhúng (YouTube unlisted / Vimeo) — {@code videoUrl}. */
    VIDEO,
    /** Bài viết HTML — {@code contentHtml}. */
    ARTICLE,
    /** File PDF tải/xem trực tiếp — {@code attachmentId}. */
    PDF,
    /** Ảnh chụp màn hình hướng dẫn — {@code attachmentId}. */
    IMAGE,
    /** Nhúng iframe ngoài (Loom, Figma prototype...) — {@code videoUrl}. */
    EMBED,
    /** Bài kiểm tra — nội dung nằm ở bảng quiz (Phase 4). */
    QUIZ
}
