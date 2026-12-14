package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.JobPost;
import com.moovpark.moovparkbackend.models.enums.WorkMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Kiểm đủ trường lọc khi tin được gửi duyệt / đăng (TALENT_PLAN Phase 4, bảng "bắt buộc / không bắt buộc" của E03).
 * Nháp lưu thiếu thoải mái — chỉ lúc gửi/đăng mới chặn, để tin lên bộ lọc kiểu JobsGo và Google for Jobs có đủ dữ liệu.
 *
 * Bắt buộc: ngành, cấp bậc, tỉnh/TP (trừ tin online), lương (hoặc tick "thỏa thuận"), kinh nghiệm, học vấn, mô tả ≥ {@value #MIN_DESCRIPTION}.
 * Cờ {@code app.talent.validate-publish} (mặc định bật) để các test cũ tạo tin tối giản bằng repository vẫn chạy.
 */
@Component
public class JobPostPublishValidator {

    public static final String ERROR_CODE = "TALENT_JOB_INCOMPLETE";
    public static final int MIN_DESCRIPTION = 50;

    private final boolean enabled;

    public JobPostPublishValidator(@Value("${app.talent.validate-publish:true}") boolean enabled) {
        this.enabled = enabled;
    }

    /** Danh sách trường còn thiếu (tên trường API); rỗng = đủ. Không phụ thuộc cờ bật/tắt. */
    public List<String> missing(JobPost jp) {
        List<String> missing = new ArrayList<>();
        if (jp.getFieldCodes() == null || jp.getFieldCodes().length == 0) missing.add("fieldCodes");
        if (jp.getJobLevel() == null) missing.add("jobLevel");
        boolean online = jp.getWorkMode() == WorkMode.ONLINE;
        if (!online && jp.getProvinceCode() == null && (jp.getProvince() == null || jp.getProvince().isBlank())) {
            missing.add("province");
        }
        boolean hasSalary = (jp.getSalaryMin() != null || jp.getSalaryMax() != null) && jp.getSalaryUnit() != null;
        if (!jp.isSalaryNegotiable() && !hasSalary) missing.add("salary");
        if (jp.getExperienceReq() == null) missing.add("experienceReq");
        if (jp.getEducationReq() == null) missing.add("educationReq");
        if (jp.getDescription() == null || jp.getDescription().trim().length() < MIN_DESCRIPTION) missing.add("description");
        return missing;
    }

    public void assertComplete(JobPost jp) {
        if (!enabled) return;
        List<String> missing = missing(jp);
        if (missing.isEmpty()) return;
        throw new BusinessException(ERROR_CODE,
                "Job post is missing required fields: " + String.join(", ", missing) + ".",
                Map.of("missing", missing));
    }
}
