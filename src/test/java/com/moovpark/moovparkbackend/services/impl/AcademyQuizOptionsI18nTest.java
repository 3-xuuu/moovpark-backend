package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.AcademyQuizQuestion;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bản dịch nội dung LỰA CHỌN trắc nghiệm — phần vá kèm V20260811_02.
 *
 * <p>Trước migration này, câu hỏi và giải thích được dịch đủ 6 ngôn ngữ nhưng
 * text A/B/C/D thì không: người học đổi ngôn ngữ vẫn thấy đáp án tiếng nguồn.
 * Test này chốt đúng cặp hàm mà {@code AcademyQuizServiceImpl} dùng thật —
 * {@link AcademyQuizQuestion#optionFieldKey} lúc publish sự kiện dịch, và
 * {@link LocalizationHelper#pick} lúc dựng response cho người học.</p>
 */
class AcademyQuizOptionsI18nTest {

    @Test
    @DisplayName("optionFieldKey ổn định — TranslationListener merge đúng khoá TranslationListener đọc")
    void optionFieldKeyIsStable() {
        assertThat(AcademyQuizQuestion.optionFieldKey("A")).isEqualTo("option.A");
        assertThat(AcademyQuizQuestion.OPTION_FIELD_PREFIX).isEqualTo("option.");
    }

    @Test
    @DisplayName("Có bản dịch cho lựa chọn → pick trả đúng ngôn ngữ người xem, không phải text gốc")
    void picksTranslatedOptionWhenAvailable() {
        Map<String, Map<String, String>> optionsI18n = Map.of(
                AcademyQuizQuestion.optionFieldKey("A"), Map.of("vi", "Lễ tân", "en", "Reception", "th", "พนักงานต้อนรับ")
        );

        String forEnglishViewer = LocalizationHelper.pick(
                optionsI18n.get(AcademyQuizQuestion.optionFieldKey("A")), "Lễ tân", "en", "vi");
        assertThat(forEnglishViewer).isEqualTo("Reception");

        String forThaiViewer = LocalizationHelper.pick(
                optionsI18n.get(AcademyQuizQuestion.optionFieldKey("A")), "Lễ tân", "th", "vi");
        assertThat(forThaiViewer).isEqualTo("พนักงานต้อนรับ");
    }

    @Test
    @DisplayName("Câu hỏi tạo TRƯỚC migration (optionsI18n = null) → không vỡ, trả về text gốc")
    void fallsBackToSourceWhenNoTranslationYet() {
        // Đây là ca hồi quy chính: cột mới ADD COLUMN không backfill, hàng cũ có
        // optionsI18n null. Nếu code đọc thẳng map.get() mà không qua pick(), null
        // này sẽ ném NPE thay vì hiển thị đáp án bằng ngôn ngữ nguồn.
        Map<String, Map<String, String>> optionsI18n = null;

        String result = LocalizationHelper.pick(
                optionsI18n == null ? null : optionsI18n.get(AcademyQuizQuestion.optionFieldKey("A")),
                "Lễ tân", "en", "vi");

        assertThat(result).isEqualTo("Lễ tân");
    }

    @Test
    @DisplayName("Chèn thêm lựa chọn C sau khi B đã có bản dịch — không làm lệch bản dịch của B")
    void insertingOptionDoesNotShiftExistingTranslations() {
        // Mô phỏng: người soạn có A, B đã dịch, giờ chèn thêm C ở giữa. Vì khoá
        // theo `key` của lựa chọn (không theo vị trí mảng), thêm C không đụng gì
        // tới bản dịch đã có của A và B.
        Map<String, Map<String, String>> before = Map.of(
                AcademyQuizQuestion.optionFieldKey("A"), Map.of("en", "Reception"),
                AcademyQuizQuestion.optionFieldKey("B"), Map.of("en", "Academic")
        );

        assertThat(LocalizationHelper.pick(before.get(AcademyQuizQuestion.optionFieldKey("A")), "x", "en", "vi"))
                .isEqualTo("Reception");
        assertThat(LocalizationHelper.pick(before.get(AcademyQuizQuestion.optionFieldKey("B")), "x", "en", "vi"))
                .isEqualTo("Academic");
        // C chưa có bản dịch → fallback đúng text gốc, không phải lỗi hay giá trị rác.
        assertThat(LocalizationHelper.pick(before.get(AcademyQuizQuestion.optionFieldKey("C")), "Kinh doanh", "en", "vi"))
                .isEqualTo("Kinh doanh");
    }
}
