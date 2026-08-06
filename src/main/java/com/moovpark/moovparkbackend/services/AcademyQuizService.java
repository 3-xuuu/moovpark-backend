package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademyQuizAttemptRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyQuizRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizAttemptResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizResponse;

/**
 * Quiz của Academy — soạn thảo (SYSTEM_ADMIN) và làm bài (người học).
 *
 * <p>WHY hai bên nằm chung một service? Chúng chia sẻ đúng một thứ dễ sai nhất:
 * quy tắc "đáp án đúng không bao giờ rời server tới người đang làm bài". Tách hai
 * service sẽ nhân đôi bộ lọc đó, và bản sao thứ hai là bản sẽ quên.</p>
 */
public interface AcademyQuizService {

    /** Soạn thảo: đọc quiz KÈM đáp án đúng. */
    AcademyQuizResponse getForAuthoring(Integer lessonId, String lang);

    /** Soạn thảo: ghi đè toàn bộ quiz của bài học trong 1 transaction. */
    AcademyQuizResponse upsert(Integer lessonId, AcademyQuizRequest request);

    void delete(Integer lessonId);

    /** Người học: đọc quiz ĐÃ LỌC bỏ cờ correct và phần giải thích. */
    AcademyQuizResponse getForLearner(Integer lessonId, Integer userId, String lang);

    /** Người học: nộp bài, chấm ở server; đạt thì tự tick hoàn thành bài học. */
    AcademyQuizAttemptResponse submit(Integer lessonId, Integer userId,
                                      AcademyQuizAttemptRequest request, String lang);
}
