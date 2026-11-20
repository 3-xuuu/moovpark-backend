package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.Content;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Bộ lọc rủi ro tin Talent (TALENT_PLAN "Duyệt tin lai" + "Quy tắc phí của trung tâm gia sư"). */
class JobPostRiskFilterTest {

    private static List<String> codes(String description) {
        return codes(description, null, null, null);
    }

    private static List<String> codes(String description, Integer salaryMax, SalaryUnit unit, String currency) {
        return JobPostRiskFilter.scan(new Content("Gia sư Toán lớp 9", description, null, null,
                null, salaryMax, unit, currency)).stream().map(RiskFlag::code).toList();
    }

    @Test
    @DisplayName("Tin sạch không có cờ (kể cả lương có dấu chấm ngăn cách)")
    void cleanPostHasNoFlags() {
        assertThat(codes("Dạy kèm Toán lớp 9 tại nhà học sinh quận 3, 3 buổi/tuần. Lương 1.000.000.000 cả năm thì không, "
                + "chỉ 250.000đ/buổi. Yêu cầu sinh viên năm 3 trở lên.")).isEmpty();
    }

    // ───────────────────────────── CONTACT_IN_TEXT ─────────────────────────────

    @ParameterizedTest
    @ValueSource(strings = {
            "Liên hệ 0901234567 để nhận lớp",
            "Gọi ngay 090 123 4567",
            "SĐT: 0901.234.567",
            "Hotline +84 901 234 567",
            "Gửi CV về tuyen.dung@trungtam.vn",
            "Nhắn Zalo cho cô Lan",
            "nhan zalo co Lan",
            "Inbox facebook trung tâm",
            "Xem thêm tại https://trungtam.example/tuyen-dung",
            "Đăng ký tại www.trungtam.vn",
            "Liên hệ qua telegram @lan"
    })
    void contactInTextIsFlagged(String text) {
        assertThat(codes(text)).contains(JobPostRiskFilter.CONTACT_IN_TEXT);
    }

    @Test
    void salaryNumbersAreNotPhones() {
        assertThat(codes("Lương 15.000.000 - 20.000.000 VNĐ/tháng, thưởng 1.500.000")).isEmpty();
    }

    // ───────────────────────────── UPFRONT_FEE ─────────────────────────────

    @ParameterizedTest
    @ValueSource(strings = {
            "Ứng viên đóng phí hồ sơ 200k",
            "ung vien dong phi ho so 200k",
            "Phí đào tạo 1 triệu trước khi đi dạy",
            "Cần đặt cọc 500.000đ để giữ lớp",
            "Tiền cọc 1 tháng lương",
            "PHÍ GIỮ CHỖ 300K",
            "Đóng trước 50% học phí",
            "Nộp trước phí tài liệu",
            "phi dang ky 100k"
    })
    void upfrontFeesAreFlagged(String text) {
        assertThat(codes(text)).contains(JobPostRiskFilter.UPFRONT_FEE);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Phí nhận lớp 30% lương tháng đầu, đóng sau khi nhận lớp.",
            "phi nhan lop 25% luong thang dau, dong sau khi day buoi dau",
            "Trung tâm thu phí nhận lớp 35 phần trăm học phí tháng đầu sau khi gia sư đã dạy."
    })
    void percentageClassFeePaidAfterIsAllowed(String text) {
        assertThat(codes(text)).doesNotContain(JobPostRiskFilter.UPFRONT_FEE);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Phí nhận lớp 500.000đ",
            "phi nhan lop 1 trieu",
            "Phí nhận lớp 30%, đóng trước khi nhận lớp",
            "Phí nhận lớp 30% lương, cọc trước 200k"
    })
    void classFeeWithoutPercentOrPaidUpfrontIsFlagged(String text) {
        assertThat(codes(text)).contains(JobPostRiskFilter.UPFRONT_FEE);
    }

    // ───────────────────────────── SALARY_OUTLIER ─────────────────────────────

    @Test
    void salaryOutliersPerUnit() {
        assertThat(codes("Dạy kèm", 5_000_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.SALARY_OUTLIER);
        assertThat(codes("Dạy kèm", 300_000, SalaryUnit.SESSION, "VND")).isEmpty();
        assertThat(codes("Dạy kèm", 2_000_000, SalaryUnit.HOUR, null)).contains(JobPostRiskFilter.SALARY_OUTLIER);
        assertThat(codes("Giáo viên", 30_000_000, SalaryUnit.MONTH, "VND")).isEmpty();
        assertThat(codes("Giáo viên", 500_000_000, null, null)).contains(JobPostRiskFilter.SALARY_OUTLIER);
        assertThat(codes("Teacher", 40, SalaryUnit.HOUR, "USD")).isEmpty();
        assertThat(codes("Teacher", 500, SalaryUnit.HOUR, "usd")).contains(JobPostRiskFilter.SALARY_OUTLIER);
        // Tiền tệ chưa có ngưỡng: không đoán.
        assertThat(codes("Teacher", 900_000, SalaryUnit.MONTH, "JPY")).isEmpty();
    }

    // ───────────────────────────── BANNED_WORDS ─────────────────────────────

    @ParameterizedTest
    @ValueSource(strings = {"Việc nhẹ lương cao cho sinh viên", "viec nhe luong cao", "Kiếm tiền online tại nhà",
            "Tuyển cộng tác viên kinh doanh đa cấp"})
    void bannedWordsAreFlagged(String text) {
        assertThat(codes(text)).contains(JobPostRiskFilter.BANNED_WORDS);
    }

    @Test
    void ordinaryWordsAreNotBanned() {
        assertThat(codes("Ca đó dạy lúc 18h, cần giáo viên có kinh nghiệm")).isEmpty();
    }

    // ───────────────────────────── content hash ─────────────────────────────

    @Test
    void contentHashIgnoresDiacriticsCaseAndSpacing() {
        String a = JobPostRiskFilter.contentHash("Tuyển giáo viên Tiếng Anh giao tiếp cho trẻ 6-10 tuổi, dạy tối thứ 2-4-6.");
        String b = JobPostRiskFilter.contentHash("tuyen giao vien tieng anh  giao tiep cho tre 6 10 tuoi day toi thu 2 4 6");
        assertThat(a).isNotNull().isEqualTo(b);
        assertThat(JobPostRiskFilter.contentHash("Dạy Toán")).isNull();
    }

    @Test
    void flagsRoundTripThroughJson() {
        List<RiskFlag> flags = List.of(new RiskFlag("UPFRONT_FEE", "Thu tiền \"cọc\" trước"));
        assertThat(JobPostRiskFilter.fromJson(JobPostRiskFilter.toJson(flags))).isEqualTo(flags);
        assertThat(JobPostRiskFilter.fromJson(null)).isEmpty();
    }
}
