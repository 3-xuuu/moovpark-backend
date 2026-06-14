package com.moovpark.moovparkbackend.models.enums;

/**
 * CustomDomainStatus — state machine cho viec ket noi domain rieng cua tenant.
 *
 * <p>WHY enum (khong phai boolean isVerified):</p>
 * Quy trinh connect domain co NHIEU buoc bat dong bo (verify so huu → tro DNS →
 * Vercel cap SSL). Mot boolean khong dien ta duoc "dang o buoc nao" → UI khong
 * the huong dan user dung. Enum = single source of truth cho ca BE guard lan UI step.
 *
 * <pre>
 *  NONE ─ chua gan domain (mac dinh)
 *    │  admin nhap domain + sinh verify token
 *    ▼
 *  PENDING_VERIFICATION ─ cho user dat TXT record _moovpark-verify
 *    │  BE doc TXT qua DoH, token khop
 *    ▼
 *  VERIFYING_DNS ─ da add domain vao Vercel, cho DNS tro + Vercel cap SSL
 *    │  Vercel bao domain "verified" + "ready"
 *    ▼
 *  ACTIVE ─ domain phuc vu trang tenant, da ghi Edge Config (domain→slug)
 *
 *  FAILED ─ verify TXT sai / Vercel tu choi / qua han. Cho phep retry ve PENDING.
 * </pre>
 */
public enum CustomDomainStatus {
    NONE,
    PENDING_VERIFICATION,
    VERIFYING_DNS,
    ACTIVE,
    FAILED
}
