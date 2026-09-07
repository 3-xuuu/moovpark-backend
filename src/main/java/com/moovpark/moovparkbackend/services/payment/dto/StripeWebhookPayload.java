package com.moovpark.moovparkbackend.services.payment.dto;

/**
 * Payload webhook Stripe — BẮT BUỘC giữ nguyên chuỗi byte gốc.
 *
 * <p><b>WHY không dùng {@code Object} đã parse như PayOS?</b> Stripe ký HMAC-SHA256
 * trên ĐÚNG chuỗi body thô. Để Spring deserialize thành Map rồi serialize lại là
 * đổi thứ tự khoá / khoảng trắng / cách escape — chữ ký sẽ luôn sai và mọi webhook
 * bị từ chối, dù credential hoàn toàn đúng. Controller vì thế nhận
 * {@code @RequestBody String} và bọc vào record này cùng header
 * {@code Stripe-Signature}.</p>
 *
 * @param rawBody         body thô, chưa qua parse
 * @param signatureHeader giá trị header {@code Stripe-Signature}
 */
public record StripeWebhookPayload(String rawBody, String signatureHeader) {}
