package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.enums.*;

import java.util.stream.Stream;

/** Slug đã dành cho nhóm lọc khác (cấp bậc, loại hình, hình thức, nhóm lương) — ngành mới không được dùng lại. */
final class TalentFieldSlugs {

    private TalentFieldSlugs() {}

    static boolean reserved(String slug) {
        return Stream.of(JobLevel.values(), EmploymentType.values(), WorkMode.values())
                .flatMap(Stream::of).anyMatch(o -> ((TalentFilterOption) o).slug().equals(slug))
                || java.util.Arrays.stream(SalaryBucket.values()).anyMatch(b -> b.code().equals(slug))
                || "part-time".equals(slug) || "full-time".equals(slug);
    }
}
