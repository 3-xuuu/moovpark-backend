package com.moovpark.moovparkbackend.models.enums;

/**
 * Kiểu lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §3.1).
 *
 * <p>WHY phân biệt: hai kiểu có vòng đời khác hẳn nhau. Lớp theo khoá có ngày khai giảng / bế giảng nên biết lúc nào
 * "sắp kết thúc" để mở tái tục và hoàn thành; lớp liên tục không có ngày kết thúc — học viên học theo gói buổi, hết
 * thì nạp thêm, lên level là chuyển lớp. Code trước đây lẫn cả hai: lớp có {@code number_of_sessions} + {@code closed_at}
 * (theo khoá) nhưng thẻ lại nạp thêm buổi được (liên tục).</p>
 */
public enum ClassMode {
    /** Lớp theo khoá: có khai giảng / bế giảng, mặc định. */
    COHORT,
    /** Lớp liên tục: học theo gói buổi, không có ngày kết thúc. */
    ROLLING
}
