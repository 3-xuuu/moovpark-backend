package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.utils.TranslationFreshness.State;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Một bản dịch đủ / thiếu / lỗi thời so với bản gốc hiện tại, kể cả hàng cũ từ thời Azure chưa có dấu vân tay. */
class TranslationFreshnessTest {

    private static TranslationReview row(String sourceLang, String sourceText, Map<String, String> hashes) {
        TranslationReview r = new TranslationReview();
        r.setSourceLang(sourceLang);
        r.setSourceText(sourceText);
        r.setTranslatedHashes(hashes);
        return r;
    }

    @Test
    void missingWhenNoTextForTheLanguage() {
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Xin chào", Map.of("vi", "Xin chào"), null)).isEqualTo(State.MISSING);
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Xin chào", Map.of("fr", "  "), null)).isEqualTo(State.MISSING);
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Xin chào", null, null)).isEqualTo(State.MISSING);
    }

    @Test
    void translationWithoutReviewRowIsTreatedAsFresh() {
        // Seed/import đặt bản dịch vào cột i18n mà không qua pipeline: không có mốc để so, coi là đủ.
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Xin chào", Map.of("fr", "Bonjour"), null)).isEqualTo(State.FRESH);
    }

    @Test
    void legacyRowFallsBackToItsSourceSnapshot() {
        TranslationReview legacy = row("vi", "Xin chào", null);
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Xin chào", Map.of("fr", "Bonjour"), legacy)).isEqualTo(State.FRESH);
        // Bản gốc đã đổi sau lần dịch đó: mọi ngôn ngữ của hàng cũ đều lỗi thời.
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Xin chào các bạn", Map.of("fr", "Bonjour"), legacy)).isEqualTo(State.STALE);
        assertThat(TranslationFreshness.stateOf("en", "vi", "Xin chào các bạn", Map.of("en", "Hello"), legacy)).isEqualTo(State.STALE);
    }

    @Test
    void changingTheSourceLanguageMakesEverythingStale() {
        TranslationReview r = row("vi", "Hello", null);
        assertThat(TranslationFreshness.stateOf("fr", "vi", "Hello", Map.of("fr", "Bonjour"), r)).isEqualTo(State.FRESH);
        assertThat(TranslationFreshness.stateOf("fr", "en", "Hello", Map.of("fr", "Bonjour"), r)).isEqualTo(State.STALE);
    }

    @Test
    void perLanguageHashWinsOverTheRowSnapshot() {
        // fr dịch từ bản v1, en dịch từ bản v2; snapshot của hàng là v2.
        TranslationReview r = row("vi", "v2", Map.of(
                "fr", TranslationFreshness.hash("vi", "v1"),
                "en", TranslationFreshness.hash("vi", "v2")));
        Map<String, String> i18n = Map.of("fr", "Bonjour", "en", "Hello");
        assertThat(TranslationFreshness.stateOf("fr", "vi", "v2", i18n, r)).isEqualTo(State.STALE);
        assertThat(TranslationFreshness.stateOf("en", "vi", "v2", i18n, r)).isEqualTo(State.FRESH);
    }

    @Test
    void nextHashesPinsExistingLanguagesToTheOldSnapshotBeforeItIsOverwritten() {
        // Hàng cũ: fr được dịch từ "v1" (snapshot). Giờ dịch en từ "v2": fr phải giữ dấu vân tay của v1, không được tươi lại.
        TranslationReview r = row("vi", "v1", null);
        Map<String, String> next = TranslationFreshness.nextHashes(r, "vi", "v2", List.of("fr"), List.of("en"));

        assertThat(next).containsEntry("fr", TranslationFreshness.hash("vi", "v1"))
                .containsEntry("en", TranslationFreshness.hash("vi", "v2"));

        r.setSourceText("v2");
        r.setTranslatedHashes(next);
        Map<String, String> i18n = Map.of("fr", "Bonjour", "en", "Hello");
        assertThat(TranslationFreshness.stateOf("fr", "vi", "v2", i18n, r)).isEqualTo(State.STALE);
        assertThat(TranslationFreshness.stateOf("en", "vi", "v2", i18n, r)).isEqualTo(State.FRESH);
    }

    @Test
    void nextHashesOnANewRowOnlyRecordsTheTranslatedLanguages() {
        Map<String, String> next = TranslationFreshness.nextHashes(null, "vi", "v1", List.of("fr"), List.of("en"));
        assertThat(next).containsOnlyKeys("en");
    }

    @Test
    void hashSeparatesLanguageFromTextAndIsStable() {
        assertThat(TranslationFreshness.hash("vi", "a")).isEqualTo(TranslationFreshness.hash("vi", "a")).hasSize(64);
        assertThat(TranslationFreshness.hash("vi", "a")).isNotEqualTo(TranslationFreshness.hash("en", "a"));
        // Dấu \0 chặn nhập nhằng ("v" + "ia" vs "vi" + "a").
        assertThat(TranslationFreshness.hash("v", "ia")).isNotEqualTo(TranslationFreshness.hash("vi", "a"));
    }
}
