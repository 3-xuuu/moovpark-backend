package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.utils.EmailLayout;

import java.util.Map;

/**
 * Build subject + HTML cho cac loai {@link PortalNotificationType} — xem
 * PORTAL_NOTIFICATIONS_PLAN.md muc 4. Tach khoi listener de de doc/sua noi dung
 * ma khong dung logic gui.
 *
 * <p><b>WHY tieng Anh, khong i18n theo country?</b> Investment KHONG co truong
 * country (chi admin chon tay luc initialize-center, khong luu lai) → khong co
 * co so de resolve lang. Toan bo mail he thong khong nam trong luong
 * subscription/affiliate deu dung tieng Anh (brand quoc te) — xem
 * {@code EmailServiceImpl}, {@code MeetingBookingService}.</p>
 *
 * <p><b>WHY moi mail deu di qua {@link EmailLayout#wrap}?</b> De khach nhan duoc
 * cung 1 khung thuong hieu (logo header, footer phap ly) o MOI email, thay vi moi
 * template mot kieu HTML tho nhu truoc.</p>
 */
final class PortalEmailTemplates {

    private PortalEmailTemplates() {}

    record Mail(String subject, String html) {}

    static Mail build(PortalNotificationType type, Investment inv, Map<String, String> p, String adminBaseUrl, String portalBaseUrl) {
        return switch (type) {
            case NEW_REGISTRATION -> new Mail(
                    "New investor registration #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    EmailLayout.wrap("New investor registration",
                            EmailLayout.badge("Draft — not submitted")
                                    + EmailLayout.p("A new investor has registered on the portal.")
                                    + EmailLayout.table(
                                            "Full name", EmailLayout.esc(inv.getFullName()),
                                            "Contact", EmailLayout.esc(inv.getEmail())
                                                    + (inv.getPhone() != null ? "<br>" + EmailLayout.esc(inv.getPhone()) : ""),
                                            "Track", trackLabel(inv),
                                            "Message", inv.getSpecialRequirements() != null && !inv.getSpecialRequirements().isBlank()
                                                    ? EmailLayout.esc(inv.getSpecialRequirements()) : "—",
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.small("Go to Admin &rarr; Investments to review and <strong>assign a "
                                            + "sales owner</strong>. Reaching out to nudge them to finish the profile "
                                            + "is recommended."))
            );

            case PROFILE_SUBMITTED -> new Mail(
                    "New investment profile #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    EmailLayout.wrap("New investment profile awaiting review",
                            EmailLayout.p("An investor has submitted their profile for review.")
                                    + EmailLayout.table(
                                            "Investor", EmailLayout.esc(inv.getFullName()),
                                            "Email", EmailLayout.esc(inv.getEmail()),
                                            "Track", trackLabel(inv),
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.small("Go to Admin &rarr; Investments to review and approve."))
            );

            case PROFILE_APPROVED -> new Mail(
                    "Your investment profile has been approved",
                    EmailLayout.wrap("Your profile is approved",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.p("MoovPark has approved your investment profile. You can now "
                                            + "continue with the next steps in the Portal.")
                                    + EmailLayout.button(portalBaseUrl, "Open the Portal")
                                    + EmailLayout.signature())
            );

            case PROFILE_REJECTED -> new Mail(
                    "Your investment profile needs more information",
                    EmailLayout.wrap("Additional information required",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.p("Your investment profile needs updates before it can be approved:")
                                    + EmailLayout.callout(EmailLayout.esc(p.getOrDefault("reason",
                                            "Please contact MoovPark for details.")))
                                    + EmailLayout.p("Please update your profile in the Portal and resubmit.")
                                    + EmailLayout.button(portalBaseUrl, "Open the Portal")
                                    + EmailLayout.signature())
            );

            case CONTRACT_SIGNED -> new Mail(
                    "%s signed the e-contract #%d".formatted(inv.getFullName(), inv.getId()),
                    EmailLayout.wrap("E-contract has been signed",
                            EmailLayout.p("An investor has signed their contract electronically.")
                                    + EmailLayout.table(
                                            "Investor", EmailLayout.esc(inv.getFullName()),
                                            "Email", EmailLayout.esc(inv.getEmail()),
                                            "Track", trackLabel(inv),
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.small("Check the tenant initialization criteria in Admin."))
            );

            case PHYSICAL_CONTRACT_UPLOADED -> new Mail(
                    "%s uploaded a wet-signed contract #%d".formatted(inv.getFullName(), inv.getId()),
                    EmailLayout.wrap("Wet-signed contract uploaded",
                            EmailLayout.p("An investor has uploaded a physically signed contract.")
                                    + EmailLayout.table(
                                            "Investor", EmailLayout.esc(inv.getFullName()),
                                            "Email", EmailLayout.esc(inv.getEmail()),
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.small("Go to Admin &rarr; Investments to view the uploaded file."))
            );

            case CLAUSE_COMMENT_FROM_INVESTOR -> new Mail(
                    "%s commented on a clause (%s)".formatted(inv.getFullName(), p.getOrDefault("clauseRef", "—")),
                    EmailLayout.wrap("New clause comment from the investor",
                            EmailLayout.table(
                                            "Investor", EmailLayout.esc(inv.getFullName()),
                                            "Email", EmailLayout.esc(inv.getEmail()),
                                            "Document", EmailLayout.esc(p.getOrDefault("documentType", "—")),
                                            "Clause", EmailLayout.esc(p.getOrDefault("clauseRef", "—")),
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.callout(EmailLayout.esc(p.getOrDefault("body", "")))
                                    + EmailLayout.small("Go to Admin &rarr; Investments to reply."))
            );

            case CLAUSE_REPLY_FROM_ADMIN -> new Mail(
                    "MoovPark replied to a contract clause",
                    EmailLayout.wrap("New reply on a contract clause",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.table(
                                            "Document", EmailLayout.esc(p.getOrDefault("documentType", "—")),
                                            "Clause", EmailLayout.esc(p.getOrDefault("clauseRef", "—")))
                                    + EmailLayout.callout(EmailLayout.esc(p.getOrDefault("body", "")))
                                    + EmailLayout.button(portalBaseUrl, "View in the Portal")
                                    + EmailLayout.signature())
            );

            case DOCUMENT_VERSION_UPLOADED -> new Mail(
                    "A new contract version is available (v%s)".formatted(p.getOrDefault("versionNo", "?")),
                    EmailLayout.wrap("New contract version",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.p("MoovPark has uploaded a new version of your contract document.")
                                    + EmailLayout.table(
                                            "Document", EmailLayout.esc(p.getOrDefault("documentType", "—")),
                                            "Version", "v" + EmailLayout.esc(p.getOrDefault("versionNo", "?")),
                                            "Change note", p.get("changeNote") != null && !p.get("changeNote").isBlank()
                                                    ? EmailLayout.esc(p.get("changeNote")) : "—")
                                    + EmailLayout.button(portalBaseUrl, "View in the Portal")
                                    + EmailLayout.signature())
            );

            case TENANT_INITIALIZED -> new Mail(
                    "Your operations account is ready",
                    EmailLayout.wrap("Your operations account is ready",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.p("MoovPark has initialized your <strong>"
                                            + EmailLayout.esc(p.getOrDefault("tenantType", "center"))
                                            + "</strong> operations account. From now on you have two places to sign in:")
                                    + EmailLayout.ul(
                                            "<strong>Investor Portal</strong> (" + portalBaseUrl
                                                    + ") — track your profile, documents, and contracts.",
                                            "<strong>Operations dashboard</strong> (" + adminBaseUrl
                                                    + ") — manage the actual center. Login credentials were sent "
                                                    + "in a separate email during setup.")
                                    + EmailLayout.signature())
            );

            case SUCCESS_MANAGER_ASSIGNED -> new Mail(
                    "Your success manager: %s".formatted(p.getOrDefault("managerName", "")),
                    EmailLayout.wrap("Meet your Customer Success Manager",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.p("From now on, <strong>"
                                            + EmailLayout.esc(p.getOrDefault("managerName", ""))
                                            + "</strong> will support you through the rollout.")
                                    + EmailLayout.table(
                                            "Name", EmailLayout.esc(p.getOrDefault("managerName", "—")),
                                            "Email", EmailLayout.esc(p.getOrDefault("managerEmail", "—")),
                                            "Phone", p.get("managerPhone") != null && !p.get("managerPhone").isBlank()
                                                    ? EmailLayout.esc(p.get("managerPhone")) : "—")
                                    + EmailLayout.signature())
            );

            case FINANCE_APPROVED -> new Mail(
                    "Finance approved #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    EmailLayout.wrap("Profile passed finance review",
                            EmailLayout.badge("Finance approved")
                                    + EmailLayout.table(
                                            "Investor", EmailLayout.esc(inv.getFullName()),
                                            "Email", EmailLayout.esc(inv.getEmail()),
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.small("The profile can now be approved in Admin &rarr; Investments."))
            );

            case FINANCE_REJECTED -> new Mail(
                    "Finance rejected #%d — %s".formatted(inv.getId(), inv.getFullName()),
                    EmailLayout.wrap("Profile did not pass finance review",
                            EmailLayout.badge("Finance rejected")
                                    + EmailLayout.table(
                                            "Investor", EmailLayout.esc(inv.getFullName()),
                                            "Email", EmailLayout.esc(inv.getEmail()),
                                            "Investment", "#" + inv.getId())
                                    + EmailLayout.callout(EmailLayout.esc(p.getOrDefault("note", "—")))
                                    + EmailLayout.small("The profile cannot be approved until finance signs off again."))
            );

            case CONTRACT_COUNTERSIGNED -> new Mail(
                    "Your contract now has both signatures",
                    EmailLayout.wrap("Contract signed by both parties",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.p("Your contract has been signed and stamped by MoovPark, so it now "
                                            + "carries both parties' signatures. You can download the final version "
                                            + "in the Portal.")
                                    + EmailLayout.button(portalBaseUrl, "Open the Portal")
                                    + EmailLayout.signature())
            );

            case NEGOTIATION_REPLY_FROM_ADMIN -> new Mail(
                    "MoovPark replied to your negotiation request \"%s\"".formatted(p.getOrDefault("title", "")),
                    EmailLayout.wrap("Reply to your negotiation request",
                            EmailLayout.p("Hi " + EmailLayout.esc(inv.getFullName()) + ",")
                                    + EmailLayout.table(
                                            "Request", EmailLayout.esc(p.getOrDefault("title", "—")),
                                            "Category", EmailLayout.esc(p.getOrDefault("category", "—")),
                                            "Outcome", EmailLayout.esc(statusLabel(p.getOrDefault("status", "—"))))
                                    + EmailLayout.callout(EmailLayout.esc(p.getOrDefault("adminResponse", "")))
                                    + EmailLayout.button(portalBaseUrl, "View in the Portal")
                                    + EmailLayout.signature())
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
}
