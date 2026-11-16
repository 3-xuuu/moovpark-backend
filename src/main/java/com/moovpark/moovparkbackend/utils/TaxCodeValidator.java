package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;

import java.util.regex.Pattern;

/**
 * Kiểm tra mã số thuế khách nhập khi yêu cầu xuất hoá đơn VAT. Trước đây mọi chuỗi đều được lưu vào hoá đơn đã xác nhận
 * (TC-E-03: "INVALID-123" được chấp nhận), mà hoá đơn đã xác nhận không sửa được nữa.
 *
 * <p>Việt Nam (hoặc chưa khai báo quốc gia): MST 10 chữ số, hoặc 13 chữ số cho đơn vị phụ thuộc, viết liền hoặc dạng
 * {@code xxxxxxxxxx-yyy}. Quốc gia khác: mỗi nước một định dạng riêng nên chỉ giới hạn độ dài 4–30 và bộ ký tự thông dụng.
 * Chỉ kiểm tra khi khách thực sự yêu cầu hoá đơn VAT và có nhập mã; bỏ trống vẫn qua (frontend chịu trách nhiệm bắt buộc).</p>
 */
public final class TaxCodeValidator {

    private static final Pattern VIETNAM = Pattern.compile("^\\d{10}(-?\\d{3})?$");
    private static final Pattern OTHER = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9 ./-]{3,29}$");

    private TaxCodeValidator() {
    }

    public static void assertValid(Boolean invoiceRequested, String taxCode, String countryCode) {
        if (!Boolean.TRUE.equals(invoiceRequested) || taxCode == null || taxCode.isBlank()) return;
        String code = taxCode.strip();
        boolean vietnam = countryCode == null || countryCode.isBlank() || "VN".equalsIgnoreCase(countryCode.strip());
        boolean valid = (vietnam ? VIETNAM : OTHER).matcher(code).matches();
        if (!valid) {
            throw new BusinessException("TAX_CODE_INVALID", vietnam
                    ? "The tax code must be 10 digits, or 13 digits for a branch unit (xxxxxxxxxx-yyy)."
                    : "The tax code must be 4 to 30 characters: letters, digits, space, dot, slash or hyphen.");
        }
    }
}
