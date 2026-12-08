package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.email.SubscriptionPaidEmailData;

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

    /**
     * Như {@link #sendEmail(String, String, String)} nhưng đặt Reply-To riêng, ví dụ email trung tâm cho thư gửi
     * ứng viên: bấm Trả lời là tới trung tâm chứ không tới hộp thư vận hành MoovPark. Rỗng = Reply-To mặc định.
     */
    void sendEmail(String toEmail, String subject, String htmlContent, String replyTo);
    void sendEmailWithAttachments(String toEmail, String subject,
                                            String htmlContent, List<String> attachmentPaths);
    /** One PDF attached from memory (invoice receipts); no file on disk needed. */
    void sendEmailWithPdfAttachment(String toEmail, String subject, String htmlContent,
                                    String attachmentName, byte[] pdfBytes);
    /** Một tệp đính kèm bất kỳ từ bộ nhớ (ví dụ lịch .ics của vé sự kiện). */
    void sendEmailWithAttachment(String toEmail, String subject, String htmlContent,
                                 String attachmentName, byte[] bytes, String contentType);
    void sendEmailWithInlineImages(String toEmail, String subject,
                                            String htmlContent, Map<String, String> inlineImagesBase64);
    /** Thư mời kích hoạt: link đặt mật khẩu một lần thay cho mật khẩu tạm. */
    void sendAccountSetupEmail(String toEmail, String role, String setupUrl);

    void sendNewAccountEmail(String toEmail, String username,
                                    String password, String role);
    void sendPasswordResetEmail(String toEmail, String role,
                                       String resetUrl, String newPassword);
    void sendTeacherPasswordResetEmail(String toEmail, String username, String newPassword);

    /**
     * Gui email xac nhan don hang sau khi thanh toan subscription thanh cong,
     * kem CTA "nhap thong tin xuat hoa don" neu khach quen yeu cau luc checkout.
     */
    void sendSubscriptionPaidEmail(SubscriptionPaidEmailData data);

}
