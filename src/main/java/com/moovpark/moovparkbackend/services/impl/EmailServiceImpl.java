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

    // WHY tach From khoi spring.mail.username:
    //   Provider nhu Resend dung username SMTP = chuoi "resend" (khong phai email) ->
    //   setFrom("resend") = dia chi From sai, mail bi tu choi. From phai la 1 dia chi
    //   @moovpark.com da verify. Default = spring.mail.username de giu hanh vi cu (khi
    //   van dung emailserver.vn co username chinh la contact@moovpark.com).
    @Value("${app.mail.from:${spring.mail.username}}")
    private String fromAddress;


    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async
    public void sendEmail(String toEmail, String subject, String htmlContent) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress, "MoovPark System");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlContent, true); // true = isHtml

            if (htmlContent.contains("cid:logo")) {
                org.springframework.core.io.ClassPathResource logoResource =
                        new org.springframework.core.io.ClassPathResource("static/images/logos/logo_moovpark_holding.png");
                if (logoResource.exists()) {
                    helper.addInline("logo", logoResource, "image/png");
                }
            }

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
            helper.setFrom(fromAddress, "MoovPark System");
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
            helper.setFrom(fromAddress, "MoovPark System");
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
        
        String paidAt = "—";
        if (data.paymentDate() != null) {
            try {
                java.time.ZoneId systemZone = java.time.ZoneId.systemDefault();
                java.time.ZoneId vnZone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
                paidAt = data.paymentDate().atZone(systemZone)
                        .withZoneSameInstant(vnZone)
                        .format(DATE_TIME_FMT);
            } catch (Exception e) {
                log.warn("Failed to convert paymentDate timezone, falling back to raw date: {}", e.getMessage());
                paidAt = data.paymentDate().format(DATE_TIME_FMT);
            }
        }

        // Khoi hoa don VAT: tuy theo khach da yeu cau hay chua.
        String invoiceBlockHtml = data.invoiceRequested()
                ? buildInvoiceRequestedBlock(lang, data)
                : buildInvoiceHintBlock(lang);

        String html = """
                <div style="background-color:#f8fafc;padding:40px 16px;font-family:'Inter',system-ui,-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;min-height:100%%;box-sizing:border-box">
                  <div style="max-width:580px;margin:0 auto;background-color:#ffffff;border-radius:16px;overflow:hidden;box-shadow:0 10px 15px -3px rgba(0,0,0,0.05),0 4px 6px -4px rgba(0,0,0,0.05);border:1px solid #e2e8f0">
                    
                    <!-- Top Bar with Logo -->
                    <div style="padding:32px 32px 24px;text-align:center;border-bottom:1px solid #f1f5f9">
                      <div style="font-size:12px;font-weight:700;letter-spacing:1.5px;text-transform:uppercase;color:#127BF9;margin-bottom:8px">MoovPark System</div>
                      <h2 style="margin:0;font-size:22px;color:#0f172a;font-weight:700;letter-spacing:-0.5px">%s</h2>
                    </div>

                    <!-- Main Content Body -->
                    <div style="padding:32px">
                      <p style="margin:0 0 12px 0;font-size:16px;line-height:1.5;color:#1e293b;font-weight:600">%s</p>
                      <p style="margin:0 0 24px 0;font-size:14px;line-height:1.6;color:#64748b">%s</p>
                      
                      <!-- Transaction details card -->
                      <div style="background-color:#f8fafc;border-radius:12px;padding:24px;border:1px solid #e2e8f0;margin-bottom:24px">
                        <table style="width:100%%;border-collapse:collapse;font-size:14px">
                          <!-- Order ID -->
                          <tr>
                            <td style="padding:8px 0;color:#64748b;font-weight:500">%s</td>
                            <td style="padding:8px 0;text-align:right;color:#0f172a;font-weight:600;font-family:monospace;font-size:13px">%s</td>
                          </tr>
                          <!-- Purchase Type -->
                          <tr>
                            <td style="padding:8px 0;color:#64748b;font-weight:500">%s</td>
                            <td style="padding:8px 0;text-align:right;color:#0f172a;font-weight:500">%s</td>
                          </tr>
                          <!-- Plan Name -->
                          <tr>
                            <td style="padding:8px 0;color:#64748b;font-weight:500">%s</td>
                            <td style="padding:8px 0;text-align:right;color:#0f172a;font-weight:600">%s (%s)</td>
                          </tr>
                          <!-- Paid At -->
                          <tr>
                            <td style="padding:8px 0;color:#64748b;font-weight:500">%s</td>
                            <td style="padding:8px 0;text-align:right;color:#0f172a;font-weight:500">%s</td>
                          </tr>
                          <!-- Divider -->
                          <tr>
                            <td colspan="2" style="padding:16px 0 8px"><div style="border-top:1px solid #e2e8f0;width:100%%"></div></td>
                          </tr>
                          <!-- Total -->
                          <tr>
                            <td style="padding:12px 0 0;color:#475569;font-weight:600;font-size:14px">%s</td>
                            <td style="padding:12px 0 0;text-align:right;font-size:20px;color:#127BF9;font-weight:700">%s</td>
                          </tr>
                        </table>
                      </div>

                      <!-- Invoice Block -->
                      %s
                      
                      <!-- Auto generated notice -->
                      <p style="color:#94a3b8;font-size:12px;line-height:1.6;margin:32px 0 0;text-align:center;border-top:1px solid #f1f5f9;padding-top:20px">%s</p>
                    </div>

                    <!-- Footer regards -->
                    <div style="background-color:#f8fafc;padding:24px 32px;text-align:center;border-top:1px solid #f1f5f9">
                      <p style="margin:0;font-size:13px;color:#475569;line-height:1.6">
                        %s<br>
                        <strong style="color:#0f172a;font-size:14px">%s</strong>
                      </p>
                    </div>
                  </div>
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
                <div style="background-color:#eff6ff;border:1px solid #dbeafe;border-radius:12px;padding:20px;margin:16px 0">
                  <p style="margin:0 0 8px 0;color:#1e40af;font-size:14px;font-weight:700">
                    <span style="margin-right:6px">💡</span>%s
                  </p>
                  <p style="margin:0;color:#475569;font-size:13px;line-height:1.6">%s</p>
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
                <div style="background-color:#f0fdf4;border:1px solid #bbf7d0;border-radius:12px;padding:20px;margin:16px 0">
                  <p style="margin:0 0 12px 0;color:#166534;font-size:14px;font-weight:700">
                    <span style="margin-right:6px">✅</span>%s
                  </p>
                  <div style="background-color:#ffffff;border-radius:8px;padding:12px 16px;border:1px solid #dcfce7;font-size:13px;line-height:1.6;color:#374151">
                    <table style="width:100%%;border-collapse:collapse">
                      <tr>
                        <td style="color:#6b7280;padding:2px 0;width:30%%;vertical-align:top">%s</td>
                        <td style="color:#1f2937;padding:2px 0;font-weight:600">%s</td>
                      </tr>
                      <tr>
                        <td style="color:#6b7280;padding:2px 0;width:30%%;vertical-align:top">%s</td>
                        <td style="color:#1f2937;padding:2px 0;font-weight:600">%s</td>
                      </tr>
                    </table>
                  </div>
                  <p style="margin:12px 0 0 0;color:#166534;font-size:13px;line-height:1.6">%s</p>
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
        java.math.BigDecimal displayAmount = amount;
        if ("SGD".equalsIgnoreCase(currency)) {
            displayAmount = amount.divide(java.math.BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP);
        }
        return String.format("%,.2f %s", displayAmount, currency != null ? currency : "");
    }

    /** Escape toi thieu chong HTML injection qua field do user nhap (companyName...). */
    private String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
