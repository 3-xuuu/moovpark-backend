package com.moovpark.moovparkbackend.services;

/**
 * Domain event — phat ra khi 1 invoice subscription chuyen sang PAID thanh cong
 * (ca UPGRADE lan TOP_UP).
 *
 * WHY chi mang orderId ma KHONG mang nguyen entity?
 *   1. AFTER_COMMIT listener chay tren thread khac (@Async) + transaction khac
 *      (REQUIRES_NEW). Truyen entity = truyen managed object qua ranh gioi tx →
 *      LazyInitializationException khi listener cham field lazy (vd partner).
 *   2. orderId co unique index → listener re-load fresh state. Vi AFTER_COMMIT
 *      bao dam record da persist, re-load luon thay data dung, khong stale.
 *
 * Pattern dong nhat voi {@link TranslatableContentSavedEvent}.
 */
public record SubscriptionPaidEvent(String orderId) {}
