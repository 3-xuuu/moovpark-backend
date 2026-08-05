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
                    "🆕 New investor registration #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>A new investor has registered</h2>
                    <p><b>Full name:</b> %s</p>
                    <p><b>Contact:</b> %s%s</p>
                    <p><b>Track:</b> %s</p>
                    %s
                    <hr/><p style="color:#888">Investment #%d (draft, not submitted yet) • Go to Admin → Investments
                    to review and <b>assign a sales owner</b>. Reaching out to nudge them to finish the profile is recommended.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()),
                            inv.getPhone() != null ? " · " + esc(inv.getPhone()) : "",
                            trackLabel(inv),
                            inv.getSpecialRequirements() != null && !inv.getSpecialRequirements().isBlank()
                                    ? "<p><b>Message:</b> " + esc(inv.getSpecialRequirements()) + "</p>" : "",
                            inv.getId())
            );

            case PROFILE_SUBMITTED -> new Mail(
                    "📋 New investment profile #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>New investment profile awaiting review</h2>
                    <p><b>Investor:</b> %s (%s)</p>
                    <p><b>Track:</b> %s</p>
                    <hr/><p style="color:#888">Investment #%d • Go to Admin → Investments to review and approve.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), trackLabel(inv), inv.getId())
            );

            case PROFILE_APPROVED -> new Mail(
                    "Your investment profile has been approved",
                    """
                    <h2>Profile approved ✅</h2>
                    <p>Hi %s,</p>
                    <p>MoovPark has approved your investment profile. You can continue with the next
                    steps in the Portal.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Open Portal</a></p>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), portalBaseUrl)
            );

            case PROFILE_REJECTED -> new Mail(
                    "Your investment profile needs more information",
                    """
                    <h2>Additional information required</h2>
                    <p>Hi %s,</p>
                    <p>Your investment profile needs updates before it can be approved:</p>
                    <p style="background:#fef2f2;padding:12px;border-radius:8px;color:#991b1b">%s</p>
                    <p>Please update it in the Portal.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Open Portal</a></p>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("reason", "Please contact MoovPark for details.")), portalBaseUrl)
            );

            case CONTRACT_SIGNED -> new Mail(
                    "✍️ %s signed the e-contract #%d".formatted(inv.getFullName(), inv.getId()),
                    """
                    <h2>E-contract has been signed</h2>
                    <p><b>Investor:</b> %s (%s)</p>
                    <p><b>Track:</b> %s</p>
                    <hr/><p style="color:#888">Investment #%d • Check the tenant initialization criteria in Admin.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), trackLabel(inv), inv.getId())
            );

            case PHYSICAL_CONTRACT_UPLOADED -> new Mail(
                    "📎 %s uploaded a wet-signed contract #%d".formatted(inv.getFullName(), inv.getId()),
                    """
                    <h2>Wet-signed contract uploaded</h2>
                    <p><b>Investor:</b> %s (%s)</p>
                    <hr/><p style="color:#888">Investment #%d • Go to Admin → Investments to view the uploaded file.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), inv.getId())
            );

            case CLAUSE_COMMENT_FROM_INVESTOR -> new Mail(
                    "💬 %s commented on a clause (%s)".formatted(inv.getFullName(), p.getOrDefault("clauseRef", "—")),
                    """
                    <h2>New clause comment from the investor</h2>
                    <p><b>Investor:</b> %s (%s)</p>
                    <p><b>Document:</b> %s · <b>Clause:</b> %s</p>
                    <p style="background:#fffbeb;padding:12px;border-radius:8px">%s</p>
                    <hr/><p style="color:#888">Investment #%d • Go to Admin → Investments to reply.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()),
                            esc(p.getOrDefault("documentType", "—")), esc(p.getOrDefault("clauseRef", "—")),
                            esc(p.getOrDefault("body", "")), inv.getId())
            );

            case CLAUSE_REPLY_FROM_ADMIN -> new Mail(
                    "MoovPark replied to a contract clause",
                    """
                    <h2>New reply on a contract clause</h2>
                    <p>Hi %s,</p>
                    <p><b>Document:</b> %s · <b>Clause:</b> %s</p>
                    <p style="background:#eef2ff;padding:12px;border-radius:8px">%s</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">View in Portal</a></p>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("documentType", "—")),
                            esc(p.getOrDefault("clauseRef", "—")), esc(p.getOrDefault("body", "")), portalBaseUrl)
            );

            case DOCUMENT_VERSION_UPLOADED -> new Mail(
                    "A new contract version is available (v%s)".formatted(p.getOrDefault("versionNo", "?")),
                    """
                    <h2>New contract version</h2>
                    <p>Hi %s,</p>
                    <p>MoovPark has uploaded a new version of the document <b>%s</b> (v%s).</p>
                    %s
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">View in Portal</a></p>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("documentType", "—")),
                            p.getOrDefault("versionNo", "?"),
                            p.get("changeNote") != null && !p.get("changeNote").isBlank()
                                    ? "<p><b>Change note:</b> " + esc(p.get("changeNote")) + "</p>" : "",
                            portalBaseUrl)
            );

            case TENANT_INITIALIZED -> new Mail(
                    "Your operations account is ready 🎉",
                    """
                    <h2>Operations account initialized</h2>
                    <p>Hi %s,</p>
                    <p>MoovPark has initialized your <b>%s</b> operations account. From now on you have
                    <b>two places to sign in</b>:</p>
                    <ul>
                      <li><b>Investor Portal</b> (%s) — track your profile, documents, and contracts.</li>
                      <li><b>Operations dashboard</b> (%s) — manage the actual center; login
                      credentials were sent in a separate email during setup.</li>
                    </ul>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("tenantType", "center")),
                            portalBaseUrl, adminBaseUrl)
            );

            case SUCCESS_MANAGER_ASSIGNED -> new Mail(
                    "Your success manager: %s".formatted(p.getOrDefault("managerName", "")),
                    """
                    <h2>Meet your Customer Success Manager (CSM)</h2>
                    <p>Hi %s,</p>
                    <p>From now on, <b>%s</b> will support you through the rollout:</p>
                    <ul>
                      <li>Email: %s</li>
                      %s
                    </ul>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("managerName", "")),
                            esc(p.getOrDefault("managerEmail", "")),
                            p.get("managerPhone") != null && !p.get("managerPhone").isBlank()
                                    ? "<li>Phone: " + esc(p.get("managerPhone")) + "</li>" : "")
            );

            case FINANCE_APPROVED -> new Mail(
                    "✅ Finance approved #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>Profile passed finance review</h2>
                    <p><b>Investor:</b> %s (%s)</p>
                    <hr/><p style="color:#888">Investment #%d • The profile can now be approved in Admin → Investments.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()), inv.getId())
            );

            case FINANCE_REJECTED -> new Mail(
                    "⚠️ Finance rejected #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    """
                    <h2>Profile did not pass finance review</h2>
                    <p><b>Investor:</b> %s (%s)</p>
                    <p style="background:#fef2f2;padding:12px;border-radius:8px;color:#991b1b">%s</p>
                    <hr/><p style="color:#888">Investment #%d • The profile cannot be approved until finance signs off again.</p>
                    """.formatted(esc(inv.getFullName()), esc(inv.getEmail()),
                            esc(p.getOrDefault("note", "—")), inv.getId())
            );

            case CONTRACT_COUNTERSIGNED -> new Mail(
                    "Your contract now has both signatures 🎉",
                    """
                    <h2>Contract signed/stamped by MoovPark</h2>
                    <p>Hi %s,</p>
                    <p>Your contract now has both parties' signatures. You can download the final version in the Portal.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Open Portal</a></p>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), portalBaseUrl)
            );

            case NEGOTIATION_REPLY_FROM_ADMIN -> new Mail(
                    "MoovPark replied to your negotiation request \"%s\"".formatted(p.getOrDefault("title", "")),
                    """
                    <h2>Reply to your contract negotiation request</h2>
                    <p>Hi %s,</p>
                    <p><b>Request:</b> %s (%s)</p>
                    <p><b>Outcome:</b> %s</p>
                    <p style="background:#eef2ff;padding:12px;border-radius:8px">%s</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">View in Portal</a></p>
                    <p>Best regards,<br/>MoovPark Team</p>
                    """.formatted(esc(inv.getFullName()), esc(p.getOrDefault("title", "")),
                            esc(p.getOrDefault("category", "")),
                            esc(statusLabel(p.getOrDefault("status", ""))),
                            esc(p.getOrDefault("adminResponse", "")), portalBaseUrl)
            );
        };
    }

    private static String statusLabel(String status) {
        return switch (status) {
            case "approved" -> "Approved";
            case "rejected" -> "Not approved";
            case "under_review" -> "Under further review";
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
