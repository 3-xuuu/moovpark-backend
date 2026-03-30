package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.util.List;

public interface EmailService {
    boolean sendEmail(String toEmail, String subject, String htmlContent);
    boolean sendEmailWithAttachments(String toEmail, String subject,
                                            String htmlContent, List<String> attachmentPaths);
    void sendNewAccountEmail(String toEmail, String username,
                                    String password, String role);
    void sendPasswordResetEmail(String toEmail, String role,
                                       String resetUrl, String newPassword);
    void sendTeacherPasswordResetEmail(String toEmail, String username, String newPassword);

}
