package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/** Bộ lọc màn "Tất cả ứng viên" (mọi tin tuyển của trung tâm và chi nhánh). Mọi trường tuỳ chọn. */
public class ApplicantSearchRequests {

    public enum ApplicantSort { NEWEST, OLDEST, MATCH, RATING, EXPERIENCE }

    public record ApplicantFilter(
            /** Chỉ một tin. */
            Integer jobPostId,
            /** Nhiều trạng thái; rỗng = mọi trạng thái. Số đếm theo trạng thái luôn bỏ qua trường này. */
            List<ApplicationStage> stages,
            /** Tên hoặc chức danh (chứa chuỗi), hoặc email chính xác. */
            String q,
            /** Mã TutorSubject / GradeLevel. */
            String subject,
            String gradeLevel,
            Integer minYearsExp,
            Boolean hasCv,
            Boolean hasVideo,
            Boolean unviewedOnly,
            Integer minRating,
            Boolean teachOnline,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate appliedFrom,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate appliedTo,
            /** Điểm khớp tối thiểu (0-100); hồ sơ không có điểm bị loại. */
            Integer minMatch,
            /** Khoảng cách tối đa từ nơi dạy tới khu vực gia sư, km; hồ sơ không có toạ độ bị loại. */
            Double maxDistanceKm,
            ApplicantSort sort
    ) {}

    /** Chuyển trạng thái hàng loạt trên nhiều tin. */
    public record BulkApplicantStageRequest(
            @jakarta.validation.constraints.NotEmpty List<Integer> applicationIds,
            @jakarta.validation.constraints.NotNull ApplicationStage stage
    ) {}
}
