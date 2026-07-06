package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.AiSuggestedQuestion;

import java.util.List;

/**
 * AiSuggestedQuestionService — quản lý câu hỏi gợi ý (tối đa 5) mỗi partner cho Moov AI.
 */
public interface AiSuggestedQuestionService {

    /** Trần số câu hỏi gợi ý / partner. */
    int MAX_QUESTIONS = 5;

    /** [PUBLIC] Câu hỏi gợi ý đang bật, đã localize theo lang. */
    List<AiSuggestedQuestion> getPublic(Integer partnerId, String lang);

    /** [ADMIN] Tất cả câu hỏi gợi ý của partner (raw). */
    List<AiSuggestedQuestion> getAdmin(Integer partnerId);

    /** [ADMIN] Tạo mới — chặn khi đã đủ {@link #MAX_QUESTIONS}. */
    AiSuggestedQuestion create(AiSuggestedQuestion question);

    /** [ADMIN] Cập nhật. */
    AiSuggestedQuestion update(Integer id, AiSuggestedQuestion question);

    /** [ADMIN] Xóa. */
    void delete(Integer id);
}
