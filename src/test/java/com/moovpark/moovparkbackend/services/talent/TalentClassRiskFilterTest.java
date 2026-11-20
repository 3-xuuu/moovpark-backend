package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import com.moovpark.moovparkbackend.services.talent.JobPostRiskFilter.RiskFlag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Bộ lọc rủi ro lớp phụ huynh (TALENT_PLAN Phase 2c): liên hệ, từ cấm, học phí bất thường, đăng lặp. */
class TalentClassRiskFilterTest {

    private static List<String> codes(String name, String note, int fee, SalaryUnit unit, String currency) {
        return TalentClassRiskFilter.scan(new TalentClassRiskFilter.Content(name, note, fee, unit, currency))
                .stream().map(RiskFlag::code).toList();
    }

    @Test
    @DisplayName("Lớp sạch không có cờ")
    void cleanClassHasNoFlags() {
        assertThat(codes("Chị Lan", "Bé học lớp 9, cần gia sư kiên nhẫn, ưu tiên nữ.", 200_000, SalaryUnit.SESSION, "VND")).isEmpty();
        assertThat(codes("Anna", null, 25, SalaryUnit.HOUR, "USD")).isEmpty();
    }

    @Test
    @DisplayName("SĐT, email, Zalo trong ghi chú hoặc tên bị gắn CONTACT_IN_TEXT")
    void contactInNoteOrName() {
        assertThat(codes("Chị Lan", "Gọi 0901234567 nhé", 200_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.CONTACT_IN_TEXT);
        assertThat(codes("Chị Lan 0901234567", null, 200_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.CONTACT_IN_TEXT);
        assertThat(codes("Lan", "mail lan@example.com", 200_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.CONTACT_IN_TEXT);
        assertThat(codes("Lan", "Kết bạn Zalo giúp mình", 200_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.CONTACT_IN_TEXT);
    }

    @Test
    @DisplayName("Từ cấm bị gắn BANNED_WORDS; đóng cọc trước bị gắn UPFRONT_FEE")
    void bannedWordsAndUpfront() {
        assertThat(codes("Lan", "Việc nhẹ lương cao cho gia sư", 200_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.BANNED_WORDS);
        assertThat(codes("Lan", "Gia sư phải đặt cọc trước", 200_000, SalaryUnit.SESSION, "VND")).contains(JobPostRiskFilter.UPFRONT_FEE);
    }

    @Test
    @DisplayName("Học phí quá cao hoặc quá thấp bị gắn ABSURD_FEE")
    void absurdFee() {
        assertThat(codes("Lan", null, 5_000_000, SalaryUnit.SESSION, "VND")).containsExactly(TalentClassRiskFilter.ABSURD_FEE);
        assertThat(codes("Lan", null, 500, SalaryUnit.SESSION, "VND")).containsExactly(TalentClassRiskFilter.ABSURD_FEE);
        assertThat(codes("Lan", null, 300, SalaryUnit.HOUR, "USD")).containsExactly(TalentClassRiskFilter.ABSURD_FEE);
        assertThat(codes("Lan", null, 2_000_000, SalaryUnit.SESSION, "VND")).isEmpty(); // đúng ngưỡng trên, chưa vượt
        assertThat(codes("Lan", null, 20_000, SalaryUnit.SESSION, "VND")).isEmpty();   // đúng ngưỡng dưới
        assertThat(codes("Lan", null, 3_000_000, SalaryUnit.SESSION, "EUR")).isEmpty(); // tiền tệ khác: không đoán
    }

    @Test
    @DisplayName("Mỗi mã cờ xuất hiện một lần")
    void flagsAreUnique() {
        assertThat(codes("Lan 0901234567", "0912345678 zalo kiếm tiền online", 100, SalaryUnit.SESSION, "VND"))
                .doesNotHaveDuplicates();
    }
}
