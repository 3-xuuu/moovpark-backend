package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.QRCodeService;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Map;

/**
 * QRCodeService — dịch từ QRCodeService.cs (QRCoder) sang ZXing (Google ZXing library).
 *
 * WHY ZXing thay vì QRCoder:
 *   - QRCoder là thư viện .NET, không có port Java chính thức
 *   - ZXing là thư viện QR code chuẩn trong Java/Android ecosystem
 *   - API tương đương: GenerateQrCode(text) → Base64 PNG string
 *
 * Dependency cần thêm vào pom.xml:
 *   <dependency>
 *     <groupId>com.google.zxing</groupId>
 *     <artifactId>core</artifactId>
 *     <version>3.5.2</version>
 *   </dependency>
 *   <dependency>
 *     <groupId>com.google.zxing</groupId>
 *     <artifactId>javase</artifactId>
 *     <version>3.5.2</version>
 *   </dependency>
 */
@Service
@Slf4j
public class QRCodeServiceImpl implements QRCodeService {

    private static final int DEFAULT_SIZE = 400; // pixel (C# dùng module 20px)
    private static final String PNG_FORMAT = "PNG";

    /**
     * Tạo QR code từ text → Base64 PNG string.
     * Tương đương C#: Convert.ToBase64String(qrCode.GetGraphic(20))
     */
    public String generateQrCode(String text) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q, // tương đương ECCLevel.Q
                    EncodeHintType.MARGIN, 1
            );

            BitMatrix bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, DEFAULT_SIZE, DEFAULT_SIZE, hints);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, PNG_FORMAT, outputStream);

            return Base64.getEncoder().encodeToString(outputStream.toByteArray());
        } catch (WriterException | IOException ex) {
            log.error("QR code generation failed for text '{}': {}", text, ex.getMessage());
            throw new RuntimeException("Failed to generate QR code", ex);
        }
    }

    /**
     * Tạo QR code và trả về byte[] thay vì Base64 — hữu ích khi cần lưu file.
     */
    public byte[] generateQrCodeBytes(String text) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            Map<EncodeHintType, Object> hints = Map.of(
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q,
                    EncodeHintType.MARGIN, 1
            );

            BitMatrix bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, DEFAULT_SIZE, DEFAULT_SIZE, hints);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, PNG_FORMAT, outputStream);

            return outputStream.toByteArray();
        } catch (WriterException | IOException ex) {
            log.error("QR code bytes generation failed: {}", ex.getMessage());
            throw new RuntimeException("Failed to generate QR code bytes", ex);
        }
    }
}
