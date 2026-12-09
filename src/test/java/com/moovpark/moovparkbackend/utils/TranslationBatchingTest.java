package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TranslationBatchingTest {

    @Test
    void detectsRealHtmlTagsButNotPlainTextWithAngleBrackets() {
        assertThat(TranslationBatching.looksLikeHtml("<p>Xin chào</p>")).isTrue();
        assertThat(TranslationBatching.looksLikeHtml("Dòng 1<br/>Dòng 2")).isTrue();
        assertThat(TranslationBatching.looksLikeHtml("<a href=\"https://moovpark.com\">MoovPark</a>")).isTrue();
        assertThat(TranslationBatching.looksLikeHtml("Giá < 500k và > 300k")).isFalse();
        assertThat(TranslationBatching.looksLikeHtml("Yêu <3 trẻ em")).isFalse();
        assertThat(TranslationBatching.looksLikeHtml("Chỉ là chữ thường")).isFalse();
        assertThat(TranslationBatching.looksLikeHtml(null)).isFalse();
    }

    @Test
    void closesABatchWhenItemOrCharLimitWouldBeExceeded() {
        List<Integer> sizes = List.of(10, 10, 10, 10, 10);
        assertThat(TranslationBatching.batch(sizes, s -> s, 2, 1000)).hasSize(3)
                .satisfies(b -> assertThat(b.get(0)).hasSize(2));
        assertThat(TranslationBatching.batch(sizes, s -> s, 100, 25)).hasSize(3);
    }

    @Test
    void anItemLargerThanTheCharLimitStillGetsItsOwnBatch() {
        List<List<Integer>> batches = TranslationBatching.batch(List.of(5, 500, 5), s -> s, 10, 100);
        assertThat(batches).containsExactly(List.of(5), List.of(500), List.of(5));
    }

    @Test
    void emptyInputGivesNoBatches() {
        assertThat(TranslationBatching.batch(List.<Integer>of(), s -> s, 10, 100)).isEmpty();
    }
}
