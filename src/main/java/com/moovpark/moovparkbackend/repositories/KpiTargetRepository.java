package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.KpiTarget;
import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface KpiTargetRepository extends JpaRepository<KpiTarget, Integer> {

    /**
     * Chỉ tiêu cả phòng của một tập node — thường là {root, node của staff}.
     *
     * <p>Một chỉ tiêu đặt ở root áp cho mọi chi nhánh; chi nhánh đặt thêm thì bản của
     * chi nhánh đè lên. Người gọi lo phần đè, repository chỉ gom nguyên liệu.</p>
     */
    List<KpiTarget> findByPartnerIdInAndPeriodAndStaffIdIsNull(
            Collection<Integer> partnerIds, LocalDate period);

    /**
     * Chỉ tiêu riêng của một staff, chặn trong các node caller được phép thấy.
     *
     * <p>Lọc theo {@code partnerId} là bắt buộc chứ không phải phòng xa: chỉ tra theo
     * {@code staffId} là tin rằng id staff không bao giờ trùng giữa các tenant.</p>
     */
    List<KpiTarget> findByStaffIdAndPeriodAndPartnerIdIn(
            Integer staffId, LocalDate period, Collection<Integer> partnerIds);

    Optional<KpiTarget> findByPartnerIdAndStaffIdAndPeriodAndMetric(
            Integer partnerId, Integer staffId, LocalDate period, KpiMetric metric);
}
