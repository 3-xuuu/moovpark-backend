package com.moovpark.moovparkbackend.dto.request.portal;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PartnerRegistrationRequest(
        @NotBlank(message = "Full name is required")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Phone is required")
        String phone,

        String message,

        /** MOOVPARK_LICENSING | MOOVOS_FRANCHISE — null/blank → mặc định Licensing (controller xử lý). */
        String productLine,

        /** HAS_SITE | SEEKING_SITE — chỉ nhánh Licensing gửi. */
        String premisesStatus,

        /**
         * ISO-2 (VN, TH, ID, ...) — nuôi auto-gán sales theo lãnh thổ.
         *
         * CỐ Ý optional (không @NotBlank): BE và FE deploy tách nhau (VPS vs Vercel),
         * bắt buộc ở đây sẽ làm form đăng ký công khai của FE cũ trả 400 trong khoảng
         * thời gian giữa 2 lần deploy → mất lead. null → assignFor() trả null → hồ sơ
         * về pool admin, admin gán sales tay. Form FE vẫn để required.
         */
        String country,

        /** Mã đối tác giới thiệu (affiliate) — tự điền từ cookie link hoặc tự nhập. Optional. */
        String referralCode,

        /**
         * "LINK" nếu referralCode còn khớp cookie click link (FE tự so sánh, chưa
         * bị sửa tay), ngược lại coi là MANUAL. Optional — null = MANUAL, cùng lý
         * do country ở trên (form FE cũ chưa gửi field này không được trả 400).
         */
        String referralSource,

        /** Landing đã click — chỉ có ý nghĩa khi referralSource="LINK". Optional. */
        String landingPage,

        /**
         * Cloudflare Turnstile token, action "partner_registration". Optional ở tầng DTO:
         * có bắt buộc hay không do BotVerificationService quyết định theo mode (OFF/OBSERVE/ENFORCE),
         * nên form FE cũ chưa gửi field này vẫn qua được khi mode chưa ENFORCE.
         */
        @Size(max = 2048) String botToken
) {}
