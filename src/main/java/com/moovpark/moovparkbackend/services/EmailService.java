package com.moovpark.moovparkbackend.services;

import java.util.List;
import java.util.Map;

/**
 * WHY tất cả method return void?
 * Spring {@code @Async} chỉ hỗ trợ return type là {@code void}, {@code Future},
 * {@code CompletableFuture} hoặc {@code ListenableFuture}. Trả {@code boolean} từ
 * @Async method gây IllegalArgumentException tại runtime ("Invalid return type for
 * async method"). Vì caller đều fire-and-forget (không kiểm tra success), void là chuẩn.
 * Failure được log trong impl + có thể resend qua admin UI nếu cần.
 */
public interface EmailService {
    void sendEmail(String toEmail, String subject, String htmlContent);
    void sendEmailWithAttachments(String toEmail, String subject,
                                            String htmlContent, List<String> attachmentPaths);
    void sendEmailWithInlineImages(String toEmail, String subject,
                                            String htmlContent, Map<String, String> inlineImagesBase64);
    void sendNewAccountEmail(String toEmail, String username,
                                    String password, String role);
    void sendPasswordResetEmail(String toEmail, String role,
                                       String resetUrl, String newPassword);
    void sendTeacherPasswordResetEmail(String toEmail, String username, String newPassword);

}
