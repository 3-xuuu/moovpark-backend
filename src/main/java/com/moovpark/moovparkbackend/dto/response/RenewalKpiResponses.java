package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

public final class RenewalKpiResponses {
    private RenewalKpiResponses() {}

    /**
     * Một nhóm (lớp / giáo viên / chi nhánh). {@code decided}: học viên đã được chốt kết quả; {@code offered}: học viên đã nhận đề nghị
     * giữ chỗ; {@code renewed}: học viên sẽ học tiếp. Tỉ lệ tính trên {@code decided}, null khi chưa có ai được chốt.
     */
    public record KpiGroup(Integer id, String label, int classes, int decided, int completed, Double completionRate,
                           int offered, int renewed, Double renewalRate) {}

    public record KpiReport(LocalDate from, LocalDate to, String groupBy, KpiGroup total, List<KpiGroup> groups) {}
}
