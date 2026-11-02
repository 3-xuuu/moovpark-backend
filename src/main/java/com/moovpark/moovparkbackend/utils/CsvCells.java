package com.moovpark.moovparkbackend.utils;

/**
 * Ô CSV an toàn. Mọi ô chữ được đặt trong dấu nháy kép, và ô bắt đầu bằng {@code = + - @} (hoặc tab, xuống dòng) được chèn
 * dấu nháy đơn phía trước để Excel/Sheets không hiểu là công thức: tên trung tâm do người ngoài nhập qua form liên hệ,
 * nên là dữ liệu không tin cậy (CSV injection). Số thật đi qua {@link #number}, không bị chèn dấu nháy (số âm hợp lệ).
 */
public final class CsvCells {

    /** Ký tự đầu mà bảng tính coi là bắt đầu một công thức. */
    private static final String FORMULA_START = "=+-@\t\r";

    private CsvCells() {
    }

    public static String text(String value) {
        if (value == null) return "";
        String v = value;
        if (!v.isEmpty() && FORMULA_START.indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    public static String number(Number value) {
        return value == null ? "" : value.toString();
    }
}
