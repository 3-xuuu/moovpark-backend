package com.moovpark.moovparkbackend.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.regex.Pattern;

/** Chia lượt gửi ai-service và nhận diện HTML. Thuần hàm, không đụng DB. */
public final class TranslationBatching {

    /** Có ít nhất một thẻ HTML thật ({@code <p>}, {@code </li>}, {@code <br/>}...). "a < b" hay "<3" thì không. */
    private static final Pattern HTML_TAG = Pattern.compile("</?[a-zA-Z][a-zA-Z0-9-]*(\\s[^<>]*)?/?>");

    private TranslationBatching() {}

    /**
     * WHY nhận diện bằng nội dung thay vì bảng "entity.field là HTML"? Blog, bài học, trang pháp lý, khối nội dung đều có
     * thể chứa HTML hoặc chữ thường tuỳ người nhập; bảng cứng sẽ sai ngay khi có field mới. Gửi nhầm chữ thường là
     * "html" vô hại (không có thẻ để giữ), còn gửi HTML là "text" làm model có thể dịch cả tên thẻ.
     */
    public static boolean looksLikeHtml(String text) {
        return text != null && HTML_TAG.matcher(text).find();
    }

    /**
     * Gom theo thứ tự: một lượt đóng lại khi thêm ô kế tiếp làm vượt {@code maxItems} hoặc {@code maxChars}.
     * Ô riêng lẻ dài hơn {@code maxChars} vẫn đứng một mình một lượt (caller đã loại ô quá trần trước đó).
     */
    public static <T> List<List<T>> batch(List<T> items, ToIntFunction<T> size, int maxItems, int maxChars) {
        List<List<T>> batches = new ArrayList<>();
        List<T> current = new ArrayList<>();
        int chars = 0;
        for (T item : items) {
            int s = size.applyAsInt(item);
            if (!current.isEmpty() && (current.size() >= maxItems || chars + s > maxChars)) {
                batches.add(current);
                current = new ArrayList<>();
                chars = 0;
            }
            current.add(item);
            chars += s;
        }
        if (!current.isEmpty()) batches.add(current);
        return batches;
    }
}
