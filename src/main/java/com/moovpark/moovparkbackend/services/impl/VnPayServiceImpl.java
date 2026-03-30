package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.VnPayService;

import com.moovpark.moovparkbackend.utils.VnPayLibrary;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * VnPayService - Logic khởi tạo url thanh toán và check response.
 * Tương đương với VnPayService trong C#.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VnPayServiceImpl implements VnPayService {

    @Value("${app.vnpay.tmn-code}")
    private String vnpTmnCode;

    @Value("${app.vnpay.hash-secret}")
    private String vnpHashSecret;

    @Value("${app.vnpay.base-url}")
    private String vnpUrl;

    @Value("${app.vnpay.payment-return-url}")
    private String vnpReturnUrl;

    /**
     * Khởi tạo URL thanh toán cho đơn hàng / subscription
     */
    public String createPaymentUrl(HttpServletRequest request, String orderId, long amountInVnd) {

        if (vnpTmnCode == null || vnpHashSecret == null || vnpTmnCode.isEmpty()) {
            throw new RuntimeException("Missing VNPAY configuration");
        }

        long amountForVnPay = amountInVnd * 100; // VNPAY expects amount * 100
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
        LocalDateTime createdDate = LocalDateTime.now();
        String expireDate = createdDate.plusMinutes(15).format(formatter);

        Map<String, String> vnpParams = new HashMap<>();
        vnpParams.put("vnp_Version", "2.1.0");
        vnpParams.put("vnp_Command", "pay");
        vnpParams.put("vnp_TmnCode", vnpTmnCode);
        vnpParams.put("vnp_Amount", String.valueOf(amountForVnPay));
        vnpParams.put("vnp_CurrCode", "VND");
        vnpParams.put("vnp_TxnRef", orderId);
        vnpParams.put("vnp_OrderInfo", "Thanh toan don hang " + orderId);
        vnpParams.put("vnp_OrderType", "other");
        vnpParams.put("vnp_Locale", "vn");
        vnpParams.put("vnp_ReturnUrl", vnpReturnUrl);
        vnpParams.put("vnp_IpAddr", getIpAddress(request));
        vnpParams.put("vnp_CreateDate", createdDate.format(formatter));
        vnpParams.put("vnp_ExpireDate", expireDate);

        // Sinh query có SecureHash từ VnPayLibrary
        String queryUrl = VnPayLibrary.hashAllFields(vnpParams, vnpHashSecret);

        String paymentUrl = vnpUrl + "?" + queryUrl;
        log.info("VNPAY Payment URL created: {}", paymentUrl);

        return paymentUrl;
    }

    /**
     * Tiện ích lấy IP cho VNPAY parameter (Giống Utils.GetIpAddress)
     */
    private String getIpAddress(HttpServletRequest request) {
        String ipAddress = request.getHeader("X-Forwarded-For");
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }
        if (ipAddress != null && ipAddress.contains(",")) {
            ipAddress = ipAddress.split(",")[0];
        }
        return ipAddress == null ? "127.0.0.1" : ipAddress;
    }

    // Helper checking signature
    public boolean validateSignature(Map<String, String> responseData, String secureHash) {
        return VnPayLibrary.validateSignature(responseData, secureHash, vnpHashSecret);
    }
}
