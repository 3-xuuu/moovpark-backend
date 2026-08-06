package com.moovpark.moovparkbackend.dto.request;

import java.util.List;
import java.util.Map;

/**
 * Bài làm người học nộp lên.
 *
 * @param answers map {@code questionId → danh sách key đã chọn}. Câu 1 đáp án thì
 *                danh sách có 1 phần tử — một hình dạng dữ liệu duy nhất cho cả
 *                câu đơn lẫn câu nhiều lựa chọn.
 */
public record AcademyQuizAttemptRequest(Map<Integer, List<String>> answers) {
}
