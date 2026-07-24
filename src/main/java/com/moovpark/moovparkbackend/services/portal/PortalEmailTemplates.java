package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;

import java.util.Map;

/**
 * Build subject + HTML cho 10 loại {@link PortalNotificationType} — xem
 * PORTAL_NOTIFICATIONS_PLAN.md mục 4. Tách khỏi listener để dễ đọc/sửa nội dung
 * mà không đụng logic gửi.
 *
 * WHY tiếng Việt, không i18n theo country?
 *   Investment KHÔNG có trường country (chỉ admin chọn tay lúc initialize-center,
 *   không lưu lại). Không có cơ sở để resolve lang trước đó. Mail tạo tài khoản
 *   (EmailServiceImpl.sendNewAccountEmail) và mail booking (MeetingBookingService)
 *   — 2 luồng mail investor hiện có — đều KHÔNG i18n, mirror pattern có sẵn thay vì
 *   dựng cơ chế mới không có dữ liệu nuôi nó.
 */
final class PortalEmailTemplates {

    private PortalEmailTemplates() {}

    record Mail(String subject, String html) {}

    static Mail build(PortalNotificationType type, Investment inv, Map<String, String> p, String adminBaseUrl, String portalBaseUrl) {
        return switch (type) {
            case NEW_REGISTRATION -> new Mail(
                    "🆕 Đăng ký đầu tư mới #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>Có nhà đầu tư mới đăng ký</h2>
                    <p><b>Họ tên:</b> %s</p>
                    <p><b>Liên hệ:</b> %s%s</p>
                    <p><b>Nhánh:</b> %s</p>
                    %s
                    <hr/><p style="color:#888">Investment #%d (hồ sơ nháp, chưa nộp) • Vào Admin → Investments
                    để xem và <b>gán sales phụ trách</b>. Nên chủ động liên hệ nhắc hoàn tất hồ sơ.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()),
                            inv.getPhone() != null ? " · " + esc(inv.getPhone()) : "",
                            trackLabel(inv),
                            inv.getSpecialRequirements() != null && !inv.getSpecialRequirements().isBlank()
                                    ? "<p><b>Lời nhắn:</b> " + esc(inv.getSpecialRequirements()) + "</p>" : "",
                            inv.getId())
            );

            case PROFILE_SUBMITTED -> new Mail(
                    "📋 Hồ sơ đầu tư mới #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>Hồ sơ đầu tư mới cần duyệt</h2>
                    <p><b>Nhà đầu tư:</b> %s (%s)</p>
                    <p><b>Nhánh:</b> %s</p>
                    <hr/><p style="color:#888">Investment #%d • Vào Admin → Investments để xem chi tiết và duyệt.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), trackLabel(inv), inv.getId())
            );

            case PROFILE_APPROVED -> new Mail(
                    "Hồ sơ đầu tư của bạn đã được duyệt",
                    """
                    <h2>Hồ sơ đã được duyệt ✅</h2>
                    <p>Chào %s,</p>
                    <p>Hồ sơ đầu tư của bạn đã được MoovPark duyệt. Bạn có thể tiếp tục các bước
                    tiếp theo trong Portal.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Vào Portal</a></p>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), portalBaseUrl)
            );

            case PROFILE_REJECTED -> new Mail(
                    "Hồ sơ đầu tư cần bổ sung",
                    """
                    <h2>Hồ sơ cần bổ sung thêm thông tin</h2>
                    <p>Chào %s,</p>
                    <p>Hồ sơ đầu tư của bạn cần được bổ sung/chỉnh sửa trước khi duyệt tiếp:</p>
                    <p style="background:#fef2f2;padding:12px;border-radius:8px;color:#991b1b">%s</p>
                    <p>Vui lòng cập nhật lại trong Portal.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Vào Portal</a></p>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("reason", "Vui lòng liên hệ MoovPark để biết chi tiết.")), portalBaseUrl)
            );

            case CONTRACT_SIGNED -> new Mail(
                    "✍️ %s đã ký hợp đồng điện tử #%d".formatted(inv.getFullName(), inv.getId()),
                    """
                    <h2>Hợp đồng điện tử đã được ký</h2>
                    <p><b>Nhà đầu tư:</b> %s (%s)</p>
                    <p><b>Nhánh:</b> %s</p>
                    <hr/><p style="color:#888">Investment #%d • Kiểm tra điều kiện khởi tạo tenant trong Admin.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), trackLabel(inv), inv.getId())
            );

            case PHYSICAL_CONTRACT_UPLOADED -> new Mail(
                    "📎 %s đã nộp hợp đồng ký tay #%d".formatted(inv.getFullName(), inv.getId()),
                    """
                    <h2>Hợp đồng ký tay đã được tải lên</h2>
                    <p><b>Nhà đầu tư:</b> %s (%s)</p>
                    <hr/><p style="color:#888">Investment #%d • Vào Admin → Investments để xem file đã nộp.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), inv.getId())
            );

            case CLAUSE_COMMENT_FROM_INVESTOR -> new Mail(
                    "💬 %s bình luận điều khoản (%s)".formatted(inv.getFullName(), p.getOrDefault("clauseRef", "—")),
                    """
                    <h2>Bình luận điều khoản mới từ nhà đầu tư</h2>
                    <p><b>Nhà đầu tư:</b> %s (%s)</p>
                    <p><b>Tài liệu:</b> %s · <b>Điều khoản:</b> %s</p>
                    <p style="background:#fffbeb;padding:12px;border-radius:8px">%s</p>
                    <hr/><p style="color:#888">Investment #%d • Vào Admin → Investments để trả lời.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()),
                            esc(p.getOrDefault("documentType", "—")), esc(p.getOrDefault("clauseRef", "—")),
                            esc(p.getOrDefault("body", "")), inv.getId())
            );

            case CLAUSE_REPLY_FROM_ADMIN -> new Mail(
                    "MoovPark đã phản hồi điều khoản hợp đồng",
                    """
                    <h2>Phản hồi mới về điều khoản hợp đồng</h2>
                    <p>Chào %s,</p>
                    <p><b>Tài liệu:</b> %s · <b>Điều khoản:</b> %s</p>
                    <p style="background:#eef2ff;padding:12px;border-radius:8px">%s</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Xem trong Portal</a></p>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("documentType", "—")),
                            esc(p.getOrDefault("clauseRef", "—")), esc(p.getOrDefault("body", "")), portalBaseUrl)
            );

            case DOCUMENT_VERSION_UPLOADED -> new Mail(
                    "Hợp đồng có phiên bản mới (v%s)".formatted(p.getOrDefault("versionNo", "?")),
                    """
                    <h2>Phiên bản hợp đồng mới</h2>
                    <p>Chào %s,</p>
                    <p>MoovPark vừa tải lên phiên bản mới của tài liệu <b>%s</b> (v%s).</p>
                    %s
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Xem trong Portal</a></p>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("documentType", "—")),
                            p.getOrDefault("versionNo", "?"),
                            p.get("changeNote") != null && !p.get("changeNote").isBlank()
                                    ? "<p><b>Ghi chú:</b> " + esc(p.get("changeNote")) + "</p>" : "",
                            portalBaseUrl)
            );

            case TENANT_INITIALIZED -> new Mail(
                    "Tài khoản vận hành của bạn đã sẵn sàng 🎉",
                    """
                    <h2>Tài khoản vận hành đã được khởi tạo</h2>
                    <p>Chào %s,</p>
                    <p>MoovPark đã khởi tạo tài khoản vận hành <b>%s</b> cho bạn. Từ giờ bạn có
                    <b>hai nơi đăng nhập</b>:</p>
                    <ul>
                      <li><b>Portal đầu tư</b> (%s) — theo dõi hồ sơ, tài liệu, hợp đồng.</li>
                      <li><b>Trang quản trị vận hành</b> (%s) — quản lý trung tâm thật, thông tin
                      đăng nhập đã được gửi ở email riêng lúc khởi tạo.</li>
                    </ul>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("tenantType", "trung tâm")),
                            portalBaseUrl, adminBaseUrl)
            );

            case SUCCESS_MANAGER_ASSIGNED -> new Mail(
                    "Đối tác thành công của bạn: %s".formatted(p.getOrDefault("managerName", "")),
                    """
                    <h2>Giới thiệu Đối tác thành công (CSM)</h2>
                    <p>Chào %s,</p>
                    <p>Từ nay, <b>%s</b> sẽ đồng hành cùng bạn trong quá trình triển khai:</p>
                    <ul>
                      <li>Email: %s</li>
                      %s
                    </ul>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("managerName", "")),
                            esc(p.getOrDefault("managerEmail", "")),
                            p.get("managerPhone") != null && !p.get("managerPhone").isBlank()
                                    ? "<li>Điện thoại: " + esc(p.get("managerPhone")) + "</li>" : "")
            );

            case FINANCE_APPROVED -> new Mail(
                    "✅ Kế toán đã duyệt tài chính #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>Hồ sơ đã qua duyệt tài chính</h2>
                    <p><b>Nhà đầu tư:</b> %s (%s)</p>
                    <hr/><p style="color:#888">Investment #%d • Có thể duyệt hồ sơ (approve) ở Admin → Investments.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), inv.getId())
            );

            case FINANCE_REJECTED -> new Mail(
                    "⚠️ Kế toán từ chối tài chính #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>Hồ sơ chưa đạt duyệt tài chính</h2>
                    <p><b>Nhà đầu tư:</b> %s (%s)</p>
                    <p style="background:#fef2f2;padding:12px;border-radius:8px;color:#991b1b">%s</p>
                    <hr/><p style="color:#888">Investment #%d • Chưa thể approve hồ sơ cho tới khi kế toán duyệt lại.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()),
                            esc(p.getOrDefault("note", "—")), inv.getId())
            );

            case CONTRACT_COUNTERSIGNED -> new Mail(
                    "Hợp đồng đã có đủ chữ ký hai bên 🎉",
                    """
                    <h2>Hợp đồng đã được MoovPark ký/đóng dấu</h2>
                    <p>Chào %s,</p>
                    <p>Hợp đồng của bạn đã có đủ chữ ký hai bên. Bạn có thể tải bản cuối trong Portal.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Vào Portal</a></p>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), portalBaseUrl)
            );

            case NEGOTIATION_REPLY_FROM_ADMIN -> new Mail(
                    "MoovPark đã phản hồi yêu cầu đàm phán \"%s\"".formatted(p.getOrDefault("title", "")),
                    """
                    <h2>Phản hồi yêu cầu đàm phán hợp đồng</h2>
                    <p>Chào %s,</p>
                    <p><b>Yêu cầu:</b> %s (%s)</p>
                    <p><b>Kết quả:</b> %s</p>
                    <p style="background:#eef2ff;padding:12px;border-radius:8px">%s</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Xem trong Portal</a></p>
                    <p>Trân trọng,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("title", "")),
                            esc(p.getOrDefault("category", "")),
                            esc(statusLabel(p.getOrDefault("status", ""))),
                            esc(p.getOrDefault("adminResponse", "")), portalBaseUrl)
            );
        };
    }

    private static String statusLabel(String status) {
        return switch (status) {
            case "approved" -> "Đã chấp thuận";
            case "rejected" -> "Không thể chấp thuận";
            case "under_review" -> "Đang xem xét thêm";
            default -> status;
        };
    }

    private static String trackLabel(Investment inv) {
        return "MOOVOS_FRANCHISE".equals(inv.getProductLine())
                ? "MoovOS Franchise Ecosystem"
                : "MoovPark Center Licensing";
    }

    /** Escape tối thiểu để chèn vào HTML email an toàn — mirror MeetingBookingService.esc(). */
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
