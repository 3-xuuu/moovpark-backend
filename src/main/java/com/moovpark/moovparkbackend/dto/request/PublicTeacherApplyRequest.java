package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * Public Teacher Application Request — "Moov Network (Talent Hub)" web page.
 *
 * Form fields (Section 5 - Biểu mẫu đăng ký hồ sơ chuyên gia):
 *   - fullName, email, phone (SĐT/Zalo)
 *   - desiredPositions: vị trí chuyên môn (chọn nhiều) — director / admissions / teacher / assistant
 *   - strongSubject: môn học / kỹ năng thế mạnh (nếu là giáo viên/trợ giảng)
 *   - workType: hình thức làm việc mong muốn — fulltime / parttime / project
 *   - experienceSummary: tóm tắt kinh nghiệm làm việc
 *   - (cvFile: PDF gửi kèm dưới dạng multipart part riêng, không nằm trong record này)
 */
public record PublicTeacherApplyRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotBlank String phone,
        List<String> desiredPositions,
        String strongSubject,
        String workType,
        String experienceSummary
) {}
