package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.ParentResponses.ParentDto;

import java.util.Optional;

/**
 * ParentService — Business operations cho Parent domain.
 *
 * <p>WHY tách interface riêng: Theo nguyên tắc Dependency Inversion của SOLID —
 * Controller phụ thuộc vào abstraction (interface), không phụ thuộc implementation.
 * Điều này giúp dễ mock trong unit test và dễ swap implementation khi cần.</p>
 */
public interface ParentService {

    /**
     * Tìm Parent theo username của User tài khoản.
     * <p>Luồng: username → User → userId → Parent.</p>
     */
    Optional<ParentDto> findByUsername(String username);

    /**
     * Cập nhật profile Parent (partial update).
     * <p>Chỉ cập nhật field khác null; giữ nguyên field null để caller không phải
     * gửi full payload (giảm bandwidth từ mobile).</p>
     *
     * @throws IllegalArgumentException nếu không tìm thấy Parent với id đã cho.
     */
    ParentDto updateProfile(Integer id, String fullName, String phone,
                            String email, String address);
}
