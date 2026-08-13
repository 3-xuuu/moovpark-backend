package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Quiz trả về client.
 *
 * <p><b>Bảo mật:</b> {@link Option#correct} chỉ được điền ở ngữ cảnh SOẠN THẢO
 * (SYSTEM_ADMIN). Ở ngữ cảnh làm bài, service PHẢI trả null — nếu không, đáp án
 * nằm sẵn trong response và mọi thứ chấm điểm phía sau trở thành trang trí.</p>
 *
 * @param attemptsUsed số lượt đã làm; so với {@code maxAttempts} để FE khoá nút nộp.
 * @param courseId     khác null ⇔ đây là bài thi CUỐI KHOÁ (không thuộc bài học nào).
 * @param passed       true = học viên ĐÃ đạt bài này ở một lượt trước. Thiếu cờ này
 *                     thì mỗi lần tải lại trang, bài đã đạt lại hiện như chưa làm —
 *                     {@code attemptsUsed} chỉ nói ĐÃ LÀM, không nói ĐÃ ĐẠT.
 * @param bestScore    điểm cao nhất từng đạt (null khi chưa làm lượt nào).
 *                     Chỉ có nghĩa ở ngữ cảnh làm bài; ngữ cảnh soạn thảo luôn null.
 */
public record AcademyQuizResponse(
        Integer id,
        Integer lessonId,
        Integer courseId,
        Integer passScore,
        Integer maxAttempts,
        Integer attemptsUsed,
        Boolean passed,
        Integer bestScore,
        List<Question> questions
) {

    public record Question(
            Integer id,
            String question,
            /** Chỉ có ở ngữ cảnh soạn thảo hoặc màn xem lại kết quả. */
            String explanation,
            /** true = câu nhiều lựa chọn → FE render checkbox thay vì radio. */
            Boolean multiSelect,
            List<Option> options
    ) {
    }

    public record Option(String key, String text, Boolean correct) {
    }
}
