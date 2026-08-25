package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AcademyCertificateResponse;
import com.moovpark.moovparkbackend.models.AcademyEnrollment;

import java.util.List;

/**
 * Chứng chỉ hoàn thành khoá Academy — "MoovPark Certified".
 *
 * <p>WHY cấp tự động khi khoá đạt 100% thay vì có nút "Nhận chứng chỉ"?
 * Người học đã hoàn thành đủ điều kiện; bắt bấm thêm một nút chỉ tạo ra nhóm
 * người đủ điều kiện mà không có chứng chỉ, rồi sinh ticket hỏi vì sao.</p>
 */
public interface AcademyCertificateService {

    /**
     * Cấp chứng chỉ nếu chưa có. Gọi tại thời điểm enrollment chuyển COMPLETED.
     *
     * <p>Idempotent: unique theo {@code enrollmentId}, học lại không đẻ bản mới.</p>
     */
    void issueIfCompleted(AcademyEnrollment enrollment);

    /**
     * Thu hồi chứng chỉ nếu khoá không còn ở trạng thái COMPLETED.
     *
     * <p>Gọi tại thời điểm enrollment rớt khỏi COMPLETED (bỏ tick một bài đã học).
     * Không có thao tác này thì PDF chứng chỉ vẫn tải được dù điều kiện cấp không
     * còn đúng — "MoovPark Certified" mất giá trị làm bằng chứng.</p>
     */
    void revokeIfIncomplete(AcademyEnrollment enrollment);

    List<AcademyCertificateResponse> listMine(Integer userId, String lang);

    /** PDF chứng chỉ. Kiểm tra quyền sở hữu — không ai tải chứng chỉ của người khác. */
    byte[] renderPdf(Integer certificateId, Integer userId, String lang);
}
