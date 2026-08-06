package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;

import java.util.List;

/**
 * Mặt public của academy.moovpark.com — không cần đăng nhập.
 *
 * <p>WHY tách khỏi {@link AcademyLearnerService} thay vì thêm tham số
 * {@code userId} nullable vào các hàm hiện có? Hai đường có luật hiển thị khác
 * hẳn nhau: public không bao giờ trả {@code completed}/tiến độ, và CHẶN nội dung
 * bài không phải xem thử ngay ở tầng service — không phải thứ nên là một nhánh
 * if bên trong luồng có auth.</p>
 */
public interface AcademyPublicService {

    /** Catalog khoá GLOBAL đã publish, lọc theo vai trò nếu có. */
    List<AcademyCourseResponse> listCatalog(String role, String level, String lang);

    /** Landing khoá: mô tả + mục lục (không có nội dung bài, không có trạng thái hoàn thành). */
    AcademyCourseResponse getCourseLanding(String slug, String lang);

    /**
     * Nội dung bài — CHỈ khi {@code isFreePreview = true}.
     *
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException nếu bài
     *         không phải bản xem thử — server-side gate, không dựa vào FE ẩn nút.
     */
    AcademyLessonResponse getFreePreviewLesson(String courseSlug, String lessonSlug, String lang);
}
