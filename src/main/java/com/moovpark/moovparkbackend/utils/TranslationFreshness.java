package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.models.TranslationReview;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Một bản dịch của một ngôn ngữ đang ĐẦY ĐỦ, THIẾU hay LỖI THỜI so với bản gốc hiện tại.
 *
 * <p>WHY cần khái niệm "lỗi thời"? Không còn auto-dịch khi lưu: tenant sửa bản gốc thì bản dịch cũ vẫn hiện trên trang
 * public (không bao giờ trắng trang) và admin được báo "ngôn ngữ này lỗi thời" để tự quyết dịch lại lúc nào.</p>
 *
 * <p>WHY dấu vân tay theo từng ngôn ngữ ({@link TranslationReview#getTranslatedHashes()})? Các ngôn ngữ được dịch ở
 * những thời điểm khác nhau; bản gốc đổi giữa lần dịch {@code fr} và {@code en} thì chỉ {@code fr} lỗi thời. Hàng cũ
 * (từ thời Azure auto-dịch) chưa có dấu vân tay: lúc đó mọi bản dịch của hàng đều ra đời cùng lúc với
 * {@link TranslationReview#getSourceText()} nên suy ra từ chính snapshot đó, không cần script migrate dữ liệu.</p>
 *
 * <p>Lớp thuần hàm, không đụng DB: dễ test và dùng chung cho trạng thái hiển thị lẫn job dịch.</p>
 */
public final class TranslationFreshness {

    public enum State { MISSING, STALE, FRESH }

    private TranslationFreshness() {}

    /** sha256 hex của (ngôn ngữ nguồn, chữ nguồn). Đổi ngôn ngữ nguồn của tenant cũng làm mọi bản dịch lỗi thời. */
    public static String hash(String sourceLang, String sourceText) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String input = (sourceLang == null ? "" : sourceLang) + '\0' + (sourceText == null ? "" : sourceText);
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the JDK", e);
        }
    }

    /**
     * @param lang       ngôn ngữ cần xét (khác ngôn ngữ nguồn của field)
     * @param sourceLang ngôn ngữ nguồn hiện tại của field
     * @param sourceText bản gốc hiện tại
     * @param i18n       bản dịch đang có: đang hiển thị HỢP với bản nháp chờ duyệt (bản nháp cũng là "đã dịch")
     * @param review     hàng review của field, null nếu chưa từng qua pipeline dịch
     */
    public static State stateOf(String lang, String sourceLang, String sourceText,
                                Map<String, String> i18n, TranslationReview review) {
        String value = i18n == null ? null : i18n.get(lang);
        if (value == null || value.isBlank()) return State.MISSING;
        // Không có hàng review = bản dịch do seed/import đặt vào: không biết nó dịch từ gì nên coi là đầy đủ.
        if (review == null || review.getSourceText() == null) return State.FRESH;
        String recorded = recordedHash(review, lang, sourceLang);
        return recorded.equals(hash(sourceLang, sourceText)) ? State.FRESH : State.STALE;
    }

    /**
     * Dấu vân tay mới của hàng sau khi dịch {@code translatedLangs} từ bản gốc hiện tại.
     *
     * <p>Trước khi ghi đè snapshot, các ngôn ngữ ĐANG có bản dịch mà chưa có dấu vân tay riêng được đóng đinh vào
     * snapshot CŨ: nếu không, đổi {@code sourceText} của hàng sẽ vô tình làm chúng "tươi" trở lại.</p>
     *
     * @param langsBefore các ngôn ngữ đã có bản dịch (đang hiển thị hoặc nháp) trước lần ghi này, không gồm ngôn ngữ nguồn
     */
    public static Map<String, String> nextHashes(TranslationReview review, String sourceLang, String sourceText,
                                                 Collection<String> langsBefore, Collection<String> translatedLangs) {
        Map<String, String> next = new HashMap<>();
        if (review != null && review.getTranslatedHashes() != null) next.putAll(review.getTranslatedHashes());
        if (review != null && review.getSourceText() != null) {
            for (String lang : langsBefore) {
                next.putIfAbsent(lang, recordedHash(review, lang, sourceLang));
            }
        }
        String current = hash(sourceLang, sourceText);
        for (String lang : translatedLangs) next.put(lang, current);
        return next;
    }

    private static String recordedHash(TranslationReview review, String lang, String fallbackSourceLang) {
        Map<String, String> hashes = review.getTranslatedHashes();
        String own = hashes == null ? null : hashes.get(lang);
        if (own != null) return own;
        String snapshotLang = review.getSourceLang() != null ? review.getSourceLang() : fallbackSourceLang;
        return hash(snapshotLang, review.getSourceText());
    }
}
