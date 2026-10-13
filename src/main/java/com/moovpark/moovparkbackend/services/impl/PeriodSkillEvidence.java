package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.FrameworkDefinition.Definition;
import com.moovpark.moovparkbackend.assessment.FrameworkSkillScores;
import com.moovpark.moovparkbackend.models.AcademicPeriod;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.PeriodReport;
import com.moovpark.moovparkbackend.models.ReportRevision;
import com.moovpark.moovparkbackend.repositories.AcademicPeriodRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.PeriodReportRepository;
import com.moovpark.moovparkbackend.repositories.ReportRevisionRepository;
import com.moovpark.moovparkbackend.services.AssessmentFrameworkService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bằng chứng kỹ năng từ học bạ theo kỳ cho hồ sơ phát triển (docs/HOC_BA_DIEN_TU_PLAN.md H2): chỉ đọc BẢN ĐÃ PHÁT HÀNH của phiếu
 * chấm theo khung (luật 1), lấy điểm kỹ năng chuẩn hoá của các mục có {@code skillKey}, gắn vào ngày kết thúc kỳ.
 */
@Component
@RequiredArgsConstructor
class PeriodSkillEvidence {

    /** Một phiếu kỳ đã phát hành và điểm kỹ năng 0–1 của nó. */
    record Evidence(Integer reportId, LocalDate date, Map<String, Double> skills) {}

    private final PeriodReportRepository periodReportRepository;
    private final ReportRevisionRepository revisionRepository;
    private final AcademicPeriodRepository periodRepository;
    private final ClassRepository classRepository;
    private final AssessmentFrameworkService frameworkService;

    List<Evidence> forStudent(Integer studentId, Integer rootTenantId, Integer branchId) {
        LocalDateTime now = LocalDateTime.now();
        List<PeriodReport> reports = periodReportRepository.findPublishedForStudent(studentId, rootTenantId).stream()
                .filter(r -> r.isReleasedAt(now) && r.getFrameworkId() != null)
                .toList();
        if (branchId != null && !reports.isEmpty()) {
            Map<Integer, ClassEntity> classes = classRepository.findAllById(
                    reports.stream().map(PeriodReport::getClassId).distinct().toList()).stream()
                    .collect(Collectors.toMap(ClassEntity::getId, Function.identity()));
            reports = reports.stream()
                    .filter(r -> classes.get(r.getClassId()) != null && branchId.equals(classes.get(r.getClassId()).getPartnerId()))
                    .toList();
        }
        if (reports.isEmpty()) return List.of();

        Map<Integer, ReportRevision> snapshots = revisionRepository
                .findPublishedSnapshots(reports.stream().map(PeriodReport::getId).toList()).stream()
                .collect(Collectors.toMap(ReportRevision::getReportId, Function.identity(), (a, b) -> a));
        Map<Integer, AcademicPeriod> periods = periodRepository
                .findAllById(reports.stream().map(PeriodReport::getPeriodId).distinct().toList()).stream()
                .collect(Collectors.toMap(AcademicPeriod::getId, Function.identity()));
        Map<Integer, Definition> definitions = new HashMap<>();

        List<Evidence> out = new ArrayList<>();
        for (PeriodReport report : reports) {
            ReportRevision snapshot = snapshots.get(report.getId());
            AcademicPeriod period = periods.get(report.getPeriodId());
            if (snapshot == null || period == null || snapshot.getContent().getFrameworkResults() == null) continue;
            Integer frameworkId = snapshot.getContent().getFrameworkId();
            if (frameworkId == null) continue;
            Definition definition = definitions.computeIfAbsent(frameworkId,
                    id -> frameworkService.usableDefinition(rootTenantId, id));
            Map<String, Double> skills = FrameworkSkillScores.scoresBySkill(definition, snapshot.getContent().getFrameworkResults());
            if (!skills.isEmpty()) out.add(new Evidence(report.getId(), period.getEndDate(), skills));
        }
        return out;
    }
}
