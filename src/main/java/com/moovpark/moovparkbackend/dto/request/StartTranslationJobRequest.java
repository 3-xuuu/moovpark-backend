package com.moovpark.moovparkbackend.dto.request;

/**
 * Body POST /api/translation-jobs.
 *
 * @param targetLang một trong 8 mã ngôn ngữ moovOS (en, vi, zh, th, id, ms, fr, es), khác ngôn ngữ nguồn của tenant
 * @param scope      {@code TENANT} (mặc định) = nội dung của tenant gọi API; {@code SYSTEM} = Academy và gói dịch vụ, chỉ SYSTEM_ADMIN
 */
public record StartTranslationJobRequest(String targetLang, String scope) {}
