package com.moovpark.moovparkbackend.services;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface VnPayService {
    String createPaymentUrl(HttpServletRequest request, String orderId, long amountInVnd);
    boolean validateSignature(Map<String, String> responseData, String secureHash);

}
