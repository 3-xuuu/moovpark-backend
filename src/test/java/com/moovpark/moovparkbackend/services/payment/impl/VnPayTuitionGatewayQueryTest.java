package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.utils.VnPayLibrary;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phần phân nhánh của lệnh {@code querydr} — chạy được mà không cần gọi VNPAY thật.
 *
 * <p>Điểm dễ sai nhất được khoá lại ở đây: {@code vnp_ResponseCode} là kết quả của
 * LỆNH TRUY VẤN, còn {@code vnp_TransactionStatus} mới là kết cục THẬT của giao dịch.
 * Lẫn hai cái này nghĩa là báo "đã thu tiền" cho một đơn chưa ai trả.</p>
 */
class VnPayTuitionGatewayQueryTest {

    private static final String HASH_SECRET = "TESTSECRETKEY123";

    private final VnPayTuitionGateway gateway = new VnPayTuitionGateway();
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void paidTransactionIsSuccessAndAmountComesBackInDong() {
        // vnp_Amount đi trên đường truyền là VND x 100
        JsonNode res = signedResponse(Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "14200001",
                "vnp_Amount", "150000000"));

        PaymentVerification v = gateway.parseQueryResponse("42", res, HASH_SECRET);

        assertEquals(PaymentVerification.Outcome.SUCCESS, v.outcome());
        assertEquals("42", v.orderId());
        assertEquals("14200001", v.transactionId());
        assertEquals(1_500_000L, v.paidAmount(), "phải quy về VND, không giữ đơn vị x100");
    }

    @Test
    void customerCancelledIsCancelledNotFailed() {
        JsonNode res = signedResponse(Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "24"));

        assertEquals(PaymentVerification.Outcome.CANCELLED,
                gateway.parseQueryResponse("42", res, HASH_SECRET).outcome());
    }

    @Test
    void otherTransactionStatusIsFailed() {
        JsonNode res = signedResponse(Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "02"));

        assertEquals(PaymentVerification.Outcome.FAILED,
                gateway.parseQueryResponse("42", res, HASH_SECRET).outcome());
    }

    /**
     * Truy vấn không thực hiện được (91 = không thấy giao dịch) KHÔNG được coi là
     * thất bại của giao dịch — đơn phải giữ nguyên để lần sau hoặc IPN xử lý.
     */
    @Test
    void unsuccessfulQueryCommandLeavesTheOrderUntouched() {
        JsonNode res = signedResponse(Map.of(
                "vnp_ResponseCode", "91",
                "vnp_Message", "Transaction not found",
                "vnp_TransactionStatus", "00"));

        PaymentVerification v = gateway.parseQueryResponse("42", res, HASH_SECRET);

        assertEquals(PaymentVerification.Outcome.INVALID, v.outcome(),
                "responseCode != 00 phải là INVALID, dù transactionStatus có là 00");
    }

    @Test
    void tamperedResponseIsRejectedEvenWhenItClaimsSuccess() {
        ObjectNode res = (ObjectNode) signedResponse(Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "24",
                "vnp_Amount", "150000000"));
        // Kẻ tấn công sửa "đã huỷ" thành "đã trả" nhưng không ký lại được.
        res.put("vnp_TransactionStatus", "00");

        assertEquals(PaymentVerification.Outcome.INVALID,
                gateway.parseQueryResponse("42", res, HASH_SECRET).outcome());
    }

    @Test
    void responseSignedWithAnotherCentersSecretIsRejected() {
        JsonNode res = signedResponse(Map.of(
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00"));

        // Mỗi center một hashSecret riêng; verify bằng khoá của center khác phải trượt.
        assertEquals(PaymentVerification.Outcome.INVALID,
                gateway.parseQueryResponse("42", res, "SECRET-CUA-CENTER-KHAC").outcome());
    }

    @Test
    void missingSignatureIsRejected() {
        ObjectNode res = mapper.createObjectNode();
        res.put("vnp_ResponseCode", "00");
        res.put("vnp_TransactionStatus", "00");

        assertEquals(PaymentVerification.Outcome.INVALID,
                gateway.parseQueryResponse("42", res, HASH_SECRET).outcome());
    }

    /**
     * Dựng response kèm chữ ký HỢP LỆ theo đúng thứ tự field spec 2.1.0 — nếu thứ tự
     * trong gateway bị sửa sai, mọi test ở trên đổ ngay.
     */
    private JsonNode signedResponse(Map<String, String> overrides) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("vnp_ResponseId", "resp-1");
        fields.put("vnp_Command", "querydr");
        fields.put("vnp_ResponseCode", "00");
        fields.put("vnp_Message", "");
        fields.put("vnp_TmnCode", "TESTTMN");
        fields.put("vnp_TxnRef", "42");
        fields.put("vnp_Amount", "");
        fields.put("vnp_BankCode", "");
        fields.put("vnp_PayDate", "");
        fields.put("vnp_TransactionNo", "");
        fields.put("vnp_TransactionType", "");
        fields.put("vnp_TransactionStatus", "00");
        fields.put("vnp_OrderInfo", "");
        fields.putAll(overrides);

        String hashData = String.join("|",
                fields.get("vnp_ResponseId"), fields.get("vnp_Command"), fields.get("vnp_ResponseCode"),
                fields.get("vnp_Message"), fields.get("vnp_TmnCode"), fields.get("vnp_TxnRef"),
                fields.get("vnp_Amount"), fields.get("vnp_BankCode"), fields.get("vnp_PayDate"),
                fields.get("vnp_TransactionNo"), fields.get("vnp_TransactionType"),
                fields.get("vnp_TransactionStatus"), fields.get("vnp_OrderInfo"));

        ObjectNode node = mapper.createObjectNode();
        fields.forEach(node::put);
        node.put("vnp_SecureHash", VnPayLibrary.hmacSHA512(HASH_SECRET, hashData));
        return node;
    }
}
