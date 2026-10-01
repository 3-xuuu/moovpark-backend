package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TuitionPlanRepository extends JpaRepository<TuitionPlan, Integer> {

    /** Danh sách gói ĐANG áp dụng của 1 center — dùng cho admin picker + gắn vào lớp. */
    List<TuitionPlan> findByPartnerIdAndEffectiveToIsNullOrderByCreatedAtDesc(Integer partnerId);

    /** Gói đang áp dụng + bật "Hiện trên website" của các node — trang tenant công khai (V17). */
    List<TuitionPlan> findByPartnerIdInAndEffectiveToIsNullAndShowOnWebsiteTrueOrderByCreatedAtAsc(
            java.util.Collection<Integer> partnerIds);

    /** WHY: Tìm active plan để close khi update (close old + create new, mirror CenterKeyConfig). */
    Optional<TuitionPlan> findByIdAndEffectiveToIsNull(Integer id);

    /** Lịch sử mọi version (active lẫn đã đóng) — audit giá đã từng đổi. */
    List<TuitionPlan> findByPartnerIdOrderByEffectiveFromDesc(Integer partnerId);
}
