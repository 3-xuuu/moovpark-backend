package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại hình việc làm. FULL_TIME/PART_TIME có từ đầu; SHIFT, HOME_TUTOR, INTERNSHIP, FREELANCE thêm ở Phase 4 (lọc loai-hinh).
 * Cột DB là varchar nên không cần migration cho hằng mới.
 */
public enum EmploymentType implements TalentFilterOption {
    FULL_TIME("full-time", "Toàn thời gian", "Full-time"),
    PART_TIME("part-time", "Bán thời gian", "Part-time"),
    SHIFT("shift", "Theo ca / giờ", "Shift / hourly"),
    HOME_TUTOR("home-tutor", "Gia sư tại nhà", "Home tutor"),
    INTERNSHIP("internship", "Thực tập", "Internship"),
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
