package com.moovpark.moovparkbackend.dto.response;

/**
 * 1 ngân hàng VN hỗ trợ VietQR — subset field cần cho dropdown chọn ngân hàng
 * ở FE (bank-account-form-modal). Xem VnBankDirectoryService.
 *
 * @param bin       BIN 6 số (định danh NAPAS) — dùng làm bankId khi sinh QR
 *                  qua VietQrService, KHÔNG hiển thị cho user.
 * @param code      Mã viết tắt NAPAS (vd "VCB", "ICB").
 * @param name      Tên đầy đủ tiếng Việt.
 * @param shortName Tên rút gọn hiển thị dropdown (vd "Vietcombank").
 * @param logoUrl   Ảnh logo — FE hiện kèm tên cho dễ nhận diện.
 */
public record VnBankResponse(
        String bin,
        String code,
        String name,
        String shortName,
        String logoUrl
) {}
