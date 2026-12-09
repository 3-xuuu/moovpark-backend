package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AcademyHelpResponse;
import com.moovpark.moovparkbackend.models.AcademyCourse;
import com.moovpark.moovparkbackend.models.AcademyLesson;
import com.moovpark.moovparkbackend.models.AcademyModule;
import com.moovpark.moovparkbackend.repositories.AcademyCourseRepository;
import com.moovpark.moovparkbackend.repositories.AcademyLessonRepository;
import com.moovpark.moovparkbackend.repositories.AcademyModuleRepository;
import com.moovpark.moovparkbackend.services.AcademyAudienceResolver;
import com.moovpark.moovparkbackend.services.AcademyHelpService;
import com.moovpark.moovparkbackend.services.AcademyLessonAccessResolver;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Khớp path dashboard với bài học bằng so khớp TIỀN TỐ trên
 * {@code AcademyLesson.practicePath}.
 *
 * <p>WHY tiền tố thay vì khớp tuyệt đối? Bài dạy "/admin/classes" vẫn liên quan
 * khi người dùng đang ở "/admin/classes/42/edit" — một bài hướng dẫn cả nhóm màn
 * hình con, không phải từng URL chi tiết. Sắp theo độ dài tiền tố giảm dần để bài
 * dạy đúng màn hình con (path dài, cụ thể hơn) đứng trước bài chỉ dạy tổng quan.</p>
 */
@Service
@RequiredArgsConstructor
public class AcademyHelpServiceImpl implements AcademyHelpService {

    private static final int MAX_RESULTS = 5;

    private final AcademyLessonRepository lessonRepository;
    private final AcademyModuleRepository moduleRepository;
    private final AcademyCourseRepository courseRepository;
    private final AcademyAudienceResolver audienceResolver;
    private final AcademyLessonAccessResolver lessonAccessResolver;

    @Override
    @Transactional(readOnly = true)
    public List<AcademyHelpResponse> findRelevant(String path, String lang, Integer userId) {
        String normalizedPath = normalize(path);
        if (normalizedPath.isBlank()) return List.of();

        List<AcademyLesson> candidates = lessonRepository.findAllWithPracticePath().stream()
                .filter(l -> matchesPath(normalizedPath, l.getPracticePath()))
                .sorted(Comparator.comparingInt((AcademyLesson l) -> normalize(l.getPracticePath()).length())
                        .reversed())
                .toList();
        if (candidates.isEmpty()) return List.of();

        AcademyAudienceResolver.LearnerAudience audience = audienceResolver.resolve(userId);

        List<Integer> moduleIds = candidates.stream().map(AcademyLesson::getModuleId).distinct().toList();
        Map<Integer, AcademyModule> modulesById = moduleRepository.findAllById(moduleIds).stream()
                .collect(Collectors.toMap(AcademyModule::getId, m -> m));

        List<Integer> courseIds = modulesById.values().stream()
                .map(AcademyModule::getCourseId).distinct().toList();
        // WHY lọc is_published + partner_id IS NULL Ở ĐÂY (không đẩy xuống query bài):
        //   Query gốc quét lesson trước courseId chưa biết; tách 2 bước tránh join
        //   3 bảng chỉ để lọc, và bộ dữ liệu (bài có practicePath) luôn nhỏ.
        // WHY lọc thêm canAccess ở đây: xem javadoc findRelevant — gợi ý bài mà
        //   người dùng không có quyền mở sẽ dẫn thẳng tới trang 404.
        Map<Integer, AcademyCourse> coursesById = courseRepository.findAllById(courseIds).stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsPublished()) && c.getPartnerId() == null)
                .filter(c -> audienceResolver.canAccess(c, audience))
                .collect(Collectors.toMap(AcademyCourse::getId, c -> c));

        return candidates.stream()
                .map(l -> {
                    AcademyModule module = modulesById.get(l.getModuleId());
                    AcademyCourse course = module == null ? null : coursesById.get(module.getCourseId());
                    if (course == null) return null;
                    // Rào cấp BÀI (policy theo loại cây / gói / capability) độc lập với
                    // rào cấp KHOÁ — khoá mở không có nghĩa là mọi bài trong đó đều mở.
                    if (!lessonAccessResolver.canAccess(l, audience)) return null;
                    return new AcademyHelpResponse(
                            course.getSlug(),
                            LocalizationHelper.pick(course.getTitleI18n(), course.getTitle(), lang, course.getSourceLang()),
                            l.getSlug(),
                            LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), lang, course.getSourceLang()),
                            l.getLessonType(),
                            l.getDurationSec());
                })
                .filter(java.util.Objects::nonNull)
                .distinct()
                .limit(MAX_RESULTS)
                .toList();
    }

    /**
     * Khớp theo ĐOẠN đường dẫn, không phải tiền tố chuỗi thô.
     *
     * <p>Ba lỗi cũ cần chặn:</p>
     * <ul>
     *   <li>{@code /admin} khớp mọi màn con → dashboard hiện trên mọi trang.</li>
     *   <li>{@code /admin/classes} khớp {@code /admin/classes-archive} — khác màn.</li>
     *   <li>{@code /admin/transactions?tab=shift} không khớp pathname không query.</li>
     * </ul>
     *
     * <p>Vì vậy bài có practicePath đúng {@code /admin} chỉ dành cho dashboard;
     * các bài khác khớp chính nó hoặc màn con của nó.</p>
     */
    static boolean matchesPath(String normalizedPath, String practicePath) {
        String current = normalize(normalizedPath);
        String p = normalize(practicePath);
        if (p.isBlank()) return false;
        if (p.equals("/admin")) return current.equals("/admin");
        return current.equals(p) || current.startsWith(p + "/");
    }

    /** Bỏ query/hash và dấu "/" cuối để cùng một màn hình chỉ có một dạng path. */
    static String normalize(String path) {
        if (path == null) return "";
        String p = path.trim();
        int cut = p.indexOf('?');
        if (cut >= 0) p = p.substring(0, cut);
        cut = p.indexOf('#');
        if (cut >= 0) p = p.substring(0, cut);
        if (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p;
    }
}
