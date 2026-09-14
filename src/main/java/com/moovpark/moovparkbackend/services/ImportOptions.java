package com.moovpark.moovparkbackend.services;

/**
 * Tuy chon chung cho cac luong import Excel dung {@code BulkImportResult} (hoc thuat, lop).
 *
 * @param strict      true (mac dinh) = KHONG ghi gi neu con dong loi. false = bo qua dong loi.
 * @param actorUserId users.id nguoi thao tac — ghi vao import_jobs.
 */
public record ImportOptions(boolean commit, boolean strict, String lang, Integer actorUserId) {}
