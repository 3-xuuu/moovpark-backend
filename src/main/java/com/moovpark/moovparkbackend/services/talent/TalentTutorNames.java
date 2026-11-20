package com.moovpark.moovparkbackend.services.talent;

/** Tên hiển thị công khai của gia sư: từ đầu + chữ cái đầu của từ cuối ("Nguyễn Văn An" -> "Nguyễn A."). */
final class TalentTutorNames {

    private TalentTutorNames() {}

    static String display(String fullName) {
        if (fullName == null) return "";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return "";
        if (parts.length == 1) return parts[0];
        String last = parts[parts.length - 1];
        return parts[0] + " " + last.substring(0, last.offsetByCodePoints(0, 1)).toUpperCase() + ".";
    }
}
