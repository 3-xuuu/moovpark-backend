package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.OnboardingStatusResponse;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyEnrollment;
import com.moovpark.moovparkbackend.models.enums.AcademyEnrollmentStatus;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyEnrollmentRepository;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver;
import com.moovpark.moovparkbackend.services.OnboardingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cổng đào tạo vận hành — nguồn dữ liệu là khoá học Academy bắt buộc.
 *
 * <p>WHY đổi nguồn khỏi {@code training_material_reads}?
 * → Mô hình cũ đo sai thứ cần đo: "đã tick vào file" không phải "đã học". Người
 * dùng mở trang, tick hết checkbox trong 5 giây và cổng mở ra. Mô hình mới đòi
 * hoàn thành từng bài trong khoá — vẫn có thể bấm nhanh, nhưng ít nhất phải đi
 * qua đúng nội dung, và sang Phase 4 sẽ có quiz chặn ở cuối chương.</p>
 *
 * <p>WHY vẫn tính theo USER chứ không theo PARTNER?
 * → Enrollment gắn với người học. Một trung tâm có thể có nhiều người cùng vào
 * dashboard; đào tạo là của từng người, không phải "trung tâm đã đào tạo hộ".</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OnboardingServiceImpl implements OnboardingService {

    private final AcademyCourseRepository courseRepository;
    private final AcademyEnrollmentRepository enrollmentRepository;
    private final AcademyAudienceResolver audienceResolver;

    @Override
    @Transactional(readOnly = true)
    public OnboardingStatusResponse getStatus(Integer userId) {
        // Chỉ đòi những khoá người này THỰC SỰ vào được. Khoá bắt buộc nhưng giới
        // hạn vai trò khác sẽ không bao giờ hoàn thành nổi — cổng sẽ chặn vĩnh viễn
        // đúng người đã làm đủ phần của mình, và không có đường tự thoát.
        var audience = audienceResolver.resolve(userId);
        List<AcademyCourse> required = courseRepository
                .findByIsMandatoryTrueAndIsPublishedTrueAndPartnerIdIsNull()
                .stream()
                .filter(c -> audienceResolver.canAccess(c, audience))
                .toList();

        // WHY completed=true khi không có khoá bắt buộc nào: giữ nguyên hành vi
        // fail-open của cổng cũ. Chưa cấu hình khoá nào thì không được chặn ai.
        if (required.isEmpty()) {
            return new OnboardingStatusResponse(true, 0, 0, List.of());
        }

        Map<Integer, AcademyEnrollment> byCourse = enrollmentRepository
                .findByUserIdOrderByUpdatedAtDesc(userId)
                .stream()
                .collect(Collectors.toMap(AcademyEnrollment::getCourseId, Function.identity(), (a, b) -> a));

        List<String> pending = required.stream()
                .filter(c -> {
                    AcademyEnrollment e = byCourse.get(c.getId());
                    return e == null || e.getStatus() != AcademyEnrollmentStatus.COMPLETED;
                })
                .map(AcademyCourse::getSlug)
                .toList();

        int done = required.size() - pending.size();
        return new OnboardingStatusResponse(pending.isEmpty(), required.size(), done, pending);
    }
}
