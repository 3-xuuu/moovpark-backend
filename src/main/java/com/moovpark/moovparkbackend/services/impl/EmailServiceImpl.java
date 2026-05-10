package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.EmailService;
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
}
