package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại hình việc làm. FULL_TIME/PART_TIME có từ đầu; SHIFT, HOME_TUTOR, INTERNSHIP, FREELANCE thêm ở Phase 4 (lọc loai-hinh).
 * Cột DB là varchar nên không cần migration cho hằng mới.
 */
public enum EmploymentType implements TalentFilterOption {
    FULL_TIME("toan-thoi-gian", "Toàn thời gian", "Full-time"),
    PART_TIME("ban-thoi-gian", "Bán thời gian", "Part-time"),
    SHIFT("theo-ca", "Theo ca / giờ", "Shift / hourly"),
    HOME_TUTOR("gia-su", "Gia sư tại nhà", "Home tutor"),
    INTERNSHIP("thuc-tap", "Thực tập", "Internship"),
    FREELANCE("freelance", "Freelance", "Freelance");

    private final String slug;
    private final String vi;
    private final String en;

    EmploymentType(String slug, String vi, String en) {
        this.slug = slug;
        this.vi = vi;
        this.en = en;
    }

    @Override
    public String slug() {
        return slug;
    }

    @Override
    public String label(String lang) {
        return "vi".equalsIgnoreCase(lang) ? vi : en;
    }
}
