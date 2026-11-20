package com.moovpark.moovparkbackend.services.talent;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.models.TalentSavedSearch;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.repositories.TalentSavedSearchRepository;
import com.moovpark.moovparkbackend.utils.TalentTutoringCodes;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tìm kiếm việc đã lưu của ứng viên (CRUD) và huỷ thông báo bằng token trong thư. Chủ sở hữu được tra theo hồ sơ đang đăng nhập;
 * dòng của người khác luôn là 404. Token huỷ là HMAC ổn định theo id tìm kiếm ({@link TalentAlertTokens}), không lưu trong DB.
 */
@Service
@RequiredArgsConstructor
public class TalentSavedSearchService {

    public static final int MAX_PER_PROFILE = 10;

    private final TalentSavedSearchRepository searches;
    private final TalentAlertTokens tokens;

    public record Request(
            @Size(max = 120) String name,
            @Size(max = 100) String keyword,
            @Pattern(regexp = "^([A-Za-z]{2})?$") String country,
            @Size(max = 120) String province,
            @Size(max = 30) String groupCode,
            EmploymentType employmentType,
            @Size(max = 60) String subject,
            @Size(max = 30) String gradeLevel,
            @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @Min(1) @Max(200) Integer radiusKm,
            Boolean online,
            // Component không đặt tên được "notify" (đụng Object.notify()), JSON vẫn là "notify".
            @JsonProperty("notify") Boolean notifyOn) {}

    /** Không có token và hash: chúng không bao giờ ra khỏi server. */
    public record View(Integer id, String name, String keyword, String country, String province, String groupCode,
                       EmploymentType employmentType, String subject, String gradeLevel, Double latitude, Double longitude,
                       Integer radiusKm, boolean online, @JsonProperty("notify") boolean notifyOn, LocalDateTime createdAt) {
        static View of(TalentSavedSearch s) {
            return new View(s.getId(), s.getName(), s.getKeyword(), s.getCountry(), s.getProvince(), s.getGroupCode(),
                    s.getEmploymentType(), s.getSubject(), s.getGradeLevel(), s.getLatitude(), s.getLongitude(),
                    s.getRadiusKm(), s.isOnline(), s.isNotify(), s.getCreatedAt());
        }
    }

    /** Gọi trong transaction đã khoá hồ sơ (findByEmailForUpdate) để hai lần tạo song song không vượt hạn mức. */
    @Transactional
    public View create(TalentProfile profile, Request request) {
        TalentSavedSearch search = TalentSavedSearch.builder()
                .talentProfileId(profile.getId())
                .name(blankToNull(request.name()))
                .keyword(blankToNull(request.keyword()))
                .country(blankToNull(request.country()) == null ? null : request.country().strip().toUpperCase())
                .province(blankToNull(request.province()))
                .groupCode(blankToNull(request.groupCode()))
                .employmentType(request.employmentType())
                .subject(blankToNull(request.subject()) == null ? null : TalentTutoringCodes.subjects(List.of(request.subject())))
                .gradeLevel(blankToNull(request.gradeLevel()) == null ? null : TalentTutoringCodes.gradeLevels(List.of(request.gradeLevel())))
                .online(Boolean.TRUE.equals(request.online()))
                .notify(request.notifyOn() == null || request.notifyOn())
                .build();
        TalentTutoringCodes.assertCoordinates(request.latitude(), request.longitude());
        if (request.latitude() != null) {
            search.setLatitude(request.latitude());
            search.setLongitude(request.longitude());
            search.setRadiusKm(request.radiusKm());
        }
        if (isEmpty(search)) {
            throw new BusinessException("TALENT_SAVED_SEARCH_EMPTY", "Choose at least one search filter before saving.");
        }
        if (searches.countByTalentProfileId(profile.getId()) >= MAX_PER_PROFILE) {
            throw new BusinessException("TALENT_SAVED_SEARCH_LIMIT",
                    "You can save up to " + MAX_PER_PROFILE + " searches. Delete one to add another.");
        }
        return View.of(searches.save(search));
    }

    @Transactional(readOnly = true)
    public List<View> list(TalentProfile profile) {
        return searches.findByTalentProfileIdOrderByCreatedAtDescIdDesc(profile.getId()).stream().map(View::of).toList();
    }

    @Transactional
    public View setNotify(TalentProfile profile, Integer id, boolean notify) {
        TalentSavedSearch search = owned(profile, id);
        search.setNotify(notify);
        return View.of(searches.save(search));
    }

    @Transactional
    public void delete(TalentProfile profile, Integer id) {
        searches.delete(owned(profile, id));
    }

    /**
     * Huỷ thông báo bằng token trong thư (HMAC ổn định, xem {@link TalentAlertTokens}). Idempotent; token lạ, giả hay sai hình dạng
     * không khác gì token đúng với người gọi (không lộ tìm kiếm nào tồn tại). Chữ ký so bằng {@code MessageDigest.isEqual}.
     */
    @Transactional
    public void unsubscribe(String token) {
        Integer id = tokens.verify(token);
        if (id == null) return;
        searches.findById(id).ifPresent(s -> {
            if (s.isNotify()) {
                s.setNotify(false);
                searches.save(s);
            }
        });
    }

    private TalentSavedSearch owned(TalentProfile profile, Integer id) {
        return searches.findByIdAndTalentProfileId(id, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found."));
    }

    private static boolean isEmpty(TalentSavedSearch s) {
        return s.getKeyword() == null && s.getCountry() == null && s.getProvince() == null && s.getGroupCode() == null
                && s.getEmploymentType() == null && s.getSubject() == null && s.getGradeLevel() == null
                && s.getLatitude() == null && !s.isOnline();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
