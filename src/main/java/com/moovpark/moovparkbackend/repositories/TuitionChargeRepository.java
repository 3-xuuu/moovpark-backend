package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionCharge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Scaffolding cho Pha 2 (docs/TUITION_PLAN.md) — chưa có service nào gọi tới
 * repository này ở Pha 1. Đi kèm entity/migration cho review liền mạch,
 * tránh phải quay lại sửa schema khi viết logic sinh charge.
 */
@Repository
public interface TuitionChargeRepository extends JpaRepository<TuitionCharge, Integer> {
}
