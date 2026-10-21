package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportRevisionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Mẫu đánh giá đã có phiếu dùng chưa (docs/HOC_BA_DIEN_TU_PLAN.md §1.2 L1).
 *
 * <p>WHY: sửa mẫu xoá hết mục rồi tạo lại nên id mục đổi, trong khi phiếu cũ lưu kết quả theo id mục cũ. Phiếu đã duyệt
 * in ra toàn ô trống, radar kỳ trước mất. Cho tới khi khung đánh giá có phiên bản bất biến (H2), mẫu đã có phiếu dùng
 * thì không sửa cấu trúc — tạo bản sao rồi sửa bản sao.</p>
 *
 * <p>Tính cả bản chụp trong {@code report_revisions}: một phiếu đã đổi sang mẫu khác vẫn còn bản đã phát hành tham chiếu
 * mẫu cũ, và chính bản đó phụ huynh đang xem.</p>
 */
@Component
@RequiredArgsConstructor
public class ReportTemplateUsageChecker {

    private final ReportRepository reportRepository;
    private final PeriodReportRepository periodReportRepository;
    private final ReportRevisionRepository revisionRepository;

    public boolean isUsed(Integer templateId) {
        return reportRepository.existsByReportTemplateId(templateId)
                || periodReportRepository.existsByTemplateId(templateId)
                || revisionRepository.existsByTemplateId(templateId);
    }
}
