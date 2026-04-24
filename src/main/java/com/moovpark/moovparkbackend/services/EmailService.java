package com.moovpark.moovparkbackend.services;

import java.util.List;
import java.util.Map;

public interface EmailService {
    boolean sendEmail(String toEmail, String subject, String htmlContent);
    boolean sendEmailWithAttachments(String toEmail, String subject,
                                            String htmlContent, List<String> attachmentPaths);
    boolean sendEmailWithInlineImages(String toEmail, String subject, 
                                            String htmlContent, Map<String, String> inlineImagesBase64);
    void sendNewAccountEmail(String toEmail, String username,
                                    String password, String role);
    void sendPasswordResetEmail(String toEmail, String role,
                                       String resetUrl, String newPassword);
    void sendTeacherPasswordResetEmail(String toEmail, String username, String newPassword);

}
