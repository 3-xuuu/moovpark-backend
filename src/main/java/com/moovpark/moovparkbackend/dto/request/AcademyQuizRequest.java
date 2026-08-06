package com.moovpark.moovparkbackend.dto.request;

import java.util.List;

/**
 * Upsert toàn bộ quiz của 1 bài học trong MỘT request.
 *
 * <p>WHY gửi cả bộ câu hỏi thay vì CRUD từng câu?
 * → Người soạn sửa quiz theo cụm: thêm câu, đổi đáp án, xoá câu, đảo thứ tự —
 * thường trong cùng một lượt chỉnh. N request rời rạc sẽ để lại quiz nửa vời nếu
 * một request rớt giữa chừng. Một payload = một transaction = quiz luôn nhất quán.</p>
 */
public record AcademyQuizRequest(
        Integer passScore,
        Integer maxAttempts,
        List<Question> questions
) {

    public record Question(
            String question,
            String explanation,
            List<Option> options
    ) {
    }

    /**
     * @param key     nhãn ngắn ổn định ("A", "B"…) — bài làm lưu theo key này, nên
     *                đổi thứ tự câu trả lời không làm hỏng lượt làm đã ghi.
     * @param correct nhiều option correct ⇒ câu hỏi nhiều lựa chọn.
     */
    public record Option(String key, String text, Boolean correct) {
    }
}
