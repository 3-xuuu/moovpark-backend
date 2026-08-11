package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;

import java.util.List;

/**
 * Khoá học trả về client.
 *
 * <p>{@code modules} null ở ngữ cảnh danh sách (catalog), có giá trị ở ngữ cảnh
 * chi tiết — tránh kéo cả cây bài học cho mỗi card trong lưới.</p>
 */
public record AcademyCourseResponse(
        Integer id,
        String slug,
        String title,
        String summary,
        String description,
        String coverImageUrl,
        /** CSV role, FE tự split để render chip. */
        String audienceRoles,
        /**
         * OPEN = chip vai trò chỉ là nhãn "khoá này viết cho ai"; ROLE_LOCKED =
         * chip là điều kiện vào học. FE dựa vào đây để đổi cách diễn đạt, không
         * để người học hiểu nhầm khoá mở thành khoá bị khoá.
         */
        AcademyAccessMode accessMode,
        AcademyCourseLevel level,
        String sourceLang,
        Integer partnerId,
        Boolean isPublished,
        Boolean isMandatory,
        Integer estimatedMin,
        Integer lessonCount,
        Integer certificateTemplateId,
        Integer sortOrder,
        /**
         * true = người học THẤY khoá này nhưng KHÔNG được vào học (sai vai trò với
         * khoá {@code ROLE_LOCKED}).
         *
         * <p>WHY hiện rồi khoá thay vì giấu hẳn? → Giấu khiến người học không biết
         * khoá tồn tại để mà xin quyền, và người quản lý không hiểu vì sao nhân
         * viên báo "không thấy khoá anh giao". Hiện kèm lý do là thông tin, không
         * phải rò rỉ — {@code modules} luôn null ở trạng thái này nên không một
         * dòng nội dung nào rời khỏi server.</p>
         *
         * <p>Chỉ có nghĩa ở mặt người học đã đăng nhập. Mặt public và mặt admin
         * luôn trả false.</p>
         */
        Boolean locked,
        List<AcademyModuleResponse> modules
) {
}
