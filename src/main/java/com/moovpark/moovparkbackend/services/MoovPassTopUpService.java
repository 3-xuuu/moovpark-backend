package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpQuote;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;

/**
 * Phu huynh tu nap them buoi vao the Session Pass (docs/TUITION_PLAN.md Pha 3).
 * Xem javadoc {@code MoovPassTopUpServiceImpl} de biet vi sao tach khoi
 * MoovPassKeyService (do la cac thao tac cua STAFF).
 */
public interface MoovPassTopUpService {

    /** Co mua them buoi duoc khong + don gia. Khong nem loi khi khong mua duoc. */
    TopUpQuote quote(Integer keyId, Integer parentId);

    /**
     * Sinh link thanh toan cho {@code additionalSessions} buoi.
     * So tien luon do server nhan tu don gia — KHONG nhan tu client.
     */
    PaymentIntentResponse createTopUpIntent(Integer keyId, Integer parentId, int additionalSessions);
}
