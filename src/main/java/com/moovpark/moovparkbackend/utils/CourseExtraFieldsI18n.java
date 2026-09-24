package com.moovpark.moovparkbackend.utils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Stable, granular translation keys for course-data extra fields. */
public final class CourseExtraFieldsI18n {
    private CourseExtraFieldsI18n() {}

    public static Map<String, String> translatableTexts(Map<String, List<String>> fields) {
        Map<String, String> out = new LinkedHashMap<>();
        if (fields == null) return out;
        fields.forEach((label, values) -> {
            String prefix = encoded(label);
            out.put(prefix + ".label", label);
            if (values != null) {
                for (int i = 0; i < values.size(); i++) out.put(prefix + ".value." + i, values.get(i));
            }
        });
        return out;
    }

    public static Map<String, List<String>> localize(
            Map<String, List<String>> fields,
            Map<String, Map<String, String>> i18n,
            String targetLang,
            String sourceLang) {
        if (fields == null) return null;
        Map<String, List<String>> out = new LinkedHashMap<>();
        fields.forEach((label, values) -> {
            String prefix = encoded(label);
            String localizedLabel = LocalizationHelper.pick(
                    i18n == null ? null : i18n.get(prefix + ".label"), label, targetLang, sourceLang);
            List<String> localizedValues = values == null ? List.of() : java.util.stream.IntStream.range(0, values.size())
                    .mapToObj(index -> LocalizationHelper.pick(
                            i18n == null ? null : i18n.get(prefix + ".value." + index),
                            values.get(index), targetLang, sourceLang))
                    .toList();
            out.put(localizedLabel, localizedValues);
        });
        return out;
    }

    private static String encoded(String value) {
        String safe = value == null ? "" : value;
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(safe.getBytes(StandardCharsets.UTF_8));
    }
}
