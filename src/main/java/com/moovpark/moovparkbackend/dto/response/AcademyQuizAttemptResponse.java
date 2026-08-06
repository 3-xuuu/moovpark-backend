package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/**
 * Kết quả chấm bài — chấm hoàn toàn ở server.
 *
 * @param wrongQuestionIds id các câu sai, để FE tô đỏ đúng chỗ.
 * @param review           đáp án đúng + giải thích, CHỈ trả sau khi đã nộp. Trả
 *                         trước đó thì bài kiểm tra không còn ý nghĩa gì.
 */
public record AcademyQuizAttemptResponse(
        Integer score,
        Boolean passed,
        Integer passScore,
        Integer attemptsUsed,
        List<Integer> wrongQuestionIds,
        List<ReviewItem> review
) {

    public record ReviewItem(
            Integer questionId,
            List<String> correctKeys,
            String explanation
    ) {
    }
}
