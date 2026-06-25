/*
 * @(#) Endpoints.java    1.0     4/21/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */

package com.moovpark.moovparkbackend.security;

/**
 * Quản lý tập trung các endpoint của hệ thống.
 * Phân loại rõ ràng Public/Authenticated/Admin.
 *
 * @author: Tran Tan Dat
 * @version: 1.1
 */
public class Endpoints {

    // ──────────────────── PUBLIC GET ROUTES ────────────────────
    public static final String[] PUBLIC_GET_ENDPOINTS = {
            "/api/kidsmoov/partners",
            "/api/public/tenants/**",
            "/api/public/schedules/**",
            "/api/public/faqs/**",
            "/api/public/testimonials/**",
            "/api/public/stats/**",
            "/api/public/gallery-images/**",
            "/api/public/safety-pillars/**",
            "/api/subscription/ipn/vnpay", // legacy — giữ để không vỡ tích hợp cũ
            "/api/vnpay/ipn",              // legacy
            // VNPAY IPN server-to-server gọi KHÔNG kèm JWT → BẮT BUỘC public ở
            // tầng Security. Bảo mật chuyển sang 2 lớp khác: (1) HMAC-SHA512 verify
            // trong gateway, (2) IP whitelist enforce ở VnPayIpnInterceptor.
            // Path này khớp PaymentController.ipnVnPay @GetMapping("/ipn/vnpay").
            "/api/payments/ipn/vnpay",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "swagger-ui.html/",
            "/actuator/health",
            "/api/public/passes/**",
            "/api/public/event-tickets/**",  // Khach mo link tu email → xem QR ve su kien
            "/api/public/subscription/**",   // Pricing public cho landing page (/try-platform)
            "/ws/chat/**",
            // WHY public: User click link reset password tu email → chua login →
            //   neu require auth se 401. Token trong query param da co chu ky JWT
            //   (verify chu ky + expiry) nen khong can session auth.
            "/api/auth/confirm-reset-password",
    };

    // ──────────────────── PUBLIC POST ROUTES ────────────────────
    public static final String[] PUBLIC_POST_ENDPOINTS = {
            "/api/auth/token",
            "/api/auth/token/refresh",
            "/api/auth/token/revoke",
            "/api/auth/app/login",          // [APP] Mobile login
            "/api/auth/web/login",          // [WEB] Portal login
            "/api/auth/reset-password",     // [APP] Reset pw
            "/api/auth/web/reset-password", // [WEB] Reset pw
            "/api/partners/register",
            "/api/partners/create-account",
            "/api/subscription/webhook/stripe",   // legacy
            "/api/subscription/callback/vnpay",   // legacy
            "/api/subscription/callback/stripe",  // legacy
            // PaymentController moi (/api/payments/*) — callback/webhook KHONG can
            // JWT: VNPAY/Stripe server goi server-to-server, hoac user da het session
            // khi redirect ve. Verify bang chu ky (HMAC / Stripe-Signature) trong gateway.
            "/api/payments/callback/vnpay",
            "/api/payments/callback/stripe",
            "/api/payments/webhook/stripe",
            "/api/public/tenants/{slug}/consultations",
            "/api/public/tenants/{slug}/orders",
            "/api/public/testimonials/{partnerId}/submit",
            "/api/public/events/{eventId}/register",
            "/api/public/teachers/apply",
            "/api/contact"
    };

    // ──────────────────── ROLE-BASED ROUTES ────────────────────

    // System Admin only
    public static final String[] SYSTEM_ADMIN_ROUTES = {
            "/api/key-configs/**",
            "/api/partners/admin/**",
            "/api/statistics/admin/**",
            "/api/partner/teachers/admin/**"
    };

    // Center or Partner
    public static final String[] CHAIN_MANAGEMENT_ROUTES = {
            "/api/statistics/center/**",
            "/api/partners/center/**"
    };

    // Partner Admin only
    public static final String[] PARTNER_MGMT_ROUTES = {
            "/api/statistics/partner/**"
    };

    // ──────────────────── AUTHENTICATED BASE PATHS (For reference) ────────────────────
    // Những controllers bắt buộc cần JWT Authentication
    public static final String[] AUTHENTICATED_ROUTES = {
            "/api/academic/**",
            "/api/auth/**",
            "/api/vnpay/**",
            "/api/upload/**",
            "/api/translate/**",
            "/api/partner/**",
            "/api/partners/**",
            "/api/app/**",
            "/api/key-configs/**",
            "/api/reception/**",
            "/api/statistics/**",
            "/api/report-templates/**",
            "/api/course-data/**",
            "/api/events/**",
            "/api/partners/{partnerId}/wallet/**",
            "/api/partners/{partnerId}/dashboard/**",
            "/api/admin/**"
    };

    // ──────────────────── PORTAL ROUTES ────────────────────
    public static final String[] PORTAL_PUBLIC_ENDPOINTS = {
            "/api/portal/auth/login",
            "/api/portal/auth/forgot-password",
            "/api/portal/registration"
    };

    public static final String[] PORTAL_SECURE_ENDPOINTS = {
            "/api/portal/**"
    };
}
