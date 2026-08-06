package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại đối tượng gắn attachment (polymorphic).
 */
public enum AttachableType {
    ASSIGNMENT,
    SUBMISSION,
    LESSON,
    ESTIMATE,
    TRAINING_MATERIAL,
    /**
     * File đính kèm 1 bài học Academy (PDF/ảnh hướng dẫn), {@code attachableId} =
     * id bài học.
     *
     * <p>WHY không dùng lại TRAINING_MATERIAL: migration V20260806_02 quét đúng
     * type đó để dựng khoá học từ tài liệu cũ. Dùng chung sẽ khiến file mới bị
     * migrate lại thành khoá trùng mỗi lần chạy trên môi trường mới.</p>
     */
    ACADEMY_LESSON
}
