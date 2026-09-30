package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * Trục năng lực chuẩn để nối điểm report giữa nhiều template/khóa học.
 *
 * <p>{@code partnerId == null} là định nghĩa mặc định toàn hệ thống. Một tenant
 * tạo row cùng {@code key} để đổi nhãn/thứ tự hiển thị; canonical key không đổi
 * để chuỗi dữ liệu lịch sử vẫn so sánh được.</p>
 */
@Entity
@Table(name = "skill_dimensions")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SkillDimension extends BaseEntity {

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "key", nullable = false, length = 64)
    private String key;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "name_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> nameI18n;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
