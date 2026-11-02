package com.moovpark.moovparkbackend.services.crm;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Gom lý do một thư không tới được người nhận về một bộ mã ổn định, để báo cáo chiến dịch nhóm và dịch được.
 *
 * <p>WHY có lớp này: Resend trả ba nguồn rời rạc: {@code bounce.type/subType}, đoạn chẩn đoán SMTP
 * ({@code diagnosticCode}, mã dạng 5.1.1) và {@code failed.reason}. Màn hình không thể hiện nguyên văn chữ tiếng Anh của
 * máy chủ người nhận cho sales, nên mỗi nguồn được ánh xạ về một mã rồi web dịch nhãn.</p>
 *
 * <p>Thứ tự ưu tiên: mã lỗi outbox > Suppressed > subType (Resend đã phân loại sẵn, tin cậy hơn đoán chữ) > mã SMTP trong
 * diagnosticCode > loại bounce thô. Phần "không cần mã SMTP" được migration {@code V104_12} lặp lại bằng SQL để gán mã cho
 * thư cũ, nên đổi thứ tự hay thêm nhánh ở đây thì phải sửa cả migration (hoặc ghi migration bổ sung).</p>
 */
public final class CrmDeliveryReasonClassifier {

    public static final String MAILBOX_NOT_FOUND = "MAILBOX_NOT_FOUND";
    public static final String DOMAIN_NOT_FOUND = "DOMAIN_NOT_FOUND";
    public static final String MAILBOX_FULL = "MAILBOX_FULL";
    public static final String MESSAGE_TOO_LARGE = "MESSAGE_TOO_LARGE";
    public static final String CONTENT_REJECTED = "CONTENT_REJECTED";
    public static final String BLOCKED_SPAM_POLICY = "BLOCKED_SPAM_POLICY";
    public static final String TEMPORARY = "TEMPORARY";
    public static final String SUPPRESSED = "SUPPRESSED";
    public static final String PROVIDER_REJECTED = "PROVIDER_REJECTED";
    public static final String QUOTA_REACHED = "QUOTA_REACHED";
    public static final String MAX_ATTEMPTS = "MAX_ATTEMPTS";
    public static final String CAMPAIGN_CANCELLED = "CAMPAIGN_CANCELLED";
    public static final String UNKNOWN = "UNKNOWN";

    private static final Pattern NO_MAILBOX = Pattern.compile("\\b5\\.1\\.[01]\\b|\\b5\\.1\\.10\\b|no such user|user unknown|does not exist|mailbox not found|recipient rejected|unknown user");
    private static final Pattern NO_DOMAIN = Pattern.compile("\\b5\\.1\\.2\\b|domain not found|host not found|nxdomain|no mx|null mx");
    private static final Pattern FULL = Pattern.compile("\\b[45]\\.2\\.2\\b|over quota|mailbox full|quota exceeded|insufficient storage");
    private static final Pattern TOO_LARGE = Pattern.compile("\\b5\\.3\\.4\\b|\\b5\\.2\\.3\\b|message too large|size limit");
    private static final Pattern CONTENT = Pattern.compile("\\b5\\.6\\.\\d+\\b|content rejected|attachment");
    private static final Pattern POLICY = Pattern.compile("\\b5\\.7\\.\\d+\\b|\\b4\\.7\\.\\d+\\b|spam|blocked|blacklist|blocklist|dmarc|reputation|policy|rejected due to");
    private static final Pattern QUOTA = Pattern.compile("quota");

    private CrmDeliveryReasonClassifier() {}

    /**
     * Lý do của một thư BOUNCED. Không bao giờ trả null: bounce không rõ nguyên nhân là {@link #UNKNOWN}.
     *
     * @param bounceType Permanent / Transient / Undetermined / Suppressed (đã chuẩn hoá)
     * @param subType    subType Resend báo, có thể null
     * @param diagnostic chữ chẩn đoán (đã nối), có thể null
     */
    public static String forBounce(String bounceType, String subType, String diagnostic) {
        if ("Suppressed".equalsIgnoreCase(bounceType)) return SUPPRESSED;
        String bySubType = fromSubType(subType);
        if (bySubType != null) return bySubType;
        String byText = fromDiagnostic(diagnostic);
        if (byText != null) return byText;
        if ("Transient".equalsIgnoreCase(bounceType)) return TEMPORARY;
        return UNKNOWN;
    }

    /** Lý do của sự kiện {@code email.failed}: {@code reason} là chữ Resend báo, ví dụ {@code reached_daily_quota}. */
    public static String forFailed(String reason) {
        String text = reason == null ? "" : reason.toLowerCase(Locale.ROOT);
        if (QUOTA.matcher(text).find()) return QUOTA_REACHED;
        return PROVIDER_REJECTED;
    }

    private static String fromSubType(String subType) {
        if (subType == null) return null;
        return switch (subType.toLowerCase(Locale.ROOT)) {
            case "noemail" -> MAILBOX_NOT_FOUND;
            case "mailboxfull" -> MAILBOX_FULL;
            case "messagetoolarge" -> MESSAGE_TOO_LARGE;
            case "contentrejected", "attachmentrejected" -> CONTENT_REJECTED;
            default -> null; // General và giá trị lạ: để mã SMTP quyết định
        };
    }

    private static String fromDiagnostic(String diagnostic) {
        if (diagnostic == null || diagnostic.isBlank()) return null;
        String t = diagnostic.toLowerCase(Locale.ROOT);
        // Thứ tự có ý nghĩa: "5.7.1 ... user unknown" hiếm, nhưng "5.1.1" là kết luận chắc nhất nên đi trước chữ chung "policy".
        if (NO_DOMAIN.matcher(t).find()) return DOMAIN_NOT_FOUND;
        if (NO_MAILBOX.matcher(t).find()) return MAILBOX_NOT_FOUND;
        if (FULL.matcher(t).find()) return MAILBOX_FULL;
        if (TOO_LARGE.matcher(t).find()) return MESSAGE_TOO_LARGE;
        if (CONTENT.matcher(t).find()) return CONTENT_REJECTED;
        if (POLICY.matcher(t).find()) return BLOCKED_SPAM_POLICY;
        return null;
    }
}
