package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AcademyHelpResponse;

import java.util.List;

/**
 * Widget "?" trong dashboard — trả bài học liên quan tới màn hình đang mở.
 *
 * <p>WHY khớp bằng tiền tố path ở SERVER thay vì FE giữ 1 bảng route→courseKey?
 * Hai nguồn dữ liệu cho cùng một sự thật ("bài X dạy màn Y") sẽ lệch nhau ngay
 * lần đầu ai đó sửa 1 bên mà quên bên kia. Route→bài đã có sẵn ở
 * {@code AcademyLesson.practicePath} (nhập khi soạn khoá) — service này chỉ đọc
 * ngược lại chính field đó.</p>
 */
public interface AcademyHelpService {

    /**
     * @param path   đường dẫn dashboard hiện tại, vd "/admin/classes/42/edit".
     *               Khớp mọi bài có {@code practicePath} là tiền tố của path này,
     *               ưu tiên tiền tố DÀI nhất (cụ thể nhất) trước.
     * @param userId người đang hỏi — CHỈ trả bài mà chính họ mở được.
     *               WHY bắt buộc: widget gợi ý mà không lọc quyền sẽ liệt kê khoá
     *               dành cho vai trò khác, người dùng bấm vào là ăn 404 từ
     *               {@code getLesson} (khoá ROLE_LOCKED trả 404 cố ý để không lộ
     *               danh mục). Gợi ý dẫn tới ngõ cụt còn tệ hơn không gợi ý.
     */
    List<AcademyHelpResponse> findRelevant(String path, String lang, Integer userId);
}
