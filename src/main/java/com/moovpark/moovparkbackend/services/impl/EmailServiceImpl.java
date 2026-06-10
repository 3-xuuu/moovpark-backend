package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.email.SubscriptionPaidEmailData;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.SubscriptionEmailI18n;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String smtpUsername;


    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async
    public void sendEmail(String toEmail, String subject, String htmlContent) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(smtpUsername, "MoovPark System");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true); // true = isHtml
            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Email sending failed to {} ({}): {}", toEmail, subject, ex.getMessage());
        }
    }

    @Async
    public void sendEmailWithAttachments(String toEmail, String subject,
                                         String htmlContent, List<String> attachmentPaths) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(smtpUsername, "MoovPark System");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);

            for (String path : attachmentPaths) {
                java.io.File file = new java.io.File(path);
                if (file.exists()) {
                    helper.addAttachment(file.getName(), file);
                }
            }

            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Email with attachments failed to {}: {}", toEmail, ex.getMessage());
        }
    }

    @Async
    public void sendEmailWithInlineImages(String toEmail, String subject,
                                          String htmlContent, Map<String, String> inlineImagesBase64) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_RELATED, "UTF-8");
            helper.setFrom(smtpUsername, "MoovPark System");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true);

            if (inlineImagesBase64 != null) {
                for (Map.Entry<String, String> entry : inlineImagesBase64.entrySet()) {
                    String base64Data = entry.getValue();
                    String cid = entry.getKey();
                    if (base64Data != null && !base64Data.isBlank()) {
                        byte[] imageBytes = Base64.getDecoder().decode(base64Data);
                        ByteArrayResource resource = new ByteArrayResource(imageBytes) {
                            @Override
                            @Transactional(readOnly = true)
                            public String getFilename() {
                                return cid + ".png";
                            }
                        };
                        helper.addInline(cid, resource, "image/png");
                    }
                }
            }

            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Email with inline images failed to {}: {}", toEmail, ex.getMessage());
        }
    }

    // ──────────────────── Email Templates ────────────────────

    /**
     * Gửi mật khẩu mới cho Staff/Partner vừa được tạo.
     */
    @Async
    public void sendNewAccountEmail(String toEmail, String username,
                                    String password, String role) {
        // Fallback log in case email sending fails due to sandbox limits or quota
        log.info("============== CREATED ACCOUNT ==============");
        log.info("Role: {}", role);
        log.info("Email (Username): {}", username);
        log.info("Password: {}", password);
        log.info("===========================================");

        // Determine login link based on role
        String loginLinkHtml = "";
        String roleUpper = role != null ? role.toUpperCase() : "";
        java.util.List<String> excludedRoles = java.util.List.of("TEACHER", "PARENT", "GATE_SCANNER");
        
        if ("INVESTOR".equals(roleUpper)) {
            loginLinkHtml = "<p>You can log in to your investor portal here: <a href=\"https://portal.moovpark.com/\">https://portal.moovpark.com/</a></p>";
        } else if (!excludedRoles.contains(roleUpper)) {
            loginLinkHtml = "<p>You can log in to your dashboard here: <a href=\"https://admin.moovpark.com/\">https://admin.moovpark.com/</a></p>";
        }

        String html = """
                <p>Dear %s,</p>
                <p>You have been registered as a <strong>%s</strong> in the <strong>MoovPark</strong> system.</p>
                <p>Here are your login credentials:</p>
                <ul>
                  <li><strong>Email (Username):</strong> %s</li>
                  <li><strong>Password:</strong> %s</li>
                </ul>
                %s
                <p>Please log in and change your password immediately to ensure account security.</p>
                <p>If you were not expecting this email, you can safely ignore it.</p>
                <p>Best regards,<br><strong>The MoovPark Team</strong></p>
                """.formatted(username, role, username, password, loginLinkHtml);

        sendEmail(toEmail, "Your MoovPark Account Has Been Created", html);
    }

    /**
     * Gửi link reset mật khẩu (tương đương C# SendEmailWithAttachments với token link).
     */
    @Async
    public void sendPasswordResetEmail(String toEmail, String role,
                                       String resetUrl, String newPassword) {
        String html = """
                <p>Dear %s,</p>
                <p>We received a request to reset your account password.</p>
                <p>Click the link below to reset it automatically:</p>
                <p><a href='%s' style='color:#127BF9'>Reset My Password</a></p>
                <p><strong>New Password:</strong> <b>%s</b></p>
                <p><strong>Note:</strong> This link is valid for <b>5 minutes</b> only.</p>
                <p>If you did not request this, please ignore this email.</p>
                <p>Best regards,<br>The Support Team</p>
                """.formatted(role, resetUrl, newPassword);

        sendEmail(toEmail, "Reset Your Password", html);
    }

    /**
     * Gửi mật khẩu mới cho Teacher sau khi reset (từ KidsmoovController.ResetPassword).
     */
    @Async
    public void sendTeacherPasswordResetEmail(String toEmail, String username, String newPassword) {
        String html = """
                <p>Dear Teacher,</p>
                <p>Your password has been reset. Here is your new login password:</p>
                <h2 style='color:#127BF9'>%s</h2>
                <p>For your account's security, please log in and change your password immediately.</p>
                <ul>
                  <li>Username: <b>%s</b></li>
                  <li>Email: <b>%s</b></li>
                </ul>
                <p>If you did not request this, please contact the administrator immediately.</p>
                <p>Best regards,<br>The MoovPark Team</p>
                """.formatted(newPassword, username, toEmail);

        sendEmail(toEmail, "Password Reset - Teacher Account", html);
    }

    /**
     * Email xac nhan thanh toan subscription thanh cong + (tuy chon) CTA xuat hoa don.
     *
     * WHY re-dung sendEmail(@Async) thay vi tu createMimeMessage o day?
     *   sendEmail da boc try/catch + log fallback + @Async. Goi lai = DRY, dong
     *   nhat hanh vi loi. Method nay chi lo phan BUILD HTML (trach nhiem template).
     *
     * WHY re nhanh CTA theo invoiceRequested?
     *   • false → khach QUEN yeu cau xuat hoa don luc checkout → hien nut dan ho
     *     vao trang nhap thong tin (đung kich ban user mo ta).
     *   • true  → khach da yeu cau roi → khong hien nut (tranh nhap trung), thay
     *     bang dong xac nhan "dang xu ly" + thong tin phap nhan da ghi nhan.
     */
    @Async
    public void sendSubscriptionPaidEmail(SubscriptionPaidEmailData data) {
        // Resolve toan bo text theo lang nguoi mua (catalog tu fallback "en" neu lang la).
        String lang = data.lang();
        String amount = formatAmount(data.totalAmount(), data.currency());
        String periodLabel = SubscriptionEmailI18n.t(lang,
                "YEARLY".equalsIgnoreCase(data.billingPeriod())
                        ? SubscriptionEmailI18n.Key.PERIOD_YEAR
                        : SubscriptionEmailI18n.Key.PERIOD_MONTH);
        String purchaseLabel = SubscriptionEmailI18n.t(lang,
                "TOP_UP".equalsIgnoreCase(data.purchaseType())
                        ? SubscriptionEmailI18n.Key.TXN_TOPUP
                        : SubscriptionEmailI18n.Key.TXN_UPGRADE);
        String paidAt = data.paymentDate() != null
                ? data.paymentDate().format(DATE_TIME_FMT) : "—";

        // Khoi hoa don VAT: tuy theo khach da yeu cau hay chua.
        String invoiceBlockHtml = data.invoiceRequested()
                ? buildInvoiceRequestedBlock(lang, data)
                : buildInvoiceHintBlock(lang);

        String html = """
                <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto;color:#1f2937">
                  <h2 style="color:#127BF9">%s</h2>
                  <p>%s</p>
                  <p>%s</p>
                  <table style="width:100%%;border-collapse:collapse;margin:16px 0">
                    <tr><td style="padding:8px 0;color:#6b7280">%s</td>
                        <td style="padding:8px 0;text-align:right"><strong>%s</strong></td></tr>
                    <tr><td style="padding:8px 0;color:#6b7280">%s</td>
                        <td style="padding:8px 0;text-align:right">%s</td></tr>
                    <tr><td style="padding:8px 0;color:#6b7280">%s</td>
                        <td style="padding:8px 0;text-align:right">%s (%s)</td></tr>
                    <tr><td style="padding:8px 0;color:#6b7280">%s</td>
                        <td style="padding:8px 0;text-align:right">%s</td></tr>
                    <tr style="border-top:1px solid #e5e7eb">
                        <td style="padding:12px 0;color:#6b7280">%s</td>
                        <td style="padding:12px 0;text-align:right;font-size:18px;color:#127BF9">
                          <strong>%s</strong></td></tr>
                  </table>
                  %s
                  <p style="color:#9ca3af;font-size:12px;margin-top:24px">%s</p>
                  <p style="margin-top:16px">%s<br><strong>%s</strong></p>
                </div>
                """.formatted(
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.TITLE),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.GREETING, escape(data.buyerName())),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.INTRO),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_ORDER_ID), escape(data.orderId()),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_TXN_TYPE), purchaseLabel,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_PLAN),
                        escape(data.planName()), periodLabel,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_PAID_AT), paidAt,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_TOTAL), amount,
                        invoiceBlockHtml,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.FOOTER_AUTO),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.FOOTER_REGARDS),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.FOOTER_TEAM));

        sendEmail(data.recipientEmail(),
                SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.SUBJECT, data.orderId()), html);
    }

    private static final java.time.format.DateTimeFormatter DATE_TIME_FMT =
            java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    /**
     * Khoi huong dan khi khach CHUA yeu cau xuat hoa don.
     * WHY khong con nut/link? Yeu cau xuat hoa don gio lam TRONG dashboard (muc Lich
     * su mua goi). Email chi nhac, khong gan link → tranh be mat token public.
     */
    private String buildInvoiceHintBlock(String lang) {
        return """
                <div style="background:#f0f7ff;border:1px solid #cfe3ff;border-radius:8px;padding:16px;margin:8px 0">
                  <p style="margin:0 0 8px"><strong>%s</strong></p>
                  <p style="margin:0;color:#4b5563">%s</p>
                </div>
                """.formatted(
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.CTA_HEADING),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.CTA_BODY));
    }

    /** Khoi xac nhan khi khach DA yeu cau xuat hoa don luc checkout. */
    private String buildInvoiceRequestedBlock(String lang, SubscriptionPaidEmailData data) {
        String company = data.companyName() != null ? escape(data.companyName()) : "—";
        String tax = data.taxCode() != null ? escape(data.taxCode()) : "—";
        return """
                <div style="background:#f0fdf4;border:1px solid #bbf7d0;border-radius:8px;padding:16px;margin:8px 0">
                  <p style="margin:0 0 8px"><strong>%s</strong></p>
                  <p style="margin:0;color:#4b5563">%s: <strong>%s</strong><br>
                     %s: <strong>%s</strong></p>
                  <p style="margin:8px 0 0;color:#4b5563">%s</p>
                </div>
                """.formatted(
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_HEADING),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_COMPANY), company,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_TAX), tax,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_BODY));
    }

    /**
     * Format so tien theo currency.
     * WHY tach VND vs khac? VND khong co phan le + dung dau cham ngan cach hang nghin
     * (chuan VN). SGD/USD giu 2 chu so thap phan.
     */
    private String formatAmount(java.math.BigDecimal amount, String currency) {
        if (amount == null) return "—";
        if ("VND".equalsIgnoreCase(currency)) {
            return String.format("%,d", amount.longValue()).replace(',', '.') + " ₫";
        }
        return String.format("%,.2f %s", amount, currency != null ? currency : "");
    }

    /** Escape toi thieu chong HTML injection qua field do user nhap (companyName...). */
    private String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
