package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.EducationReq;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.ExperienceReq;
import com.moovpark.moovparkbackend.models.enums.JobLevel;
import com.moovpark.moovparkbackend.models.enums.WorkMode;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class JobPostResponses {

    /** Admin listing (/api/partner/job-posts) — center xem tin của mình, mọi status. */
    public record JobPostSummary(
            Integer id,
            String title,
            String slug,
            /** job_categories.id — taxonomy 5 khối. */
            Integer jobCategoryId,
            EmploymentType employmentType,
            JobPostStatus status,
            /** "Hot / Việc làm gấp". */
            boolean urgent,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            long applicationCount,
            /** Hồ sơ còn ở stage NEW (chưa ai xử lý) — badge "N mới" ở trang danh sách tin. */
            long newApplicationCount,
            Integer viewCount,
            LocalDateTime publishedAt,
            LocalDateTime createdAt,
            SalaryUnit salaryUnit,
            /** Lý do admin từ chối (status REJECTED), null nếu không có. */
            String rejectionReason,
            /** Hạn đẩy tin (V176); null hoặc đã qua = không đẩy. Dashboard hiện "đang đẩy đến". */
            LocalDateTime featuredUntil
    ) {}

    public record JobPostDetail(
            Integer id,
            /** job_categories.id — taxonomy 5 khối. */
            Integer jobCategoryId,
            String title,
            String slug,
            EmploymentType employmentType,
            JobPostStatus status,
            boolean urgent,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            Integer headcount,
            String workAddress,
            Integer minYearsExp,
            String workingHours,
            LocalDate startsOn,
            String contactName,
            String contactPhone,
            LocalDate expiresOn,
            String description,
            List<String> requirements,
            List<String> benefits,
            long applicationCount,
            Integer viewCount,
            LocalDateTime publishedAt,
            LocalDateTime createdAt,
            SalaryUnit salaryUnit,
            List<String> subjects,
            List<String> gradeLevels,
            Double latitude,
            Double longitude,
            boolean online,
            List<String> scheduleSlots,
            /** Lớp tin tuyển cho; null = tin chung. */
            Integer classId,
            String className,
            /** Cờ của bộ lọc rủi ro lúc gửi/đăng gần nhất; rỗng = sạch hoặc chưa quét. */
            List<com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag> riskFlags,
            String rejectionReason,
            LocalDateTime reviewedAt,
            /** Hạn đẩy tin; null hoặc đã qua = không đẩy. */
            LocalDateTime featuredUntil,
            // ── Bộ lọc kiểu JobsGo (Phase 4) ──
            JobLevel jobLevel,
            ExperienceReq experienceReq,
            EducationReq educationReq,
            List<String> certificateCodes,
            WorkMode workMode,
            boolean salaryNegotiable,
            String provinceCode,
            String wardCode,
            List<String> fieldCodes
    ) {}

    /** Tin mới khớp một tìm kiếm đã lưu: tổng số và tên các tin mới nhất (cắt theo maxTitles). */
    public record NewJobMatches(long total, List<String> titles) {}

    /** Trang chủ Talent: khối "Việc làm nổi bật" (tin đang đẩy, xoay theo khung 10 phút) và "Việc làm mới" (tin không trả phí). */
    public record HomeJobs(List<PublicJobSummary> featured, List<PublicJobSummary> latest) {}

    /** Public listing (talent.moovpark.com/jobs) — chỉ PUBLISHED, không lộ số liệu nội bộ. */
    public record PublicJobSummary(
            String slug,
            String title,
            String centerName,
            /** partners.avatar_url — null thì FE vẽ chữ cái đầu tên trung tâm như cũ. */
            String centerLogoUrl,
            /** job_categories.id — taxonomy 5 khối. */
            Integer jobCategoryId,
            EmploymentType employmentType,
            /** "Hot / Việc làm gấp" — trung tâm tự đánh dấu. */
            boolean urgent,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            LocalDateTime publishedAt,
            /** Server tính sẵn — FE dùng để làm mờ + gắn nhãn, KHÔNG tự so ngày (lệch múi giờ). */
            boolean expired,
            SalaryUnit salaryUnit,
            List<String> subjects,
            List<String> gradeLevels,
            /** Toạ độ nơi dạy (địa chỉ công khai của trung tâm/lớp) — ghim trên bản đồ. */
            Double latitude,
            Double longitude,
            boolean online,
            /** Khoảng cách tới điểm người tìm việc chọn, km; null khi không lọc theo vị trí. */
            Double distanceKm,
            /** Id tin: URL mới là /jobs/{slug}-{id}, tra theo id. */
            Integer id,
            /** partners.id — trang trung tâm /centers/{centerSlug}-{centerId}. */
            Integer centerId,
            /** Slug hiển thị của trung tâm (không phải khóa tra cứu; tra bằng centerId). */
            String centerSlug,
            boolean centerVerified,
            LocalDateTime createdAt,
            // ── Bộ lọc kiểu JobsGo (Phase 4) ──
            JobLevel jobLevel,
            ExperienceReq experienceReq,
            EducationReq educationReq,
            List<String> certificateCodes,
            WorkMode workMode,
            boolean salaryNegotiable,
            String provinceCode,
            String wardCode,
            List<String> fieldCodes,
            /** Tin đang được đẩy (featuredUntil còn hạn): web hiện nhãn HOT. */
            boolean featured,
            /** Khách đang dùng MoovOS, xem centerVerified. */
            boolean centerMoovOs,
            /** Lần "Làm mới tin" gần nhất kể từ khi đăng; null = chưa làm mới. publishedAt luôn là ngày đăng thật. */
            LocalDateTime refreshedAt
    ) {}

    public record PublicJobDetail(
            String slug,
            String title,
            String centerName,
            /** partners.avatar_url — null thì FE vẽ chữ cái đầu tên trung tâm như cũ. */
            String centerLogoUrl,
            /**
             * partners.introduction — bản gốc theo sourceLang của trung tâm. Endpoint public
             * chưa nhận tham số lang nên chưa chọn được bản dịch trong introductionI18n;
             * ứng viên xem bằng ngôn ngữ khác vẫn thấy bản gốc.
             */
            String centerIntroduction,
            /** Địa chỉ TRUNG TÂM (partners.address) — luôn có, để ứng viên biết đang ứng tuyển vào ai. */
            String centerAddress,
            // Không có SĐT trung tâm / SĐT liên hệ ở API công khai (TALENT_PLAN HOLE-1): ứng viên gọi thẳng là tuyển ngoài
            // hệ thống, né phí Talent. Ứng viên liên hệ qua nút Ứng tuyển.
            /** job_categories.id — taxonomy 5 khối. */
            Integer jobCategoryId,
            EmploymentType employmentType,
            boolean urgent,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            Integer headcount,
            /** Địa chỉ NƠI LÀM VIỆC thật sự — đã fallback về centerAddress nếu tin không đặt riêng. */
            String workAddress,
            Integer minYearsExp,
            String workingHours,
            LocalDate startsOn,
            String contactName,
            LocalDate expiresOn,
            /**
             * Số ngày còn lại tới hạn nộp — server tính để FE khỏi so ngày ở múi giờ máy
             * người dùng. null khi tin không đặt hạn; 0 nghĩa là hết hạn hôm nay.
             */
            Integer daysRemaining,
            /** Server tính sẵn — FE không tự so ngày (múi giờ lệch sẽ ra kết quả khác nhau giữa client và BE). */
            boolean expired,
            String description,
            List<String> requirements,
            List<String> benefits,
            LocalDateTime publishedAt,
            SalaryUnit salaryUnit,
            List<String> subjects,
            List<String> gradeLevels,
            Double latitude,
            Double longitude,
            boolean online,
            List<String> scheduleSlots,
            /** Huy hiệu "Đã xác minh": admin đã duyệt giấy phép (verifiedAt). Khách MoovOS dùng cờ centerMoovOs. */
            boolean centerVerified,
            Integer id,
            Integer centerId,
            String centerSlug,
            LocalDateTime createdAt,
            // ── Bộ lọc kiểu JobsGo (Phase 4) ──
            JobLevel jobLevel,
            ExperienceReq experienceReq,
            EducationReq educationReq,
            List<String> certificateCodes,
            WorkMode workMode,
            boolean salaryNegotiable,
            String provinceCode,
            String wardCode,
            List<String> fieldCodes,
            /** Khách đang dùng MoovOS, xem centerVerified. */
            boolean centerMoovOs,
            /** Lần "Làm mới tin" gần nhất kể từ khi đăng; null = chưa làm mới. publishedAt luôn là ngày đăng thật. */
            LocalDateTime refreshedAt,
            /** Tin đang được đẩy, như PublicJobSummary.featured: web hiện nhãn HOT cạnh tiêu đề. */
            boolean featured
    ) {}

    /** "Nhà tuyển dụng nổi bật" — trang chủ talent.moovpark.com. */
    public record FeaturedEmployer(
            String name,
            /** partners.avatar_url — null thì FE vẽ chữ cái đầu tên trung tâm. */
            String logoUrl,
            long activeJobCount,
            /** Như PublicJobDetail.centerVerified. */
            boolean verified,
            boolean moovOs
    ) {}
}
