package com.moovpark.moovparkbackend.models.enums;

/**
 * Mức siết vai trò của MỘT khoá Academy.
 *
 * <p>WHY tách cờ này ra thay vì để {@code audienceRoles} tự nó trở thành phân
 * quyền? → {@code audienceRoles} đang mang đúng một nghĩa "khoá này viết cho ai"
 * và dữ liệu hiện có đã khai theo nghĩa đó. Biến nó thành hàng rào cứng sẽ khiến
 * mọi khoá đang khai vai trò lập tức biến mất khỏi tầm với của người ngoài danh
 * sách — một thay đổi ngữ nghĩa im lặng trên dữ liệu production. Cột riêng cho
 * phép người biên soạn nói rõ ý định trên từng khoá, và khoá cũ giữ nguyên hành
 * vi vì mặc định là {@link #OPEN}.</p>
 */
public enum AcademyAccessMode {

    /**
     * Ai đăng nhập Academy cũng học được (vẫn chịu 2 rào có sẵn: khoá phải
     * publish, và khoá nội bộ tenant chỉ đúng tenant đó thấy). {@code audienceRoles}
     * lúc này chỉ là gợi ý hiển thị — dùng cho khoá kiến thức chung: onboarding,
     * an toàn, văn hoá công ty.
     */
    OPEN,

    /**
     * Chỉ người học có ÍT NHẤT một vai trò nằm trong {@code audienceRoles} mới
     * đọc được, ghi được tiến độ, làm được quiz và nhận được chứng chỉ. Dùng cho
     * tài liệu nghiệp vụ riêng của một vai trò (phễu sale, quy trình kế toán).
     */
    ROLE_LOCKED
}
