package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.Parent;

/**
 * ParentResponses — DTOs trả về từ Parent domain.
 * WHY tách riêng: tránh leak entity Parent ra Controller và giữ nguyên
 *   quy ước *Responses.java như các domain khác (AuthResponses, TeacherResponses...).
 */
public class ParentResponses {

    private ParentResponses() {}

    /**
     * ParentDto — Thông tin cơ bản của 1 phụ huynh.
     * WHY dùng record: immutable, compact, gọn gàng cho JSON serialization.
     */
    public record ParentDto(
            Integer id,
            Integer userId,
            Integer partnerId,
            String fullName,
            String phone,
            String email,
            String address
    ) {
        public static ParentDto from(Parent p) {
            return new ParentDto(
                    p.getId(),
                    p.getUserId(),
                    p.getPartnerId(),
                    p.getFullName(),
                    p.getPhone(),
                    p.getEmail(),
                    p.getAddress()
            );
        }
    }
}
