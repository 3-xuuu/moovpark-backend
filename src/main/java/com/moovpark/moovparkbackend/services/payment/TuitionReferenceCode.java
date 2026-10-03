package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TuitionReferenceCode — mã đối chiếu NGẮN, DUY NHẤT làm nội dung chuyển khoản
 * (addInfo của VietQR), và đọc ngược từ nội dung sao kê thô để webhook đối soát
 * khớp về đúng KHOẢN.
 *
 * <p>Đợt D (COLLECTION_HUB_PLAN): derive từ <b>khoản</b> (source) thay vì
 * registrationRequestId như bản đầu — khoản thật PH phải trả là
 * {@code tuition_charges} / {@code moov_pass_top_up_requests}; 1 đăng ký có thể
 * có nhiều khoản theo thời gian, mã theo đăng ký sẽ trùng. Prefix theo loại:</p>
 * <ul>
 *   <li>{@code HP} — TUITION_CHARGE (Học Phí), ví dụ HP12345</li>
 *   <li>{@code NB} — MOOVPASS_TOPUP (Nạp Buổi), ví dụ NB77</li>
 *   <li>{@code DK} — REGISTRATION (luồng cũ staff tạo link), ví dụ DK9</li>
 *   <li>{@code ND} — POINT_TOPUP (Nạp Điểm, ví điểm W2), ví dụ ND31</li>
 * </ul>
 * GUEST_ORDER dùng {@code orderCode} riêng của đơn (đã có sẵn trên order), không đi qua đây.
 *
 * <p>WHY derive từ id thay vì random + lưu cột: mã phải tái tạo 2 chiều mà không cần
 * schema; id đã duy nhất. WHY match regex tìm-trong-chuỗi: ngân hàng/app chèn thêm tên
 * người gửi, ghi chú tự động — addInfo không về nguyên vẹn. Match không phân biệt hoa
 * thường, lấy mã HỢP LỆ ĐẦU TIÊN; không thấy → null, caller đưa vào hàng chờ tay.</p>
 */
public final class TuitionReferenceCode {

    /** Mã đã tách: loại nguồn + id. */
    public record Ref(TuitionPaymentSourceType sourceType, Integer sourceRefId) {}

    private static final Pattern EXTRACT_PATTERN = Pattern.compile("\\b(HP|NB|DK|ND)(\\d{1,9})\\b");

    private TuitionReferenceCode() {}

    public static String forSource(TuitionPaymentSourceType sourceType, Integer sourceRefId) {
        if (sourceType == null || sourceRefId == null) {
            throw new IllegalArgumentException("sourceType/sourceRefId must not be null");
        }
        String prefix = prefixOf(sourceType);
        if (prefix == null) {
            throw new IllegalArgumentException("Source " + sourceType + " does not use HP/NB/DK reference codes.");
        }
        return prefix + sourceRefId;
    }

    /** Có mã cho loại nguồn này không (GUEST_ORDER dùng orderCode riêng). */
    public static boolean supports(TuitionPaymentSourceType sourceType) {
        return prefixOf(sourceType) != null;
    }

    /**
     * Quét nội dung chuyển khoản thô tìm mã hợp lệ đầu tiên.
     *
     * @return null nếu không có — webhook handler phải coi là "chưa khớp", KHÔNG đoán.
     */
    public static Ref extract(String rawContent) {
        if (rawContent == null) return null;
        Matcher m = EXTRACT_PATTERN.matcher(rawContent.toUpperCase());
        if (!m.find()) return null;
        TuitionPaymentSourceType type = switch (m.group(1)) {
            case "HP" -> TuitionPaymentSourceType.TUITION_CHARGE;
            case "NB" -> TuitionPaymentSourceType.MOOVPASS_TOPUP;
            case "DK" -> TuitionPaymentSourceType.REGISTRATION;
            case "ND" -> TuitionPaymentSourceType.POINT_TOPUP;
            default -> null;
        };
        if (type == null) return null;
        try {
            return new Ref(type, Integer.parseInt(m.group(2)));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String prefixOf(TuitionPaymentSourceType sourceType) {
        return switch (sourceType) {
            case TUITION_CHARGE -> "HP";
            case MOOVPASS_TOPUP -> "NB";
            case REGISTRATION -> "DK";
            case POINT_TOPUP -> "ND";
            default -> null;
        };
    }
}
