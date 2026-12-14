package com.moovpark.moovparkbackend.models.enums;

/** Giá trị lọc có mã ổn định, slug URL (tiếng Việt không dấu) và nhãn vi/en cho catalog công khai. */
public interface TalentFilterOption {
    String name();

    String slug();

    String label(String lang);
}
