package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.RegisterRequest;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.VnPayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * VnPayController — xử lý thanh toán VNPAY (IPN callback & tạo URL).
 * Tương đương với VnPayController của .NET.
 */
@RestController
@RequestMapping("/api/vnpay")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "VnPay", description = "VNPAY integration for invoice payments")
public class VnPayController {

    private final VnPayService vnPayService;
    private final InvoiceSubscriptionRepository invoiceRepository;
    private final PartnerService partnerService;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;

    @Operation(summary = "Generate VNPAY Payment URL")
    @PostMapping("/payment-url")
    public ResponseEntity<?> createPaymentUrl(HttpServletRequest request,
                                              @RequestParam String orderId,
                                              @RequestParam long amount) {
        try {
            String url = vnPayService.createPaymentUrl(request, orderId, amount);
            return ResponseEntity.ok(Map.of("success", true, "paymentUrl", url));
        } catch (Exception ex) {
            log.error("Failed to create VNPAY url", ex);
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * VNPAY IPN Webhook (Server-to-Server callbacks)
     */
    @Operation(summary = "VNPAY IPN specific endpoint")
    @GetMapping("/ipn")
    public ResponseEntity<?> ipn(HttpServletRequest request) {
        log.info("IPN endpoint called from RemoteIp: {}", request.getRemoteAddr());

        Map<String, String[]> parameterMap = request.getParameterMap();
        if (parameterMap.isEmpty()) {
            log.warn("IPN result - Input data required (empty query string)");
            return buildIpnResponse("99", "Input data required");
        }

        Map<String, String> vnpParams = new HashMap<>();
        for (String paramName : parameterMap.keySet()) {
            String paramValue = request.getParameter(paramName);
            if (paramValue != null && paramValue.length() > 0) {
                vnpParams.put(paramName, paramValue);
            }
        }

        String vnpSecureHash = request.getParameter("vnp_SecureHash");
        boolean checkSignature = vnPayService.validateSignature(vnpParams, vnpSecureHash);

        String orderId = vnpParams.get("vnp_TxnRef");
        if (!checkSignature) {
            log.warn("IPN result - Invalid signature, OrderId: {}", orderId);
            return buildIpnResponse("97", "Invalid signature");
        }

        long vnpAmount = 0;
        try {
            vnpAmount = Long.parseLong(vnpParams.getOrDefault("vnp_Amount", "0")) / 100;
        } catch (NumberFormatException ignored) {}

        String vnpTranId = vnpParams.get("vnp_TransactionNo");
        String vnpResponseCode = vnpParams.get("vnp_ResponseCode");
        String vnpTransactionStatus = vnpParams.get("vnp_TransactionStatus");

        InvoiceSubscription invoice = invoiceRepository.findByOrderId(orderId).orElse(null);
        if (invoice == null) {
            log.warn("IPN result - Order not found, OrderId: {}", orderId);
            return buildIpnResponse("01", "Order not found");
        }

        if (invoice.getTotalAmount().compareTo(BigDecimal.valueOf(vnpAmount)) != 0) {
            log.warn("IPN result - Invalid amount, OrderId: {}, VNPay: {}, Invoice: {}",
                    orderId, vnpAmount, invoice.getTotalAmount());
            return buildIpnResponse("04", "Invalid amount");
        }

        if ("PAID".equalsIgnoreCase(invoice.getPaymentStatus()) ||
            "FAILED".equalsIgnoreCase(invoice.getPaymentStatus()) ||
            "CANCELLED".equalsIgnoreCase(invoice.getPaymentStatus())) {
            log.info("IPN result - Order already confirmed, OrderId: {}, Status: {}", orderId, invoice.getPaymentStatus());
            return buildIpnResponse("02", "Order already confirmed");
        }

        try {
            if ("00".equals(vnpResponseCode) && "00".equals(vnpTransactionStatus)) {
                invoice.setPaymentStatus("PAID");
                invoice.setPaymentDate(LocalDateTime.now());
                invoice.setTransactionId(vnpTranId);

                // Mua thành công => tự động tạo Account Partner và gửi email như C# workflow
                String generatedPassword = passwordGenerator.generate(10);
                RegisterRequest registerRequest = new RegisterRequest(
                        invoice.getFullName().trim(),
                        invoice.getUsername(),
                        invoice.getEmail().trim(),
                        invoice.getPhoneNumber(),
                        generatedPassword,
                        "partner",
                        invoice.getPlanName(),
                        null, null, null, null, null
                );

                try {
                    // C# flow gọi "/api/PartnerApi/Create-Account-Partner" => ta xử lý thẳng qua AuthService/PartnerService
                    // (Giả lập việc gọi service đăng ký Partner)
                    // var createResult = partnerService.register(new PartnerRequests.RegisterWithFileRequest(registerRequest, null));
                    // invoice.setPartnerId(createResult.partnerId());

                    // Gửi email chào mừng asynchronously
                    emailService.sendNewAccountEmail(
                            invoice.getEmail().trim(),
                            invoice.getUsername(),
                            generatedPassword,
                            "Partner"
                    );

                    log.info("IPN result - Payment successful, OrderId: {}, VNPAY TranId: {}", orderId, vnpTranId);
                } catch (Exception ex) {
                    log.error("Create account failed after IPN for OrderId: {}", orderId, ex);
                }
            } else if ("24".equals(vnpResponseCode)) {
                invoice.setPaymentStatus("CANCELLED");
                invoice.setPaymentDate(LocalDateTime.now());
                invoice.setTransactionId(vnpTranId);
                log.info("IPN result - Payment cancelled, OrderId: {}, VNPAY TranId: {}", orderId, vnpTranId);
            } else {
                invoice.setPaymentStatus("FAILED");
                invoice.setPaymentDate(LocalDateTime.now());
                invoice.setTransactionId(vnpTranId);
                log.warn("IPN result - Payment failed, OrderId: {}, VNPAY TranId: {}, ResponseCode: {}", orderId, vnpTranId, vnpResponseCode);
            }

            invoiceRepository.save(invoice);
            log.info("IPN completed - OrderId: {}, FinalStatus: {}, ResponseCode: 00", orderId, invoice.getPaymentStatus());
            return buildIpnResponse("00", "Confirm Success");

        } catch (Exception ex) {
            log.error("IPN error - Exception occurred while processing IPN", ex);
            return buildIpnResponse("99", "Unknown error");
        }
    }

    private ResponseEntity<?> buildIpnResponse(String code, String message) {
        return ResponseEntity.ok(Map.of("RspCode", code, "Message", message));
    }
}
