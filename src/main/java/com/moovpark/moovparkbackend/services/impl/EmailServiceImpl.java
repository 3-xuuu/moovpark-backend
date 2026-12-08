package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.email.SubscriptionPaidEmailData;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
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
    @Value("${app.mail.from:noreply@moovpark.com}")
    private String fromAddress;

    // Hop thu van hanh co nguoi doc — dich den khi khach bam Reply tren mail noreply.
    @Value("${app.mail.reply-to:contact@moovpark.com}")
    private String replyToAddress;


    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async
    public void sendEmail(String toEmail, String subject, String htmlContent) {
        sendEmail(toEmail, subject, htmlContent, null);
    }

    @Async
    public void sendEmail(String toEmail, String subject, String htmlContent, String replyTo) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            // WHY MULTIPART_MODE_MIXED (khong phai `true` = MIXED_RELATED nhu truoc):
            //   MIXED_RELATED dung root `multipart/mixed`, Gmail liet ke moi part ben trong
            //   vao thanh dinh kem — logo cu bi hien thanh file dinh kem thay vi anh header.
            //   Gio header la wordmark chu (xem EmailLayout), khong con inline resource nao,
            //   nen chi can MIXED.
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, MimeMessageHelper.MULTIPART_MODE_MIXED, "UTF-8");
            helper.setFrom(fromAddress, "MoovPark");
            // Mail di tu noreply@ (khong ai doc). Khach bam Reply van den duoc hop thu
            // van hanh contact@ thay vi roi vao khoang khong — tru khi caller chi dinh nguoi nhan khac.
            helper.setReplyTo(replyTo != null && !replyTo.isBlank() ? replyTo : replyToAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            // WHY 2 tham so (plain, html) thay vi setText(html, true):
            //   Sinh ra `multipart/alternative` co ca text/plain. Mail HTML-only cham rule
            //   MIME_HTML_ONLY cua SpamAssassin — nguyen nhan chinh khien mail OTP roi vao
            //   Spam. Ban plain sinh tu dong nen khong bao gio lech noi dung voi ban HTML.
            helper.setText(EmailLayout.toPlainText(htmlContent), htmlContent);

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
            helper.setFrom(fromAddress, "MoovPark");
            // Mail di tu noreply@ (khong ai doc). Khach bam Reply van den duoc hop thu
            // van hanh contact@ thay vi roi vao khoang khong.
            helper.setReplyTo(replyToAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            // Kem ban text/plain — xem WHY o sendEmail.
            helper.setText(EmailLayout.toPlainText(htmlContent), htmlContent);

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
    public void sendEmailWithPdfAttachment(String toEmail, String subject, String htmlContent,
                                           String attachmentName, byte[] pdfBytes) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress, "MoovPark");
            helper.setReplyTo(replyToAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(EmailLayout.toPlainText(htmlContent), htmlContent);
            helper.addAttachment(attachmentName, new ByteArrayResource(pdfBytes), "application/pdf");
            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Email with PDF failed to {}: {}", toEmail, ex.getMessage());
        }
    }

    @Async
    @Override
    public void sendEmailWithAttachment(String toEmail, String subject, String htmlContent,
                                        String attachmentName, byte[] bytes, String contentType) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress, "MoovPark");
            helper.setReplyTo(replyToAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(EmailLayout.toPlainText(htmlContent), htmlContent);
            helper.addAttachment(attachmentName, new ByteArrayResource(bytes), contentType);
            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Email with attachment failed to {}: {}", toEmail, ex.getMessage());
        }
    }

    @Async
    public void sendEmailWithInlineImages(String toEmail, String subject,
                                          String htmlContent, Map<String, String> inlineImagesBase64) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_RELATED, "UTF-8");
            helper.setFrom(fromAddress, "MoovPark");
            // Mail di tu noreply@ (khong ai doc). Khach bam Reply van den duoc hop thu
            // van hanh contact@ thay vi roi vao khoang khong.
            helper.setReplyTo(replyToAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            // Kem ban text/plain — xem WHY o sendEmail.
            helper.setText(EmailLayout.toPlainText(htmlContent), htmlContent);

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
        // WHY khong con fallback log in mat khau ra day nua: day la mat khau THAT cua
        //   tai khoan vua tao — bat ky ai doc duoc log container (bao gom log
        //   aggregator neu co) se thay mat khau ban dau cua MOI tai khoan tao qua day
        //   (Staff/Partner/Center...). Xac nhan ro rang khi kiem prod dot V1
        //   (docs/security/ROLE-FIX-LOG.md, 22/09/2026): tao 1 tai khoan test qua API
        //   that, doc duoc mat khau nguyen van tu `docker logs`. Neu gui mail that
        //   bai (sandbox/quota het), mat khau khong con cach nao lay lai duoc tu log —
        //   nguoi dung phai di lai duong quen mat khau; danh doi chap nhan duoc, khong
        //   log secret la bat buoc.
        log.info("New account created: role={}, username={}", role, username);

        // Determine login link based on role
        String loginLinkHtml = "";
        String roleUpper = role != null ? role.toUpperCase() : "";
        java.util.List<String> excludedRoles = java.util.List.of("TEACHER", "PARENT", "GATE_SCANNER");

        if ("INVESTOR".equals(roleUpper)) {
            loginLinkHtml = EmailLayout.button("https://portal.moovpark.com/", "Go to Investor Portal");
        } else if (!excludedRoles.contains(roleUpper)) {
            loginLinkHtml = EmailLayout.button("https://admin.moovpark.com/", "Go to Dashboard");
        }

        String body = EmailLayout.p("Dear " + EmailLayout.esc(username) + ",")
                + EmailLayout.p("You have been registered as a <strong>" + EmailLayout.esc(role)
                        + "</strong> in the MoovPark system. Here are your login credentials:")
                + EmailLayout.table(
                        "Email (username)", EmailLayout.esc(username),
                        "Temporary password", EmailLayout.esc(password))
                + loginLinkHtml
                + EmailLayout.callout("For your account security, please log in and change this "
                        + "password immediately.")
                + EmailLayout.small("If you were not expecting this email, you can safely ignore it.")
                + EmailLayout.signature();

        sendEmail(toEmail, "Your MoovPark account has been created",
                EmailLayout.wrap("Your account is ready", body));
    }

    /**
     * Thư mời kích hoạt tài khoản web: nút đặt mật khẩu một lần, không có mật khẩu trong thư (UAT 2.1.3).
     */
    @Async
    public void sendAccountSetupEmail(String toEmail, String role, String setupUrl) {
        log.info("Account setup link sent: role={}", role);
        String body = EmailLayout.p("Dear " + EmailLayout.esc(toEmail) + ",")
                + EmailLayout.p("You have been registered as a <strong>" + EmailLayout.esc(role)
                        + "</strong> in the MoovPark system. Choose your password to activate the account:")
                + EmailLayout.button(setupUrl, "Set my password")
                + EmailLayout.callout("This link works once and is valid for <strong>72 hours</strong>.")
                + EmailLayout.small("Your username is this email address. If the link has expired, use "
                        + "\"Forgot password\" on the sign-in page. If you were not expecting this email, "
                        + "you can safely ignore it.")
                + EmailLayout.signature();

        sendEmail(toEmail, "Activate your MoovPark account",
                EmailLayout.wrap("Set your password", body));
    }

    /**
     * Gửi link reset mật khẩu (tương đương C# SendEmailWithAttachments với token link).
     */
    @Async
    public void sendPasswordResetEmail(String toEmail, String role,
                                       String resetUrl, String newPassword) {
        String body = EmailLayout.p("Dear " + EmailLayout.esc(role) + ",")
                + EmailLayout.p("We received a request to reset your account password. "
                        + "Click the button below to confirm the reset:")
                + EmailLayout.button(resetUrl, "Reset my password")
                + EmailLayout.table("New password", EmailLayout.esc(newPassword))
                + EmailLayout.callout("This link is valid for <strong>5 minutes</strong> only.")
                + EmailLayout.small("If you did not request this, you can safely ignore this email — "
                        + "your password stays unchanged until the link is used.")
                + EmailLayout.signature();

        sendEmail(toEmail, "Reset your MoovPark password",
                EmailLayout.wrap("Password reset request", body));
    }

    /**
     * Gửi mật khẩu mới cho Teacher sau khi reset (từ KidsmoovController.ResetPassword).
     */
    @Async
    public void sendTeacherPasswordResetEmail(String toEmail, String username, String newPassword) {
        String body = EmailLayout.p("Dear Teacher,")
                + EmailLayout.p("Your password has been reset. Here are your updated credentials:")
                + EmailLayout.table(
                        "Username", EmailLayout.esc(username),
                        "Email", EmailLayout.esc(toEmail),
                        "New password", EmailLayout.esc(newPassword))
                + EmailLayout.callout("For your account security, please log in and change this "
                        + "password immediately.")
                + EmailLayout.small("If you did not request this, contact your administrator immediately.")
                + EmailLayout.signature();

        sendEmail(toEmail, "Your MoovPark teacher password was reset",
                EmailLayout.wrap("Password reset", body));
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
        String amount = formatPaidAmount(data);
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

        String body = EmailLayout.p("<strong>"
                        + SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.GREETING, escape(data.buyerName()))
                        + "</strong>")
                + EmailLayout.p(SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.INTRO))
                + EmailLayout.table(
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_ORDER_ID), escape(data.orderId()),
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_TXN_TYPE), purchaseLabel,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_PLAN),
                        escape(data.planName()) + " (" + periodLabel + ")",
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_PAID_AT), paidAt,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.L_TOTAL),
                        "<span style=\"font-size:17px;color:#127BF9\">" + amount + "</span>")
                + invoiceBlockHtml
                + "<p style=\"margin:24px 0 0;font-size:15px;line-height:1.65;color:#1f2937\">"
                        + SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.FOOTER_REGARDS) + "<br><strong>"
                        + SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.FOOTER_TEAM) + "</strong></p>";

        sendEmail(data.recipientEmail(),
                SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.SUBJECT, data.orderId()),
                EmailLayout.wrap(SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.TITLE), body));
    }

    private static final java.time.format.DateTimeFormatter DATE_TIME_FMT =
            java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    /**
     * Khoi huong dan khi khach CHUA yeu cau xuat hoa don.
     * WHY khong con nut/link? Yeu cau xuat hoa don gio lam TRONG dashboard (muc Lich
     * su mua goi). Email chi nhac, khong gan link → tranh be mat token public.
     */
    private String buildInvoiceHintBlock(String lang) {
        return EmailLayout.callout(
                "<strong>" + SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.CTA_HEADING) + "</strong><br>"
                        + SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.CTA_BODY));
    }

    /** Khoi xac nhan khi khach DA yeu cau xuat hoa don luc checkout. */
    private String buildInvoiceRequestedBlock(String lang, SubscriptionPaidEmailData data) {
        String company = data.companyName() != null ? escape(data.companyName()) : "—";
        String tax = data.taxCode() != null ? escape(data.taxCode()) : "—";
        return EmailLayout.h2(SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_HEADING))
                + EmailLayout.table(
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_COMPANY), company,
                        SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_TAX), tax)
                + EmailLayout.small(SubscriptionEmailI18n.t(lang, SubscriptionEmailI18n.Key.REQ_BODY));
    }

    /**
     * Format so tien theo currency.
     * WHY tach VND vs khac? VND khong co phan le + dung dau cham ngan cach hang nghin
     * (chuan VN). SGD/USD giu 2 chu so thap phan.
     *
     * GOTCHA da tung sai: truoc day chi chia 100 khi currency == "SGD", hardcode.
     * Ngay doi tien te quoc te sang USD la moi don USD hien GAP 100 LAN ($99 -> 9.900,00).
     * Gio hoi CurrencyResolver.minorUnitsPerMajor — dung cho MOI currency, ke ca
     * nhom 0 chu so thap phan (JPY/KRW) va cac currency them sau nay.
     */
    private String formatAmount(java.math.BigDecimal amount, String currency) {
        if (amount == null) return "—";
        if ("VND".equalsIgnoreCase(currency)) {
            return String.format("%,d", amount.longValue()).replace(',', '.') + " ₫";
        }
        int minorUnits = com.moovpark.moovparkbackend.utils.CurrencyResolver.minorUnitsPerMajor(currency);
        java.math.BigDecimal major = minorUnits == 1
                ? amount
                : amount.divide(java.math.BigDecimal.valueOf(minorUnits), 2, java.math.RoundingMode.HALF_UP);
        return String.format("%,.2f %s", major, currency != null ? currency : "");
    }

    /**
     * Dong so tien tren email: tien THUC THU, kem tien NIEM YET trong ngoac neu khac.
     *
     * <p>Vd khach quoc te: {@code "2.574.000 ₫ (≈ 99,00 USD)"}. Khach VN: chi
     * {@code "2.400.000 ₫"} vi displayCurrency null.</p>
     */
    private String formatPaidAmount(SubscriptionPaidEmailData data) {
        String charged = formatAmount(data.totalAmount(), data.currency());
        if (data.displayCurrency() == null || data.displayAmount() == null
                || data.displayCurrency().equalsIgnoreCase(data.currency())) {
            return charged;
        }
        return charged + " (≈ " + formatAmount(data.displayAmount(), data.displayCurrency()) + ")";
    }

    /** Escape toi thieu chong HTML injection qua field do user nhap (companyName...). */
    private String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
