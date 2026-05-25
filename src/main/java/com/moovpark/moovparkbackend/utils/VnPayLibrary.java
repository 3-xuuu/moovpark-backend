package com.moovpark.moovparkbackend.utils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

/**
 * VnPayLibrary - Helper class để tạo Hash và query chuỗi url cho VNPAY.
 * Tương đương với VnPayLibrary và Utils trong mã C#.
 */
public class VnPayLibrary {

    /**
     * Hash bằng thuật toán HMAC-SHA512
     */
    public static String hmacSHA512(final String key, final String data) {
        try {
            if (key == null || data == null) {
                throw new NullPointerException();
            }
            final Mac hmac512 = Mac.getInstance("HmacSHA512");
            byte[] hmacKeyBytes = key.getBytes();
            final SecretKeySpec secretKey = new SecretKeySpec(hmacKeyBytes, "HmacSHA512");
            hmac512.init(secretKey);
            byte[] result = hmac512.doFinal(data.getBytes(StandardCharsets.US_ASCII));
            StringBuilder sb = new StringBuilder(2 * result.length);
            for (byte b : result) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception ex) {
            return "";
        }
    }

    /**
     * Tạo query string và chữ ký signature
     */
    public static String hashAllFields(Map<String, String> fields, String secretKey) {
        // VNPAY yêu cầu các keys phải được sort theo thứ tự alphabet
        TreeMap<String, String> sortedFields = new TreeMap<>(fields);
        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();

        for (Map.Entry<String, String> entry : sortedFields.entrySet()) {
            String fieldName = entry.getKey();
            String fieldValue = entry.getValue();
            if ((fieldValue != null) && (!fieldValue.isEmpty())) {
                // Build hash data
                hashData.append(fieldName);
                hashData.append('=');
                hashData.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII));
                hashData.append('&');

                // Build query
                query.append(URLEncoder.encode(fieldName, StandardCharsets.US_ASCII));
                query.append('=');
                query.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII));
                query.append('&');
            }
        }

        if (hashData.length() > 0) {
            hashData.setLength(hashData.length() - 1);
        }
        if (query.length() > 0) {
            query.setLength(query.length() - 1);
        }

        String vnp_SecureHash = hmacSHA512(secretKey, hashData.toString());
        query.append("&vnp_SecureHash=").append(vnp_SecureHash);

        return query.toString();
    }

    /**
     * Hàm validate chữ ký (Signature) trả về từ VNPAY qua IPN
     */
    public static boolean validateSignature(Map<String, String> responseData, String inputHash, String secretKey) {
        if (inputHash == null || secretKey == null) {
            return false;
        }

        TreeMap<String, String> sortedFields = new TreeMap<>(responseData);
        // Xóa thông tin về chữ ký khỏi query trước khi hash lại
        sortedFields.remove("vnp_SecureHashType");
        sortedFields.remove("vnp_SecureHash");

        StringBuilder hashData = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedFields.entrySet()) {
            String fieldName = entry.getKey();
            String fieldValue = entry.getValue();
            if ((fieldValue != null) && (!fieldValue.isEmpty())) {
                hashData.append(URLEncoder.encode(fieldName, StandardCharsets.US_ASCII));
                hashData.append('=');
                hashData.append(URLEncoder.encode(fieldValue, StandardCharsets.US_ASCII));
                hashData.append('&');
            }
        }

        if (hashData.length() > 0) {
            hashData.setLength(hashData.length() - 1);
        }

        String myChecksum = hmacSHA512(secretKey, hashData.toString());
        return myChecksum.equalsIgnoreCase(inputHash);
    }
}
